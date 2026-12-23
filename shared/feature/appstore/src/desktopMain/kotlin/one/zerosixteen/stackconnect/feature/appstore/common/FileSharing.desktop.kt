package one.zerosixteen.stackconnect.feature.appstore.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.io.IOException

@Composable
internal actual fun rememberFileSharing(mimeType: String): ((File) -> Unit)? = null

@Composable
internal actual fun rememberFileSaver(mimeType: String, onDone: (Boolean) -> Unit): (File) -> Unit {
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

private suspend fun copy(from: File, to: File): Boolean = withContext(Dispatchers.IO) {
    try {
        from.copyTo(to, overwrite = true)
        true
    } catch (_: IOException) {
        false
    }
}
