package one.zerosixteen.stackconnect.core.appstoreui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.io.IOException

@Composable
actual fun rememberFileSharing(mimeType: String): ((File) -> Unit)? = null

@Composable
actual fun rememberFileSaver(mimeType: String, onDone: (Boolean) -> Unit): (File) -> Unit {
    val scope = rememberCoroutineScope()
    return { file ->
        val dialog = FileDialog(null as Frame?, file.name, FileDialog.SAVE)
        dialog.file = file.name
        dialog.isVisible = true
        val folder = dialog.directory
        val name = dialog.file
        if (folder != null && name != null) {
            val _ = scope.launch { onDone(copy(file, File(folder, name))) }
        }
    }
}

@Composable
actual fun rememberFileOpener(mimeType: String): (File) -> Boolean = { file ->
    try {
        Desktop.getDesktop().open(file)
        true
    } catch (_: IOException) {
        false
    } catch (_: UnsupportedOperationException) {
        false
    }
}

private suspend fun copy(from: File, to: File): Boolean = withContext(Dispatchers.IO) {
    try {
        from.copyTo(to, overwrite = true)
        true
    } catch (_: IOException) {
        false
    }
}
