package one.zerosixteen.stackconnect.feature.projects.platform

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.security.AppLock
import org.koin.compose.koinInject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream

private val log = StackLog.tag("Projects")

/** Its own class: two providers of the same class cannot be in one app. */
internal class ProjectPhotosProvider : FileProvider()

/** Another app shows over this one meanwhile, but the user is not leaving: the lock is told. */
@Composable
internal actual fun rememberPhotoSources(onChosen: (ChosenPhoto) -> Unit, onDenied: () -> Unit): PhotoSources {
    val context = LocalContext.current.applicationContext
    val lock = koinInject<AppLock>()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        lock.onSystemScreenClosed()
        if (uri != null) onChosen { withContext(Dispatchers.IO) { context.squarePhoto(uri) } }
    }
    // The system may end the app while the camera is open.
    var target by rememberSaveable { mutableStateOf<String?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { isTaken ->
        lock.onSystemScreenClosed()
        val file = target?.let { context.photoFile(it) }
        target = null
        if (isTaken && file != null) onChosen { withContext(Dispatchers.IO) { context.takenPhoto(file) } } else file?.delete()
    }

    fun openCamera() {
        val name = "${System.currentTimeMillis()}.jpg"
        target = name
        lock.launch(onMissing = onDenied) { camera.launch(context.photoUri(name)) }
    }
    // The app declares the camera for the codes of the Authenticator, so the camera app may only be opened with the permission.
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
        if (isGranted) openCamera() else onDenied()
    }
    val hasCamera = remember { context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) }
    return PhotoSources(
        choose = {
            lock.launch { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
        },
        take = if (hasCamera) {
            {
                val isAllowed = context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                if (isAllowed) openCamera() else permission.launch(Manifest.permission.CAMERA)
            }
        } else {
            null
        },
    )
}

private fun AppLock.launch(onMissing: () -> Unit = {}, open: () -> Unit) {
    onSystemScreenOpened()
    try {
        open()
    } catch (error: ActivityNotFoundException) {
        onSystemScreenClosed()
        log.w(error) { "No app can give a photo" }
        onMissing()
    }
}

private fun Context.photoFile(name: String) = File(File(cacheDir, "project-photos").apply { mkdirs() }, name)

private fun Context.photoUri(name: String): Uri = FileProvider.getUriForFile(this, "$packageName.project.photos", photoFile(name))

private fun Context.takenPhoto(file: File): ByteArray? = try {
    squarePhoto { file.inputStream() }
} finally {
    file.delete()
}

private fun Context.squarePhoto(uri: Uri): ByteArray? = squarePhoto {
    contentResolver.openInputStream(uri) ?: throw FileNotFoundException()
}

/** Read no larger than needed, turned as the camera held it. `null` when it is no picture. */
private fun squarePhoto(open: () -> InputStream): ByteArray? = try {
    val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    val _ = open().use { BitmapFactory.decodeStream(it, null, size) }
    val sampling = BitmapFactory.Options().apply {
        inSampleSize = (minOf(size.outWidth, size.outHeight) / MAX_PHOTO_SIDE).coerceAtLeast(1)
    }
    val degrees = open().use { ExifInterface(it).rotationDegrees }
    open().use { BitmapFactory.decodeStream(it, null, sampling) }?.square(degrees)?.toJpeg()
} catch (error: IOException) {
    log.w(error) { "A photo could not be read" }
    null
} catch (error: SecurityException) {
    log.w(error) { "The app may not read the photo any more" }
    null
}

private fun Bitmap.square(degrees: Int): Bitmap {
    val side = minOf(width, height)
    val matrix = Matrix().apply {
        postRotate(degrees.toFloat())
        val scale = minOf(1f, MAX_PHOTO_SIDE.toFloat() / side)
        postScale(scale, scale)
    }
    return Bitmap.createBitmap(this, (width - side) / 2, (height - side) / 2, side, side, matrix, true)
}

private fun Bitmap.toJpeg(): ByteArray = ByteArrayOutputStream()
    .also {
        compress(Bitmap.CompressFormat.JPEG, PHOTO_QUALITY, it)
    }.toByteArray()
