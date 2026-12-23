package one.zerosixteen.stackconnect.feature.accounts.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable

/** What the screens of the accounts need from the system. */
@Stable
internal interface SystemActions {
    /** A web page, in a tab of the browser over the app. */
    fun openLink(url: String)

    /** For what is no secret. */
    fun copy(text: String)

    /** Offers a text to other apps. On a computer it goes to the clipboard. */
    fun share(text: String)

    /** `null` when there is no text to paste. */
    suspend fun pasted(): String?
}

@Composable
internal expect fun rememberSystemActions(): SystemActions

/** A file the user chose. It is read where it is: the app keeps no copy of it. */
interface ChosenFile {
    suspend fun name(): String

    /** `null` when it cannot be read or is larger than [limit] bytes. */
    suspend fun read(limit: Int): ByteArray?
}

/** What a file picker lets the user choose. */
internal enum class FileKind {
    /** Android does not know the type of a `.p8`. */
    ANY,
    JSON,
}

/** Opens the file picker of the system. */
@Composable
internal expect fun rememberFilePicker(kind: FileKind, onChosen: (ChosenFile) -> Unit): () -> Unit

/** A file for someone else, that is in memory until the user says where it goes. */
internal class OutgoingFile(val name: String, val bytes: ByteArray)

/** Asks where to save the file. [onDone] gets whether it was written; nothing when the user cancels. */
@Composable
internal expect fun rememberFileSaver(onDone: (Boolean) -> Unit): (OutgoingFile) -> Unit

/** Offers the file to other apps, `null` where there is no such thing. `false` when no app takes it. */
@Composable
internal expect fun rememberFileSharing(): (suspend (OutgoingFile) -> Boolean)?

/** While it shows, the screen does not turn off by itself. */
@Composable
internal expect fun KeepScreenOn()
