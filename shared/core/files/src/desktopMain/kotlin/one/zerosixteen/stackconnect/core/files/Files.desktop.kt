package one.zerosixteen.stackconnect.core.files

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.io.File
import java.io.IOException
import java.net.URI

@Composable
actual fun rememberFilePicker(onCancel: () -> Unit, onChosen: (ChosenFile) -> Unit): () -> Unit {
    val chosen = rememberUpdatedState(onChosen)
    val cancelled = rememberUpdatedState(onCancel)
    return remember {
        {
            val file = chooseFile(FileDialog.LOAD, name = null)
            if (file != null) chosen.value(LocalFile(file)) else cancelled.value()
        }
    }
}

@Composable
actual fun rememberFileSaver(onDone: (Boolean) -> Unit): (OutgoingFile) -> Unit {
    val scope = rememberCoroutineScope()
    val done = rememberUpdatedState(onDone)
    return remember {
        { file ->
            chooseFile(FileDialog.SAVE, file.name)?.let { target ->
                scope.launch { done.value(write(target, file.bytes)) }
            }
        }
    }
}

private suspend fun write(target: File, bytes: ByteArray): Boolean = withContext(Dispatchers.IO) {
    try {
        target.writeBytes(bytes)
        true
    } catch (_: IOException) {
        false
    }
}

@Composable
actual fun rememberFileSharing(): (suspend (OutgoingFile) -> Boolean)? = null

@Composable
actual fun rememberLinkOpener(): (String) -> Unit = remember { { url -> Desktop.getDesktop().browse(URI(url)) } }

/** What needs it is short enough to end before a computer sleeps. */
@Composable
actual fun KeepScreenOn() = Unit

private fun chooseFile(mode: Int, name: String?): File? {
    val dialog = FileDialog(null as Frame?, "", mode)
    dialog.file = name
    dialog.isVisible = true
    return dialog.files.firstOrNull()
}

private class LocalFile(private val file: File) : ChosenFile {
    override suspend fun name(): String = file.name

    override suspend fun read(limit: Int, onTooLarge: () -> Unit): ByteArray? = withContext(Dispatchers.IO) {
        try {
            if (file.length() > limit) null.also { onTooLarge() } else file.readBytes()
        } catch (_: IOException) {
            null
        }
    }
}

/** The desktop app is in no store. */
@Composable
actual fun rememberStoreOpener(): () -> Unit {
    val openLink = rememberLinkOpener()
    return { openLink("https://github.com/r1b2ns/stack-connect-android/releases") }
}

@Composable
actual fun rememberReviewRequest(): ((onEnd: () -> Unit) -> Unit)? = null

@Composable
actual fun rememberTextCopier(): (String) -> Boolean = remember {
    { text ->
        Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)
        false
    }
}
