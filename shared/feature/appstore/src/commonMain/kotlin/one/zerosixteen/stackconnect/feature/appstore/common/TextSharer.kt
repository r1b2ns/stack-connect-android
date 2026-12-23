package one.zerosixteen.stackconnect.feature.appstore.common

import androidx.compose.runtime.Composable

/** Hands a text to another app: `share(text, subject)`. On a computer it goes to the clipboard. */
fun interface TextSharer {
    operator fun invoke(text: String, subject: String)
}

@Composable
internal expect fun rememberTextSharer(): TextSharer
