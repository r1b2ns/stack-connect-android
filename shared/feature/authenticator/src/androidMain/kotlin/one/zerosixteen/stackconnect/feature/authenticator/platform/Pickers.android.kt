package one.zerosixteen.stackconnect.feature.authenticator.platform

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.security.AppLock
import org.koin.compose.koinInject

@Composable
internal actual fun rememberPicturePicker(onPicked: (PickedFile) -> Unit): (() -> Unit)? {
    val pick = rememberPicker(ActivityResultContracts.PickVisualMedia(), onPicked)
    return { pick(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
}

@Composable
internal actual fun rememberExportPicker(onPicked: (PickedFile) -> Unit): (() -> Unit)? {
    val pick = rememberPicker(ActivityResultContracts.OpenDocument(), onPicked)
    return { pick(exportTypes) }
}

/** The last one is for storage apps that give an export the wrong type. */
private val exportTypes = arrayOf("application/json", "text/csv", "text/comma-separated-values", "text/plain", "*/*")

/** Choosing a file takes the app off the screen, but it is not leaving it: the lock is told. */
@Composable
private fun <I> rememberPicker(contract: ActivityResultContract<I, Uri?>, onPicked: (PickedFile) -> Unit): (I) -> Unit {
    val context = LocalContext.current.applicationContext
    val lock = koinInject<AppLock>()
    val launcher = rememberLauncherForActivityResult(contract) { uri ->
        lock.onSystemScreenClosed()
        if (uri != null) onPicked(UriFile(context, uri))
    }
    return { input ->
        lock.onSystemScreenOpened()
        try {
            launcher.launch(input)
        } catch (error: ActivityNotFoundException) {
            lock.onSystemScreenClosed()
            StackLog.tag("Authenticator").w(error) { "No app can choose a file" }
        }
    }
}

private fun Context.mayUseCamera() = checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

@Composable
internal actual fun rememberCameraAccess(): CameraAccess {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val hasCamera = remember { context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) }
    // Turning the device while the system asks must not ask twice.
    var hasAsked by rememberSaveable { mutableStateOf(false) }
    var permission by rememberSaveable {
        mutableStateOf(
            when {
                !hasCamera -> CameraPermission.NO_CAMERA
                context.mayUseCamera() -> CameraPermission.GRANTED
                else -> CameraPermission.ASKING
            },
        )
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
        permission = when {
            isGranted -> CameraPermission.GRANTED
            activity?.shouldShowRequestPermissionRationale(Manifest.permission.CAMERA) == true -> CameraPermission.DENIED
            else -> CameraPermission.BLOCKED
        }
    }
    val ask by rememberUpdatedState {
        hasAsked = true
        permission = CameraPermission.ASKING
        launcher.launch(Manifest.permission.CAMERA)
    }
    LaunchedEffect(Unit) { if (permission == CameraPermission.ASKING && !hasAsked) ask() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (hasCamera && context.mayUseCamera()) permission = CameraPermission.GRANTED
    }
    return CameraAccess(permission, ask = { ask() }) {
        context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
        )
    }
}
