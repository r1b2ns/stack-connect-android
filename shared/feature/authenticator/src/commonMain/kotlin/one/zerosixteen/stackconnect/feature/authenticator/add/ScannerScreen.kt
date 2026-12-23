package one.zerosixteen.stackconnect.feature.authenticator.add

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorPresentation
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackErrorShown
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonSize
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoticeRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackProgressBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.allow_stackconnect_to_use_the_camera_in
import one.zerosixteen.stackconnect.core.resources.android_export_on_this_phone
import one.zerosixteen.stackconnect.core.resources.android_off
import one.zerosixteen.stackconnect.core.resources.android_on
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.camera_access_off
import one.zerosixteen.stackconnect.core.resources.choose_photo
import one.zerosixteen.stackconnect.core.resources.continue_with_scanned_codes
import one.zerosixteen.stackconnect.core.resources.enter_key_instead
import one.zerosixteen.stackconnect.core.resources.flashlight
import one.zerosixteen.stackconnect.core.resources.import_from_google_authenticator
import one.zerosixteen.stackconnect.core.resources.in_google_authenticator_tap_transfer
import one.zerosixteen.stackconnect.core.resources.no_camera
import one.zerosixteen.stackconnect.core.resources.of_codes_scanned
import one.zerosixteen.stackconnect.core.resources.open_settings
import one.zerosixteen.stackconnect.core.resources.point_the_camera_at_the_qr_code_shown_by
import one.zerosixteen.stackconnect.core.resources.scan_qr_code
import one.zerosixteen.stackconnect.core.resources.this_device_has_no_camera_choose_a
import one.zerosixteen.stackconnect.core.resources.this_device_has_no_camera_choose_a_photo
import one.zerosixteen.stackconnect.core.resources.this_isnt_a_google_authenticator_export
import one.zerosixteen.stackconnect.core.resources.try_again
import one.zerosixteen.stackconnect.feature.authenticator.platform.CameraAccess
import one.zerosixteen.stackconnect.feature.authenticator.platform.CameraPermission
import one.zerosixteen.stackconnect.feature.authenticator.platform.CameraView
import org.jetbrains.compose.resources.stringResource

/** @param total the QR codes of the export, 0 until the first was read. */
@Immutable
internal data class ScannerState(
    val isImport: Boolean = false,
    val count: Int = 0,
    val total: Int = 0,
    val problem: UiText? = null,
    val isReading: Boolean = false,
)

internal class ScannerActions(
    val onBack: () -> Unit = {},
    val onText: (String) -> Unit = {},
    val onEnterKey: () -> Unit = {},
    val onChoosePhoto: (() -> Unit)? = {},
    val onContinue: () -> Unit = {},
)

/** @param isCameraOn off behind the lock screen: nothing is read that the user does not see. */
@Composable
internal fun ScannerScreen(
    state: ScannerState,
    access: CameraAccess,
    actions: ScannerActions,
    isCameraOn: Boolean,
) {
    var isLightOn by remember { mutableStateOf(false) }
    var hasLight by remember { mutableStateOf(false) }
    var isBroken by remember { mutableStateOf(false) }
    val permission = if (isBroken) CameraPermission.NO_CAMERA else access.permission
    val isScanning = permission == CameraPermission.GRANTED && isCameraOn
    StackScaffold(
        topBar = { behavior ->
            StackTopAppBar(
                stringResource(if (state.isImport) Res.string.import_from_google_authenticator else Res.string.scan_qr_code),
                onBack = actions.onBack,
                actions = listOf(
                    StackAction(
                        stringResource(Res.string.flashlight) + ": " +
                            stringResource(if (isLightOn) Res.string.android_on else Res.string.android_off),
                        if (isLightOn) StackIcons.FlashlightOnFilled else StackIcons.FlashlightOffFilled,
                    ) { isLightOn = !isLightOn },
                ).takeIf { hasLight && isScanning }.orEmpty(),
                scrollBehavior = behavior,
            )
        },
    ) { padding ->
        when (permission) {
            CameraPermission.GRANTED -> Column(Modifier.fillMaxSize().padding(padding)) {
                Box(Modifier.weight(1f).fillMaxWidth().clipToBounds(), contentAlignment = Alignment.Center) {
                    if (isCameraOn) {
                        CameraView(isLightOn, { hasLight = it }, { isBroken = true }, actions.onText, Modifier.fillMaxSize())
                    }
                    ScanFrame()
                }
                ScanPanel(state, actions)
            }

            CameraPermission.ASKING -> StackLoading(Modifier.padding(padding))

            else -> NoCamera(permission, state, access, actions, Modifier.padding(padding))
        }
    }
}

