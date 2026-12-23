package one.zerosixteen.stackconnect.core.appstoreui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.TransformableState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.Alignment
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
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.compose.SubcomposeAsyncImage
import coil3.request.ImageRequest
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackProgress
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.image_unavailable
import one.zerosixteen.stackconnect.core.resources.loading
import org.jetbrains.compose.resources.stringResource

/**
 * A small one, cropped to its place.
 *
 * @param cacheKey what the image is called on the device when its address is signed and changes.
 */
@Composable
fun ScreenshotThumbnail(url: String?, contentDescription: String?, modifier: Modifier = Modifier, cacheKey: String? = null) =
    Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest), contentAlignment = Alignment.Center) {
        StackIcon(StackIcons.Image, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        if (url != null) {
            AsyncImage(image(url, cacheKey), contentDescription, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }

/** The whole of it, with what to do while it loads and when it cannot. */
@Composable
fun ScreenshotImage(url: String?, contentDescription: String, modifier: Modifier = Modifier, cacheKey: String? = null) =
    SubcomposeAsyncImage(
        url?.let { image(it, cacheKey) },
        contentDescription,
        modifier,
        contentScale = ContentScale.Fit,
        loading = {
            Box(
                Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) { StackProgress(stringResource(Res.string.loading)) }
        },
        error = {
            Column(
                Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(Spacing.s, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                StackIcon(StackIcons.BrokenImage, contentDescription = null)
                Text(stringResource(Res.string.image_unavailable), style = MaterialTheme.typography.bodyMedium)
            }
        },
    )

@Composable
private fun image(url: String, cacheKey: String?): Any = if (cacheKey == null) {
    url
} else {
    ImageRequest
        .Builder(LocalPlatformContext.current)
        .data(url)
        .memoryCacheKey(cacheKey)
        .diskCacheKey(cacheKey)
        .build()
}

/** One page of an [ImagePager]. @param cacheKey see [ScreenshotThumbnail]. */
data class PagerImage(val id: String, val url: String?, val label: String, val cacheKey: String? = null)

/**
 * One image at a time, on black in both themes: nothing next to it changes how its colors look.
 *
 * @param actions of the image on screen. @param syncLabel what is going on, `null` for nothing.
 */
@Composable
fun ImagePager(
    images: List<PagerImage>,
    snackbar: StackSnackbarState,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    pager: PagerState = rememberPagerState { images.size },
    actions: List<StackAction> = emptyList(),
    syncLabel: String? = null,
) = MaterialTheme(darkColorScheme(surface = Color.Black, background = Color.Black, surfaceContainer = Color.Black)) {
    var showsBar by rememberSaveable { mutableStateOf(true) }
    val scope = rememberCoroutineScope()

    fun move(by: Int): Boolean {
        val target = pager.currentPage + by
        if (target !in images.indices) return false
        val _ = scope.launch { pager.animateScrollToPage(target) }
        return true
    }
    StackScaffold(
        topBar = {
            AnimatedVisibility(showsBar, enter = fadeIn(), exit = fadeOut()) {
                val index = pager.currentPage.coerceIn(0, (images.size - 1).coerceAtLeast(0))
                StackTopAppBar("${index + 1} / ${images.size}", onBack = onBack, actions = actions)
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
        syncLabel = syncLabel,
    ) { padding ->
        HorizontalPager(pager, Modifier.fillMaxSize(), key = { images.getOrNull(it)?.id ?: it }) { page ->
            images.getOrNull(page)?.let { image ->
                ZoomableImage(
                    image,
                    isShown = page == pager.settledPage,
                    onTap = { showsBar = !showsBar },
                    Modifier.fillMaxSize().padding(padding),
                )
            }
        }
    }
}

/** Two fingers or a double tap zoom. One finger moves the image only while it is larger than the screen. */
@Composable
private fun ZoomableImage(image: PagerImage, isShown: Boolean, onTap: () -> Unit, modifier: Modifier) {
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
            image.url,
            image.label,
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
            image.cacheKey,
        )
    }
}

private const val MAX_ZOOM = 5f
private const val DOUBLE_TAP_ZOOM = 2.5f
