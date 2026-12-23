package one.zerosixteen.stackconnect.core.appstoreui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection

@Composable
actual fun rememberTextSharer(): TextSharer = remember {
    TextSharer { text, _ -> Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null) }
}
