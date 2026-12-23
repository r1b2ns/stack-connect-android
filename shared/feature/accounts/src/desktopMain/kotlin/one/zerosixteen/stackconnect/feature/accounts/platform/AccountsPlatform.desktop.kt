package one.zerosixteen.stackconnect.feature.accounts.platform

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
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.io.File
import java.io.IOException
import java.net.URI

@Composable
internal actual fun rememberSystemActions(): SystemActions = remember { DesktopActions }

private object DesktopActions : SystemActions {
    override fun openLink(url: String) = Desktop.getDesktop().browse(URI(url))

    override fun copy(text: String) = Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)

    override fun share(text: String) = copy(text)

    override suspend fun pasted(): String? = withContext(Dispatchers.IO) {
        val clipboard = Toolkit.getDefaultToolkit().systemClipboard
        if (clipboard.isDataFlavorAvailable(DataFlavor.stringFlavor)) clipboard.getData(DataFlavor.stringFlavor) as? String else null
    }
}

@Composable
internal actual fun rememberFilePicker(kind: FileKind, onChosen: (ChosenFile) -> Unit): () -> Unit {
    val chosen = rememberUpdatedState(onChosen)
    return remember { { chooseFile(FileDialog.LOAD, name = null)?.let { chosen.value(LocalFile(it)) } } }
}

@Composable
internal actual fun rememberFileSaver(onDone: (Boolean) -> Unit): (OutgoingFile) -> Unit {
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
internal actual fun rememberFileSharing(): (suspend (OutgoingFile) -> Boolean)? = null

private fun chooseFile(mode: Int, name: String?): File? {
    val dialog = FileDialog(null as Frame?, "", mode)
    dialog.file = name
    dialog.isVisible = true
    return dialog.files.firstOrNull()
}

private class LocalFile(private val file: File) : ChosenFile {
    override suspend fun name(): String = file.name

    override suspend fun read(limit: Int): ByteArray? = withContext(Dispatchers.IO) {
        try {
            if (file.length() > limit) null else file.readBytes()
        } catch (_: IOException) {
            null
        }
    }
}

/** What is short enough to end before a computer sleeps. */
@Composable
internal actual fun KeepScreenOn() = Unit
