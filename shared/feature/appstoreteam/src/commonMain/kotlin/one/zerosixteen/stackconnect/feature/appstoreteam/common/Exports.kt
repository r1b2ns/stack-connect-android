package one.zerosixteen.stackconnect.feature.appstoreteam.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.flow.Flow
import one.zerosixteen.stackconnect.core.appstoreui.rememberFileSaver
import one.zerosixteen.stackconnect.core.appstoreui.rememberFileSharing
import one.zerosixteen.stackconnect.core.common.AppError
import java.io.File
import java.util.UUID
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/** The share sheet of a phone and the file picker want to know what they get. */
internal enum class ExportType(val mime: String) {
    ZIP("application/zip"),
    IMAGE("image/*"),
    TEXT("text/plain"),
    CSV("text/csv"),
    CERTIFICATE("application/pkix-cert"),

    /** A type nobody knows: the picker would change the ending of the name to fit a known one. */
    PROFILE("application/octet-stream"),
}

/** A file for another app. @param saves the user asked for a copy on the device, and not to share it. */
internal class Export(val file: File, val type: ExportType, val saves: Boolean)

/** Gives each file that is ready to another app, or keeps it where the user says. */
@Composable
internal fun ExportFiles(exports: Flow<Export>, onSaved: (Boolean) -> Unit) {
    val share = ExportType.entries.associateWith { rememberFileSharing(it.mime) }
    val save = ExportType.entries.associateWith { rememberFileSaver(it.mime, onSaved) }
    val onReady by rememberUpdatedState { export: Export ->
        // A computer has no share sheet.
        val target = share[export.type]?.takeIf { !export.saves } ?: save.getValue(export.type)
        target(export.file)
    }
    LaunchedEffect(exports) { exports.collect { onReady(it) } }
}

/**
 * A new folder for one file: its name has to stay as it is. Android does not say when the other app has read a file, so the
 * folders go away with the first one after a day.
 */
internal fun newExportFolder(root: File, now: Instant): File {
    val oldest = (now - 1.days).toEpochMilliseconds()
    val folders = File(root, "team")
    folders
        .listFiles()
        .orEmpty()
        .filter { it.lastModified() < oldest }
        .forEach { val _ = it.deleteRecursively() }
    return File(folders, UUID.randomUUID().toString()).also { if (!it.mkdirs()) throw AppError.Storage() }
}
