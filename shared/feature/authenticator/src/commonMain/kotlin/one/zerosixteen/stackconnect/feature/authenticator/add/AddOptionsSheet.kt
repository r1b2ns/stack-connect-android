package one.zerosixteen.stackconnect.feature.authenticator.add

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorPresentation
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackErrorShown
import one.zerosixteen.stackconnect.core.designsystem.component.StackBottomSheet
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoticeRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.add_code
import one.zerosixteen.stackconnect.core.resources.android_not_on_this_computer
import one.zerosixteen.stackconnect.core.resources.choose_an_unencrypted_json_or_csv_export
import one.zerosixteen.stackconnect.core.resources.choose_photo
import one.zerosixteen.stackconnect.core.resources.enter_setup_key
import one.zerosixteen.stackconnect.core.resources.import_from_bitwarden
import one.zerosixteen.stackconnect.core.resources.import_from_google_authenticator
import one.zerosixteen.stackconnect.core.resources.import_text
import one.zerosixteen.stackconnect.core.resources.no_qr_code_was_found_in_this_picture
import one.zerosixteen.stackconnect.core.resources.read_the_qr_code_from_a_screenshot_or
import one.zerosixteen.stackconnect.core.resources.scan_qr_code
import one.zerosixteen.stackconnect.core.resources.scan_the_qr_codes_of_transfer_accounts
import one.zerosixteen.stackconnect.core.resources.type_the_key_shown_next_to_the_qr_code
import one.zerosixteen.stackconnect.core.resources.use_the_camera_on_the_code_the_service
import one.zerosixteen.stackconnect.core.security.ProtectedWindow
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The ways to add a code. One that this device does not have is `null`: it shows, turned off, with the reason. */
@Composable
internal fun AddOptionsSheet(
    isReading: Boolean,
    problem: String?,
    onScan: () -> Unit,
    onEnterKey: () -> Unit,
    onChoosePhoto: (() -> Unit)?,
    onImportGoogle: () -> Unit,
    onImportBitwarden: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    StackBottomSheet(onDismiss, title = stringResource(Res.string.add_code)) {
        ProtectedWindow()
        AddOptions(isReading, problem, onScan, onEnterKey, onChoosePhoto, onImportGoogle, onImportBitwarden)
    }
}

@Composable
private fun AddOptions(
    isReading: Boolean,
    problem: String?,
    onScan: () -> Unit,
    onEnterKey: () -> Unit,
    onChoosePhoto: (() -> Unit)?,
    onImportGoogle: () -> Unit,
    onImportBitwarden: (() -> Unit)?,
) {
    TrackErrorShown(problem, AnalyticsErrorPresentation.INLINE, AnalyticsErrorCategory.VALIDATION)
    // Above the rows, where it is seen: the sheet can be taller than the screen.
    if (problem != null) StackNoticeRow(problem, Modifier.alert().padding(horizontal = Spacing.l), StackIcons.Error, StatusTone.ERROR)
    if (isReading) StackLoading(Modifier.fillMaxWidth().padding(Spacing.l))
    Option(Res.string.scan_qr_code, Res.string.use_the_camera_on_the_code_the_service, StackIcons.QrCodeScanner, onScan, !isReading)
    Option(Res.string.enter_setup_key, Res.string.type_the_key_shown_next_to_the_qr_code, StackIcons.Keyboard, onEnterKey, !isReading)
    Option(Res.string.choose_photo, Res.string.read_the_qr_code_from_a_screenshot_or, StackIcons.PhotoLibrary, onChoosePhoto, !isReading)
    StackSectionHeader(stringResource(Res.string.import_text))
    Option(
        Res.string.import_from_google_authenticator,
        Res.string.scan_the_qr_codes_of_transfer_accounts,
        StackIcons.DownloadForOffline,
        onImportGoogle,
        !isReading,
    )
    Option(
        Res.string.import_from_bitwarden,
        Res.string.choose_an_unencrypted_json_or_csv_export,
        StackIcons.UploadFile,
        onImportBitwarden,
        !isReading,
    )
}

@Composable
private fun Option(title: StringResource, detail: StringResource, icon: DrawableResource, onClick: (() -> Unit)?, isEnabled: Boolean) {
    StackListRow(
        stringResource(title),
        subtitle = stringResource(if (onClick == null) Res.string.android_not_on_this_computer else detail),
        leading = { StackIcon(icon, contentDescription = null) },
        onClick = onClick ?: {},
        enabled = isEnabled && onClick != null,
    )
}

/** TalkBack says a new problem without being asked. */
internal fun Modifier.alert(): Modifier = semantics { liveRegion = LiveRegionMode.Polite }

@Composable
private fun PreviewOptions(isReading: Boolean = false, problem: String? = null, action: (() -> Unit)? = {}) = PreviewTheme {
    Column { AddOptions(isReading, problem, {}, {}, action, {}, action) }
}

@StackPreview
@Composable
private fun AddOptionsPreview() = PreviewOptions()

@StackPreview
@Composable
private fun AddOptionsReadingPreview() = PreviewOptions(isReading = true)

@StackPreview
@Composable
private fun AddOptionsProblemPreview() =
    PreviewOptions(problem = stringResource(Res.string.no_qr_code_was_found_in_this_picture), action = null)
