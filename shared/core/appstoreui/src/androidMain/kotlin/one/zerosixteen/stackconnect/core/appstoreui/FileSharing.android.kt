package one.zerosixteen.stackconnect.core.appstoreui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.security.AppLock
import org.koin.compose.koinInject
import java.io.File
import java.io.IOException

/** A class of its own: the manifest can hold each provider only once, and other features share files too. */
class AppStoreFilesProvider : FileProvider()

/** As in the manifest. */
private const val AUTHORITY = ".appstore.exports"
private val log = StackLog.tag("AppStore")

@Composable
actual fun rememberFileSharing(mimeType: String): ((File) -> Unit)? {
    val context = LocalContext.current
    return remember(context, mimeType) { { file -> context.share(file, mimeType) } }
}

private fun Context.share(file: File, mimeType: String) {
    val uri = FileProvider.getUriForFile(this, packageName + AUTHORITY, file)
    val send = Intent(Intent.ACTION_SEND)
        .setType(mimeType)
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    // The chooser reads the permission from the clip.
    send.clipData = ClipData.newRawUri(null, uri)
    try {
        startActivity(Intent.createChooser(send, null))
    } catch (error: ActivityNotFoundException) {
        log.w(error) { "No app can share the file" }
    }
}

@Composable
actual fun rememberFileOpener(mimeType: String): (File) -> Boolean {
    val context = LocalContext.current
    return remember(context, mimeType) { { file -> context.open(file, mimeType) } }
}

private fun Context.open(file: File, mimeType: String): Boolean = try {
    val uri = FileProvider.getUriForFile(this, packageName + AUTHORITY, file)
    startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, mimeType).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    true
} catch (error: ActivityNotFoundException) {
    log.w(error) { "No app can open the file" }
    false
}

/** Choosing a place takes the app off the screen, but it is not leaving it: the lock is told. */
@Composable
actual fun rememberFileSaver(mimeType: String, onDone: (Boolean) -> Unit): (File) -> Unit {
    val context = LocalContext.current.applicationContext
    val lock = koinInject<AppLock>()
    val scope = rememberCoroutineScope()
    val done = rememberUpdatedState(onDone)
    var pending by rememberSaveable { mutableStateOf<String?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(mimeType)) { uri ->
        lock.onSystemScreenClosed()
        val path = pending
        pending = null
        if (uri != null) scope.launch { done.value(path != null && context.copy(File(path), uri)) }
    }
    return { file ->
        pending = file.path
        lock.onSystemScreenOpened()
        try {
            launcher.launch(file.name)
        } catch (error: ActivityNotFoundException) {
            lock.onSystemScreenClosed()
            log.w(error) { "No app can choose a file" }
        }
    }
}

private suspend fun Context.copy(from: File, to: Uri): Boolean = withContext(Dispatchers.IO) {
    try {
        contentResolver.openOutputStream(to, "wt")?.use { out -> from.inputStream().use { it.copyTo(out) } } != null
    } catch (error: IOException) {
        log.w { "The file could not be saved: ${error::class.simpleName}" }
        false
    } catch (error: SecurityException) {
        log.w { "The file could not be saved: ${error::class.simpleName}" }
        false
    }
}
