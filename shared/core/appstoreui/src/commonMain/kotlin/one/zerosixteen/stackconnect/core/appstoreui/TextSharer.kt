package one.zerosixteen.stackconnect.core.appstoreui

import androidx.compose.runtime.Composable

/** Hands a text to another app: `share(text, subject)`. On a computer it goes to the clipboard. */
fun interface TextSharer {
    operator fun invoke(text: String, subject: String)
}

@Composable
expect fun rememberTextSharer(): TextSharer
