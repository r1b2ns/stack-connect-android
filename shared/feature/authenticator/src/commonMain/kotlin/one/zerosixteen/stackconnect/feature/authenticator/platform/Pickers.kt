package one.zerosixteen.stackconnect.feature.authenticator.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Opens the photo picker of the system, which needs no permission. `null` where there is none yet. */
@Composable
internal expect fun rememberPicturePicker(onPicked: (PickedFile) -> Unit): (() -> Unit)?

/** Opens the file picker of the system for a .json or .csv file. `null` where there is none yet. */
@Composable
internal expect fun rememberExportPicker(onPicked: (PickedFile) -> Unit): (() -> Unit)?

internal enum class CameraPermission {
    /** The device has no camera, or it does not start. */
    NO_CAMERA,

    /** The system asks the user right now. */
    ASKING,
    GRANTED,

    /** Refused, but the app may ask again. */
    DENIED,

    /** Only the settings of the system can change it. */
    BLOCKED,
}

internal class CameraAccess(val permission: CameraPermission, val ask: () -> Unit, val openSettings: () -> Unit)

/** Asks for the camera when it first shows, and looks again each time the app comes back. */
@Composable
internal expect fun rememberCameraAccess(): CameraAccess

/**
 * What the camera sees. [onText] gets the text of each QR code in it, again and again while one is in view.
 *
 * @param onReady whether it has a light, once the camera runs.
 * @param onUnavailable the camera does not start, for example because another app keeps it.
 */
@Composable
internal expect fun CameraView(
    isLightOn: Boolean,
    onReady: (hasLight: Boolean) -> Unit,
    onUnavailable: () -> Unit,
    onText: (String) -> Unit,
    modifier: Modifier = Modifier,
)
