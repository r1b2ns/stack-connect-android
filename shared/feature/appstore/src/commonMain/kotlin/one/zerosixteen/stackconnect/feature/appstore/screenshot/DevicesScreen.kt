package one.zerosixteen.stackconnect.feature.appstore.screenshot

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import one.zerosixteen.stackconnect.core.appstoreui.ScreenshotThumbnail
import one.zerosixteen.stackconnect.core.appstoreui.inches
import one.zerosixteen.stackconnect.core.catalog.ScreenshotDisplays
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorState
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackProgressBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSkeletonRows
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.model.ScreenshotModel
import one.zerosixteen.stackconnect.core.model.ScreenshotSetModel
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_save_to_device
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.creating_zip
import one.zerosixteen.stackconnect.core.resources.delete_all
import one.zerosixteen.stackconnect.core.resources.delete_all_screenshots
import one.zerosixteen.stackconnect.core.resources.download_again
import one.zerosixteen.stackconnect.core.resources.download_all_screenshots
import one.zerosixteen.stackconnect.core.resources.downloading_of
import one.zerosixteen.stackconnect.core.resources.no_screenshots
import one.zerosixteen.stackconnect.core.resources.no_screenshots_7fb4
import one.zerosixteen.stackconnect.core.resources.no_screenshots_available_for
import one.zerosixteen.stackconnect.core.resources.preview_and_screenshots
import one.zerosixteen.stackconnect.core.resources.refresh
import one.zerosixteen.stackconnect.core.resources.screenshots
import one.zerosixteen.stackconnect.core.resources.share_screenshots_zip
import one.zerosixteen.stackconnect.core.resources.sizes_screenshots
import one.zerosixteen.stackconnect.core.resources.sizes_screenshots_screenshots
import one.zerosixteen.stackconnect.core.resources.sizes_screenshots_sizes
import one.zerosixteen.stackconnect.core.resources.syncing
import one.zerosixteen.stackconnect.core.resources.this_permanently_removes_every
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import java.io.File

internal class DevicesActions(
    val onBack: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onOpen: (DeviceScreenshots) -> Unit = {},
    val onDownload: () -> Unit = {},
    /** `null` where the system has no share sheet. */
    val onShare: ((File) -> Unit)? = {},
    val onSave: (File) -> Unit = {},
    val onDeleteAll: () -> Unit = {},
    val onCancelDelete: () -> Unit = {},
)

@Composable
internal fun DevicesScreen(
    state: ScreenshotsState,
    isDeleting: Boolean,
    snackbar: StackSnackbarState,
    actions: DevicesActions,
    modifier: Modifier = Modifier,
) {
    var asksToDelete by rememberSaveable { mutableStateOf(false) }
    StackScaffold(
        topBar = { behavior ->
            StackTopAppBar(
                stringResource(Res.string.preview_and_screenshots),
                onBack = actions.onBack,
                menu = listOfNotNull(
                    listOf(StackAction(stringResource(Res.string.refresh), StackIcons.Refresh, onClick = actions.onRefresh)),
                    listOf(
                        StackAction(
                            stringResource(Res.string.delete_all),
                            StackIcons.Delete,
                            isEnabled = !isDeleting,
                            isDestructive = true,
                        ) { asksToDelete = true },
                    ).takeIf { state.canDelete && state.count > 0 },
                ),
                scrollBehavior = behavior,
            )
        },
        modifier = modifier,
        snackbar = snackbar,
        syncLabel = stringResource(Res.string.syncing).takeIf { isDeleting || (state.isRefreshing && !state.isLoading) },
        bottomBar = { if (state.count > 0) DownloadBar(state.download, actions) },
    ) { padding ->
        when {
            state.isLoading -> StackSkeletonRows(Modifier.padding(padding), count = 4)

            state.error != null -> StackErrorState(state.error.asString(), Modifier.padding(padding), actions.onRefresh)

            else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(top = Spacing.s, bottom = Spacing.xl)) {
                stackGroup(state.devices, key = { it.device }) { device, position ->
                    StackListRow(
                        device.device.title.asString(),
                        subtitle = device.summary(),
                        leading = { StackIcon(device.device.icon, contentDescription = null) },
                        onClick = { actions.onOpen(device) },
                        enabled = device.count > 0,
                        position = position,
                    )
                }
            }
        }
    }
    if (asksToDelete) {
        StackConfirmDialog(
            stringResource(Res.string.delete_all_screenshots),
            stringResource(Res.string.this_permanently_removes_every),
            stringResource(Res.string.delete_all),
            {
                asksToDelete = false
                actions.onDeleteAll()
            },
            {
                asksToDelete = false
                actions.onCancelDelete()
            },
            isDestructive = true,
        )
    }
}

