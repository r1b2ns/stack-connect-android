package one.zerosixteen.stackconnect.core.appstoreui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import kotlinx.coroutines.launch

/** Copies text that is no secret. Android 13 and later say it was copied; so does the app on the others. */
@Composable
fun rememberCopy(): (String) -> Unit {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    return remember(clipboard, scope) { { text -> val _ = scope.launch { clipboard.setClipEntry(textClipEntry(text)) } } }
}

expect fun textClipEntry(text: String): ClipEntry
