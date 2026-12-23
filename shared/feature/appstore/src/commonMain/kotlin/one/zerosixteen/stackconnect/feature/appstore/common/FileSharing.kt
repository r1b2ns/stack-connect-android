package one.zerosixteen.stackconnect.feature.appstore.common

import androidx.compose.runtime.Composable
import java.io.File

/** Hands a file of [shareFolder] to another app. `null` where the system has no share sheet. */
@Composable
internal expect fun rememberFileSharing(mimeType: String): ((File) -> Unit)?

/** Asks where to keep a copy of a file. [onDone] is not called when the user changes their mind. */
@Composable
internal expect fun rememberFileSaver(mimeType: String, onDone: (Boolean) -> Unit): (File) -> Unit

/** Temporary files that other apps may read. On Android it is in the cache of the app. */
internal fun shareFolder(): File = File(System.getProperty("java.io.tmpdir"), "appstore-exports")
