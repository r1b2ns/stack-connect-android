package one.zerosixteen.stackconnect.feature.appstore.screenshot

import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.ImagePager
import one.zerosixteen.stackconnect.core.appstoreui.PagerImage
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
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

/** One screenshot at a time, over the whole screen. */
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
) {
    val pager = rememberPagerState(firstIndex) { shots.size }
    var asksToDelete by rememberSaveable { mutableStateOf(false) }
    ImagePager(
        shots.mapIndexed { index, shot ->
            PagerImage(shot.id, shot.imageUrl, stringResource(Res.string.android_screenshot_position, index + 1, shots.size))
        },
        snackbar,
        onBack,
        modifier,
        pager,
        actions = listOf(
            StackAction(stringResource(Res.string.delete_screenshot), StackIcons.Delete, isEnabled = !isDeleting) {
                onTap(AnalyticsButton.DELETE)
                asksToDelete = true
            },
        ).takeIf { canDelete && shots.isNotEmpty() }.orEmpty(),
        syncLabel = stringResource(Res.string.android_deleting).takeIf { isDeleting },
    )
    if (asksToDelete) {
        val id = shots.getOrNull(pager.currentPage)?.id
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

@StackScreenPreview
@Composable
private fun PagerPreview() = PreviewTheme {
    PagerScreen(previewSets.first().screenshots, 1, canDelete = true, isDeleting = false, rememberStackSnackbarState(), {}, {}, {})
}