@Composable
private fun DeviceScreenshots.summary(): String = if (count == 0) {
    stringResource(Res.string.no_screenshots)
} else {
    stringResource(
        Res.string.sizes_screenshots,
        pluralStringResource(Res.plurals.sizes_screenshots_sizes, sets.size, sets.size),
        pluralStringResource(Res.plurals.sizes_screenshots_screenshots, count, count),
    )
}

@Composable
private fun DownloadBar(download: DownloadState, actions: DevicesActions) = Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
    Column(
        Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = screenMargin(), vertical = Spacing.m),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        when (download) {
            DownloadState.None -> {
                DownloadButton(Res.string.download_all_screenshots, actions.onDownload)
            }

            is DownloadState.Failed -> {
                StackInlineError(download.text.asString())
                DownloadButton(Res.string.download_all_screenshots, actions.onDownload)
            }

            is DownloadState.Running -> {
                val isZipping = download.done == download.total
                val text = if (isZipping) {
                    stringResource(Res.string.creating_zip)
                } else {
                    stringResource(Res.string.downloading_of, download.done + 1, download.total)
                }
                Text(text, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodyMedium)
                StackProgressBar(if (download.total == 0) 1f else download.done / download.total.toFloat())
            }

            is DownloadState.Ready -> {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    actions.onShare?.let { share ->
                        StackButton(
                            stringResource(Res.string.share_screenshots_zip),
                            { share(download.file) },
                            emphasis = ButtonEmphasis.TONAL,
                            icon = StackIcons.Share,
                        )
                    }
                    StackButton(
                        stringResource(Res.string.android_save_to_device),
                        { actions.onSave(download.file) },
                        emphasis = ButtonEmphasis.OUTLINED,
                        icon = StackIcons.Save,
                    )
                    StackButton(stringResource(Res.string.download_again), actions.onDownload, emphasis = ButtonEmphasis.TEXT)
                }
            }
        }
    }
}

@Composable
private fun DownloadButton(text: StringResource, onClick: () -> Unit) =
    StackButton(stringResource(text), onClick, Modifier.fillMaxWidth(), ButtonEmphasis.TONAL, icon = StackIcons.Download)

@Composable
internal fun SizesScreen(
    device: DeviceScreenshots,
    snackbar: StackSnackbarState,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
) = StackScaffold(
    topBar = { StackTopAppBar(device.device.title.asString(), onBack = onBack, scrollBehavior = it) },
    modifier = modifier,
    snackbar = snackbar,
) { padding ->
    if (device.sets.isEmpty()) {
        StackEmptyState(
            stringResource(Res.string.no_screenshots_7fb4),
            Modifier.padding(padding),
            stringResource(Res.string.no_screenshots_available_for, device.device.title.asString()),
            StackIcons.Image,
        )
    } else {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(top = Spacing.s, bottom = Spacing.xl)) {
            stackGroup(device.sets, key = { it.id }) { set, position ->
                StackListRow(
                    ScreenshotDisplays.name(set.displayType, ::inches).asString(),
                    subtitle = pluralStringResource(Res.plurals.screenshots, set.screenshots.size, set.screenshots.size),
                    leading = {
                        ScreenshotThumbnail(
                            set.screenshots.firstOrNull()?.imageUrl,
                            contentDescription = null,
                            Modifier.size(THUMBNAIL).clip(MaterialTheme.shapes.small),
                        )
                    },
                    onClick = { onOpen(set.id) },
                    position = position,
                )
            }
        }
    }
}

private val THUMBNAIL = 48.dp

// Previews

internal val previewSets = listOf("APP_IPHONE_67", "APP_IPHONE_65", "APP_IPAD_PRO_3GEN_129").map { type ->
    ScreenshotSetModel(type, type, List(4) { ScreenshotModel("$type $it", fileName = "$it.png") })
}

@Composable
private fun PreviewDevices(state: ScreenshotsState) =
    PreviewTheme { DevicesScreen(state, isDeleting = false, rememberStackSnackbarState(), DevicesActions()) }

private val previewScreenshots = ScreenshotsState(isLoading = false, devices = devices(AppPlatform.IOS, previewSets), canDelete = true)

@StackScreenPreview
@Composable
private fun DevicesPreview() = PreviewDevices(previewScreenshots)

@StackScreenPreview
@Composable
private fun DownloadingPreview() = PreviewDevices(previewScreenshots.copy(download = DownloadState.Running(4, 12)))

@StackScreenPreview
@Composable
private fun DownloadedPreview() = PreviewDevices(previewScreenshots.copy(download = DownloadState.Ready(File("a.zip"))))

@StackScreenPreview
@Composable
private fun SizesPreview() = PreviewTheme { SizesScreen(previewScreenshots.devices.first(), rememberStackSnackbarState(), {}, {}) }
