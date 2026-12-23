package one.zerosixteen.stackconnect.feature.accounts.platform

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.common.isOpenableLink
import one.zerosixteen.stackconnect.core.security.AppLock
import org.koin.compose.koinInject
import java.io.IOException

private val log = StackLog.tag("Accounts")

@Composable
internal actual fun rememberSystemActions(): SystemActions {
    val context = LocalContext.current
    return remember(context) { AndroidActions(context) }
}

private class AndroidActions(private val context: Context) : SystemActions {
    private val clipboard = context.getSystemService(ClipboardManager::class.java)

    /** With an empty session the browser opens a tab over the app. One that has no such tabs opens the page as usual. */
    override fun openLink(url: String) {
        if (!isOpenableLink(url)) return
        val intent = Intent(Intent.ACTION_VIEW, url.toUri())
            .putExtras(Bundle().apply { putBinder("android.support.customtabs.extra.SESSION", null) })
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            log.w { "No browser can open the page" }
        }
    }

    override fun copy(text: String) = clipboard.setPrimaryClip(ClipData.newPlainText(null, text))

    override fun share(text: String) {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        context.startActivity(Intent.createChooser(send, null))
    }

    override suspend fun pasted(): String? = clipboard.primaryClip
        ?.takeIf { it.itemCount > 0 }
        ?.getItemAt(0)
        ?.coerceToText(context)
        ?.toString()
        ?.ifEmpty { null }
}

/** The last ones are for storage apps that give a file the wrong type. */
private val FileKind.types: Array<String>
    get() = when (this) {
        FileKind.ANY -> arrayOf("*/*")
        FileKind.JSON -> arrayOf("application/json", "application/octet-stream", "text/plain")
    }

/** Choosing a file takes the app off the screen, but it is not leaving it: the lock is told. */
@Composable
internal actual fun rememberFilePicker(kind: FileKind, onChosen: (ChosenFile) -> Unit): () -> Unit {
    val context = LocalContext.current.applicationContext
    val lock = koinInject<AppLock>()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        lock.onSystemScreenClosed()
        if (uri != null) onChosen(DocumentFile(context, uri))
    }
    return { lock.aroundSystemScreen { launcher.launch(kind.types) } }
}

@Composable
internal actual fun rememberFileSaver(onDone: (Boolean) -> Unit): (OutgoingFile) -> Unit {
    val context = LocalContext.current.applicationContext
    val lock = koinInject<AppLock>()
    val scope = rememberCoroutineScope()
    val done = rememberUpdatedState(onDone)
    // Lost when the process dies behind the picker: the file is then exported again.
    val pending = remember { arrayOfNulls<OutgoingFile>(1) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(FILE_TYPE)) { uri ->
        lock.onSystemScreenClosed()
        val file = pending[0]
        pending[0] = null
        if (uri != null) scope.launch { done.value(file != null && write(context, uri, file.bytes)) }
    }
    return { file ->
        pending[0] = file
        lock.aroundSystemScreen { launcher.launch(file.name) }
    }
}

private suspend fun write(context: Context, uri: Uri, bytes: ByteArray): Boolean = withContext(Dispatchers.IO) {
    try {
        context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(bytes) } != null
    } catch (error: IOException) {
        log.w { "The file could not be saved: ${error::class.simpleName}" }
        false
    } catch (error: SecurityException) {
        log.w { "The file could not be saved: ${error::class.simpleName}" }
        false
    }
}

@Composable
internal actual fun rememberFileSharing(): (suspend (OutgoingFile) -> Boolean)? {
    val context = LocalContext.current
    val exports = koinInject<SharedExports>()
    return remember(context, exports) { { file -> context.share(exports.put(file)) } }
}

private fun Context.share(uri: Uri?): Boolean {
    if (uri == null) return false
    val send = Intent(Intent.ACTION_SEND)
        .setType(FILE_TYPE)
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    // The chooser reads the permission from the clip.
    send.clipData = ClipData.newRawUri(null, uri)
    return try {
        startActivity(Intent.createChooser(send, null))
        true
    } catch (error: ActivityNotFoundException) {
        log.w(error) { "No app can share the file" }
        false
    }
}

private inline fun AppLock.aroundSystemScreen(launch: () -> Unit) {
    onSystemScreenOpened()
    try {
        launch()
    } catch (error: ActivityNotFoundException) {
        onSystemScreenClosed()
        log.w(error) { "No app can choose a file" }
    }
}

@Composable
internal actual fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}

internal const val FILE_TYPE = "application/octet-stream"
