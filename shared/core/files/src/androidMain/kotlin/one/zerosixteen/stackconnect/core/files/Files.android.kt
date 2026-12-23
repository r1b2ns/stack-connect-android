package one.zerosixteen.stackconnect.core.files

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.content.getSystemService
import androidx.core.net.toUri
import com.google.android.play.core.review.ReviewManagerFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.common.isOpenableLink
import one.zerosixteen.stackconnect.core.security.AppLock
import org.koin.compose.koinInject
import java.io.IOException

private val log = StackLog.tag("Files")

/** Choosing a file takes the app off the screen, but it is not leaving it: the lock is told. */
@Composable
actual fun rememberFilePicker(onCancel: () -> Unit, onChosen: (ChosenFile) -> Unit): () -> Unit {
    val context = LocalContext.current.applicationContext
    val lock = koinInject<AppLock>()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        lock.onSystemScreenClosed()
        if (uri != null) onChosen(DocumentFile(context, uri)) else onCancel()
    }
    return { lock.aroundSystemScreen { launcher.launch(arrayOf("*/*")) } }
}

/** `ActivityResultContracts.CreateDocument` takes the type before the file is known. */
private object SaveFile : ActivityResultContract<OutgoingFile, Uri?>() {
    override fun createIntent(context: Context, input: OutgoingFile): Intent = Intent(Intent.ACTION_CREATE_DOCUMENT)
        .addCategory(Intent.CATEGORY_OPENABLE)
        .setType(input.type.mime)
        .putExtra(Intent.EXTRA_TITLE, input.name)

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? = intent?.data
}

@Composable
actual fun rememberFileSaver(onDone: (Boolean) -> Unit): (OutgoingFile) -> Unit {
    val context = LocalContext.current.applicationContext
    val lock = koinInject<AppLock>()
    val scope = rememberCoroutineScope()
    val done = rememberUpdatedState(onDone)
    // Lost when the process dies behind the picker: the file is then exported again.
    val pending = remember { arrayOfNulls<OutgoingFile>(1) }
    val launcher = rememberLauncherForActivityResult(SaveFile) { uri ->
        lock.onSystemScreenClosed()
        val file = pending[0]
        pending[0] = null
        if (uri != null) scope.launch { done.value(file != null && write(context, uri, file.bytes)) }
    }
    return { file ->
        pending[0] = file
        lock.aroundSystemScreen { launcher.launch(file) }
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
actual fun rememberFileSharing(): (suspend (OutgoingFile) -> Boolean)? {
    val context = LocalContext.current
    val files = koinInject<SharedFiles>()
    return remember(context, files) { { file -> context.share(files.put(file), file.type) } }
}

private fun Context.share(uri: Uri?, type: FileType): Boolean {
    if (uri == null) return false
    val send = Intent(Intent.ACTION_SEND)
        .setType(type.mime)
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

/** With an empty session the browser opens a tab over the app. One that has no such tabs opens the page as usual. */
@Composable
actual fun rememberLinkOpener(): (String) -> Unit {
    val context = LocalContext.current
    return remember(context) {
        { url -> if (isOpenableLink(url)) context.openPage(url) else log.w { "An address of another kind was not opened" } }
    }
}

private fun Context.openPage(url: String) {
    val intent = Intent(Intent.ACTION_VIEW, url.toUri())
        .putExtras(Bundle().apply { putBinder("android.support.customtabs.extra.SESSION", null) })
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // What the error says quotes the address.
        log.w { "No browser can open the page" }
    }
}

@Composable
actual fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}

@Composable
actual fun rememberStoreOpener(): () -> Unit {
    val context = LocalContext.current
    val openLink = rememberLinkOpener()
    return {
        // A debug build has no page of its own.
        val id = context.packageName.removeSuffix(".debug")
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, "market://details?id=$id".toUri()))
        } catch (_: ActivityNotFoundException) {
            openLink("https://play.google.com/store/apps/details?id=$id")
        }
    }
}

@Composable
actual fun rememberReviewRequest(): ((onEnd: () -> Unit) -> Unit)? {
    val activity = LocalActivity.current ?: return null
    val lock = koinInject<AppLock>()
    return remember(activity, lock) {
        val reviews = ReviewManagerFactory.create(activity)
        val ask = { onEnd: () -> Unit ->
            val _ = reviews.requestReviewFlow().addOnCompleteListener { request ->
                if (request.isSuccessful && !activity.isFinishing) {
                    // The dialog is an activity of the store: showing it is not leaving the app.
                    lock.onSystemScreenOpened()
                    reviews.launchReviewFlow(activity, request.result).addOnCompleteListener {
                        lock.onSystemScreenClosed()
                        onEnd()
                    }
                } else {
                    log.i { "The store takes no review now: ${request.exception?.let { it::class.simpleName }}" }
                    onEnd()
                }
            }
        }
        ask
    }
}

@Composable
actual fun rememberTextCopier(): (String) -> Boolean {
    val context = LocalContext.current
    return remember(context) {
        { text ->
            context.getSystemService<ClipboardManager>()?.setPrimaryClip(ClipData.newPlainText(null, text))
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        }
    }
}
