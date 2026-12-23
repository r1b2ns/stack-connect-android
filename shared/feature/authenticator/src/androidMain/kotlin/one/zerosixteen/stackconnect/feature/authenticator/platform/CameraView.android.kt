package one.zerosixteen.stackconnect.feature.authenticator.platform

import android.content.Context
import android.util.Size
import androidx.annotation.OptIn
import androidx.camera.compose.CameraXViewfinder
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraUnavailableException
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.InitializationException
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceRequest
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.awaitCancellation
import one.zerosixteen.stackconnect.core.common.StackLog
import java.util.concurrent.Executors

@Composable
internal actual fun CameraView(
    isLightOn: Boolean,
    onReady: (hasLight: Boolean) -> Unit,
    onUnavailable: () -> Unit,
    onText: (String) -> Unit,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val currentOnText by rememberUpdatedState(onText)
    val currentOnReady by rememberUpdatedState(onReady)
    val currentOnUnavailable by rememberUpdatedState(onUnavailable)
    var surface by remember { mutableStateOf<SurfaceRequest?>(null) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    val reader = remember { QrCodeReader { currentOnText(it) } }
    DisposableEffect(reader) { onDispose(reader::close) }

    LaunchedEffect(owner, reader) {
        val provider = context.cameraProvider()
        val selector = provider?.selector()
        if (provider == null || selector == null) {
            currentOnUnavailable()
            return@LaunchedEffect
        }
        val preview = Preview.Builder().build().apply { setSurfaceProvider { surface = it } }
        try {
            camera =
                provider.bindToLifecycle(owner, selector, preview, reader.analysis).also { currentOnReady(it.cameraInfo.hasFlashUnit()) }
            awaitCancellation()
        } catch (error: IllegalArgumentException) {
            StackLog.tag("Authenticator").w(error) { "The camera does not start" }
            currentOnUnavailable()
        } finally {
            provider.unbind(preview, reader.analysis)
        }
    }
    LaunchedEffect(camera, isLightOn) { camera?.takeIf { it.cameraInfo.hasFlashUnit() }?.cameraControl?.enableTorch(isLightOn) }
    surface?.let { CameraXViewfinder(it, modifier) }
}

private suspend fun Context.cameraProvider(): ProcessCameraProvider? = try {
    ProcessCameraProvider.awaitInstance(this)
} catch (error: InitializationException) {
    StackLog.tag("Authenticator").w(error) { "No camera could be found" }
    null
}

/** A computer or a tablet can have only a front camera. */
private fun ProcessCameraProvider.selector(): CameraSelector? = try {
    listOf(CameraSelector.DEFAULT_BACK_CAMERA, CameraSelector.DEFAULT_FRONT_CAMERA).firstOrNull(::hasCamera)
} catch (error: CameraUnavailableException) {
    StackLog.tag("Authenticator").w(error) { "The cameras cannot be asked" }
    null
}

/** Looks for QR codes in the newest picture of the camera, one at a time. What they say is never logged. */
private class QrCodeReader(private val onText: (String) -> Unit) {
    private val executor = Executors.newSingleThreadExecutor()
    private val scanner: BarcodeScanner = qrCodeScanner()

    val analysis: ImageAnalysis = ImageAnalysis
        .Builder()
        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
        // An export of ten codes is a dense QR code: the default 640 × 480 is too coarse for it.
        .setResolutionSelector(
            ResolutionSelector
                .Builder()
                .setResolutionStrategy(ResolutionStrategy(Size(1920, 1080), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER))
                .build(),
        ).build()
        .apply { setAnalyzer(executor, ::analyze) }

    @OptIn(ExperimentalGetImage::class)
    private fun analyze(frame: ImageProxy) {
        val image = frame.image ?: return frame.close()
        scanner
            .process(InputImage.fromMediaImage(image, frame.imageInfo.rotationDegrees))
            .addOnSuccessListener { found -> found.firstNotNullOfOrNull { it.rawValue }?.let(onText) }
            .addOnCompleteListener { frame.close() }
    }

    fun close() {
        analysis.clearAnalyzer()
        executor.shutdown()
        scanner.close()
    }
}
