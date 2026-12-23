package one.zerosixteen.stackconnect.feature.appstore.screenshot

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.TransformableState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.model.ScreenshotModel
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_deleting
import one.zerosixteen.stackconnect.core.resources.android_screenshot_position
import one.zerosixteen.stackconnect.core.resources.delete
import one.zerosixteen.stackconnect.core.resources.delete_screenshot
import one.zerosixteen.stackconnect.core.resources.this_permanently_removes_this_screenshot
import org.jetbrains.compose.resources.stringResource

/** One screenshot at a time, on black in both themes: nothing next to it changes how its colors look. */
@Composable
internal fun PagerScreen(
    shots: List<ScreenshotModel>,
    firstIndex: Int,
    canDelete: Boolean,
    isDeleting: Boolean,
    snackbar: StackSnackbarState,
    onBack: () -> Unit,
    onTap: (AnalyticsButton) -> Unit,
    onDelete: (String) -> Unit,
    modifier: Modifier = Modifier,
) = MaterialTheme(darkColorScheme(surface = Color.Black, background = Color.Black, surfaceContainer = Color.Black)) {
    val pager = rememberPagerState(firstIndex) { shots.size }
    var showsBar by rememberSaveable { mutableStateOf(true) }
    var asksToDelete by rememberSaveable { mutableStateOf(false) }
    val index = pager.currentPage.coerceIn(0, (shots.size - 1).coerceAtLeast(0))
    val scope = rememberCoroutineScope()

    fun move(by: Int): Boolean {
        val target = pager.currentPage + by
        if (target !in shots.indices) return false
        val _ = scope.launch { pager.animateScrollToPage(target) }
        return true
    }
    StackScaffold(
        topBar = {
            AnimatedVisibility(showsBar, enter = fadeIn(), exit = fadeOut()) {
                StackTopAppBar(
                    "${index + 1} / ${shots.size}",
                    onBack = onBack,
                    actions = listOf(
                        StackAction(stringResource(Res.string.delete_screenshot), StackIcons.Delete, isEnabled = !isDeleting) {
                            onTap(AnalyticsButton.DELETE)
                            asksToDelete = true
                        },
                    ).takeIf { canDelete && shots.isNotEmpty() }.orEmpty(),
                )
            }
        },
        modifier = modifier.onPreviewKeyEvent { event ->
            when {
                event.type != KeyEventType.KeyDown -> false
                event.key == Key.DirectionRight -> move(1)
                event.key == Key.DirectionLeft -> move(-1)
                else -> false
            }
        },
        snackbar = snackbar,
        syncLabel = stringResource(Res.string.android_deleting).takeIf { isDeleting },
    ) { padding ->
        HorizontalPager(pager, Modifier.fillMaxSize(), key = { shots.getOrNull(it)?.id ?: it }) { page ->
            shots.getOrNull(page)?.let { shot ->
                ZoomableScreenshot(
                    shot.imageUrl,
                    stringResource(Res.string.android_screenshot_position, page + 1, shots.size),
                    isShown = page == pager.settledPage,
                    onTap = { showsBar = !showsBar },
                    Modifier.fillMaxSize().padding(padding),
                )
            }
        }
    }
    if (asksToDelete) {
        val id = shots.getOrNull(index)?.id
        StackConfirmDialog(
            stringResource(Res.string.delete_screenshot),
            stringResource(Res.string.this_permanently_removes_this_screenshot),
            stringResource(Res.string.delete),
            {
                asksToDelete = false
                id?.let(onDelete)
            },
            {
                asksToDelete = false
                onTap(AnalyticsButton.CANCEL)
            },
            isDestructive = true,
        )
    }
}

/** Two fingers or a double tap zoom. One finger moves the image only while it is larger than the screen. */
@Composable
private fun ZoomableScreenshot(url: String?, label: String, isShown: Boolean, onTap: () -> Unit, modifier: Modifier) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(isShown) {
        if (!isShown) {
            scale = 1f
            offset = Offset.Zero
        }
    }
    BoxWithConstraints(modifier) {
        val bounds = Offset(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())

        fun zoom(to: Float, moved: Offset) {
            scale = to.coerceIn(1f, MAX_ZOOM)
            val limit = bounds * ((scale - 1) / 2)
            offset = Offset((offset.x + moved.x).coerceIn(-limit.x, limit.x), (offset.y + moved.y).coerceIn(-limit.y, limit.y))
        }
        val onTransform by rememberUpdatedState { zoomed: Float, moved: Offset -> zoom(scale * zoomed, moved) }
        val transform = remember { TransformableState { _, zoomed, moved, _ -> onTransform(zoomed, moved) } }
        ScreenshotImage(
            url,
            label,
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { onTap() },
                        onDoubleTap = { if (scale > 1f) zoom(1f, Offset.Zero) else zoom(DOUBLE_TAP_ZOOM, Offset.Zero) },
                    )
                }.transformable(transform, canPan = { scale > 1f })
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
        )
    }
}

private const val MAX_ZOOM = 5f
private const val DOUBLE_TAP_ZOOM = 2.5f

@StackScreenPreview
@Composable
private fun PagerPreview() = PreviewTheme {
    PagerScreen(previewSets.first().screenshots, 1, canDelete = true, isDeleting = false, rememberStackSnackbarState(), {}, {}, {})
}