/** Where to hold the code. The whole picture is searched all the same. */
@Composable
private fun ScanFrame() {
    Box(
        Modifier
            .padding(Spacing.xl)
            .widthIn(max = Spacing.xxxl * 7)
            .fillMaxSize(FRAME)
            .aspectRatio(1f)
            // White on any picture, in both themes.
            .border(Spacing.xs, Color.White, MaterialTheme.shapes.extraLarge),
    )
}

private const val FRAME = 0.7f

@Composable
private fun ScanPanel(state: ScannerState, actions: ScannerActions) {
    // At the largest text it may take half of the screen, and scrolls.
    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(
            Modifier.heightIn(max = Spacing.xxxl * 8).verticalScroll(rememberScrollState()).padding(screenMargin()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            ScanMessage(state)
            if (state.total > 1) {
                Text(
                    stringResource(Res.string.of_codes_scanned, state.count, state.total),
                    Modifier.alert(),
                    style = MaterialTheme.typography.titleMedium,
                )
                StackProgressBar(state.count / state.total.toFloat())
                StackButton(stringResource(Res.string.continue_with_scanned_codes), actions.onContinue, size = ButtonSize.MEDIUM)
            }
            OtherWays(state, actions)
        }
    }
}

@Composable
private fun ScanMessage(state: ScannerState) {
    val problem = state.problem?.asString()
    TrackErrorShown(problem, AnalyticsErrorPresentation.INLINE, AnalyticsErrorCategory.VALIDATION)
    when {
        state.isReading -> StackLoading(Modifier.fillMaxWidth())

        problem != null -> StackNoticeRow(problem, Modifier.alert(), StackIcons.Error, StatusTone.ERROR)

        else -> Text(
            stringResource(
                when {
                    state.isImport -> Res.string.in_google_authenticator_tap_transfer
                    else -> Res.string.point_the_camera_at_the_qr_code_shown_by
                },
            ),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
    }
    if (state.isImport && state.count == 0) {
        Text(
            stringResource(Res.string.android_export_on_this_phone),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun OtherWays(state: ScannerState, actions: ScannerActions) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.s, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        if (!state.isImport) {
            StackButton(
                stringResource(Res.string.enter_key_instead),
                actions.onEnterKey,
                emphasis = ButtonEmphasis.OUTLINED,
                icon = StackIcons.Keyboard,
            )
        }
        actions.onChoosePhoto?.let {
            StackButton(
                stringResource(Res.string.choose_photo),
                it,
                emphasis = ButtonEmphasis.OUTLINED,
                icon = StackIcons.PhotoLibrary,
                enabled = !state.isReading,
            )
        }
    }
}

@Composable
private fun NoCamera(
    permission: CameraPermission,
    state: ScannerState,
    access: CameraAccess,
    actions: ScannerActions,
    modifier: Modifier,
) {
    val isMissing = permission == CameraPermission.NO_CAMERA
    val message = when {
        !isMissing -> Res.string.allow_stackconnect_to_use_the_camera_in
        state.isImport -> Res.string.this_device_has_no_camera_choose_a
        else -> Res.string.this_device_has_no_camera_choose_a_photo
    }
    StackEmptyState(
        title = stringResource(if (isMissing) Res.string.no_camera else Res.string.camera_access_off),
        modifier = modifier,
        message = stringResource(message),
        icon = StackIcons.NoPhotography,
    ) {
        if (state.problem != null || state.isReading) ScanMessage(state.copy(isImport = false))
        if (state.total > 1) {
            Text(stringResource(Res.string.of_codes_scanned, state.count, state.total), style = MaterialTheme.typography.titleMedium)
            StackButton(stringResource(Res.string.continue_with_scanned_codes), actions.onContinue)
        }
        when (permission) {
            CameraPermission.DENIED -> StackButton(stringResource(Res.string.try_again), access.ask)
            CameraPermission.BLOCKED -> StackButton(stringResource(Res.string.open_settings), access.openSettings)
            else -> Unit
        }
        OtherWays(state, actions)
    }
}

@Composable
private fun PreviewScanner(state: ScannerState, permission: CameraPermission = CameraPermission.GRANTED) = PreviewTheme {
    ScannerScreen(state, CameraAccess(permission, {}, {}), ScannerActions(), isCameraOn = false)
}

@StackScreenPreview
@Composable
private fun ScannerPreview() = PreviewScanner(ScannerState())

@StackScreenPreview
@Composable
private fun ImportScannerPreview() = PreviewScanner(ScannerState(isImport = true, count = 1, total = 3))

@StackScreenPreview
@Composable
private fun ScannerProblemPreview() =
    PreviewScanner(ScannerState(isImport = true, problem = UiText.of(Res.string.this_isnt_a_google_authenticator_export)))

@StackScreenPreview
@Composable
private fun CameraBlockedPreview() = PreviewScanner(ScannerState(), CameraPermission.BLOCKED)

@StackScreenPreview
@Composable
private fun NoCameraPreview() = PreviewScanner(ScannerState(isImport = true), CameraPermission.NO_CAMERA)
