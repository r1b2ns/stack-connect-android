package one.zerosixteen.stackconnect.core.files

import androidx.compose.runtime.Composable

/** A file the user chose, or another app gave. It is read where it is: the app keeps no copy of it. */
interface ChosenFile {
    suspend fun name(): String

    /** `null` when it cannot be read or is larger than [limit] bytes. */
    suspend fun read(limit: Int): ByteArray?
}

/** A file that is in memory until the user says where it goes. */
class OutgoingFile(val name: String, val bytes: ByteArray, val type: FileType)

/** @param mime what the file is saved and shared as */
enum class FileType(val mime: String) {
    /** The type of `.scbackup`, which the app opens too. */
    BACKUP("application/x-stackconnect-backup"),
    JSON("application/json"),
    CSV("text/csv"),
}

/** Opens the file picker of the system, for any file: storage apps give those of StackConnect no useful type. */
@Composable
expect fun rememberFilePicker(onChosen: (ChosenFile) -> Unit): () -> Unit

/** Asks where to save the file. [onDone] gets whether it was written; nothing when the user cancels. */
@Composable
expect fun rememberFileSaver(onDone: (Boolean) -> Unit): (OutgoingFile) -> Unit

/** Offers the file to other apps, `null` where there is no such thing. It answers `false` when no app takes it. */
@Composable
expect fun rememberFileSharing(): (suspend (OutgoingFile) -> Boolean)?

/** Opens a web page, in a tab of the browser over the app where there is one. */
@Composable
expect fun rememberLinkOpener(): (String) -> Unit

/** While it shows, the screen does not turn off by itself. */
@Composable
expect fun KeepScreenOn()
