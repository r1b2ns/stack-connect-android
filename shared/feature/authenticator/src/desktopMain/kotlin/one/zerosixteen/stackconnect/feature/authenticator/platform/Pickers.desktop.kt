package one.zerosixteen.stackconnect.feature.authenticator.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier

// The desktop app reads no pictures or files yet: the key can be typed.

@Composable
internal actual fun rememberPicturePicker(onPicked: (PickedFile) -> Unit): (() -> Unit)? = null

@Composable
internal actual fun rememberExportPicker(onPicked: (PickedFile) -> Unit): (() -> Unit)? = null

@Composable
internal actual fun rememberCameraAccess(): CameraAccess =
    remember { CameraAccess(CameraPermission.NO_CAMERA, ask = {}, openSettings = {}) }

@Composable
internal actual fun CameraView(
    isLightOn: Boolean,
    onReady: (hasLight: Boolean) -> Unit,
    onUnavailable: () -> Unit,
    onText: (String) -> Unit,
    modifier: Modifier,
) {
    LaunchedEffect(Unit) { onUnavailable() }
}
