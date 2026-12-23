package one.zerosixteen.stackconnect.core.designsystem.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDirection

/** Code, SHAs, keys, identifiers and one-time codes. They read from the left in every language: "123 456" is no "456 123". */
fun TextStyle.monospace(): TextStyle = copy(fontFamily = FontFamily.Monospace, textDirection = TextDirection.Ltr)

/** Digits of one width, for timers and columns of numbers. */
fun TextStyle.tabularNumbers(): TextStyle = copy(fontFeatureSettings = "tnum")

/** From this font size on, rows put their value under the title and buttons stack. */
val isLargeText: Boolean
    @Composable
    @ReadOnlyComposable
    get() = LocalDensity.current.fontScale >= LARGE_TEXT_SCALE

private const val LARGE_TEXT_SCALE = 1.5f
