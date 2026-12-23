package one.zerosixteen.stackconnect.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import one.zerosixteen.stackconnect.core.designsystem.icon.scaledWithText
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.monospace
import one.zerosixteen.stackconnect.core.designsystem.theme.tabularNumbers
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_seconds_left
import one.zerosixteen.stackconnect.core.resources.code_hidden
import org.jetbrains.compose.resources.stringResource

/** The seconds a code is still good for. In the last ones it changes color; the number says the same. */
@Composable
fun StackCountdownRing(progress: Float, secondsLeft: Int, isEnding: Boolean, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    val scheme = MaterialTheme.colorScheme
    val color = if (isEnding) scheme.error else scheme.primary
    val label = stringResource(Res.string.android_seconds_left, secondsLeft)
    Box(modifier.size(size.scaledWithText()).clearAndSetSemantics { contentDescription = label }, contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxSize(),
            color = color,
            strokeWidth = 3.dp,
            trackColor = scheme.surfaceContainerHighest,
        )
        Text(secondsLeft.toString(), style = MaterialTheme.typography.labelMedium.tabularNumbers(), color = color)
    }
}

/** The same countdown without its number, beside a text that says it. */
@Composable
fun StackProgressRing(progress: Float, isEnding: Boolean, modifier: Modifier = Modifier) {
    CircularProgressIndicator(
        progress = { progress },
        modifier = modifier.size(Sizes.icon.scaledWithText()).clearAndSetSemantics { },
        color = if (isEnding) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        strokeWidth = 3.dp,
        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    )
}

/**
 * A one-time code in groups of three. Hidden codes are dots: TalkBack does not get them either.
 *
 * @param isProminent the one code of a screen, instead of a row of a list.
 */
@Composable
fun StackOneTimeCode(
    code: String,
    modifier: Modifier = Modifier,
    isEnding: Boolean = false,
    isHidden: Boolean = false,
    isProminent: Boolean = false,
) {
    val typography = MaterialTheme.typography
    val grouped = groupedCode(if (isHidden) "•".repeat(code.length) else code)
    // Digit by digit, not "one hundred twenty-three thousand".
    val spoken = if (isHidden) stringResource(Res.string.code_hidden) else code.toList().joinToString(" ")
    Text(
        grouped,
        modifier.clearAndSetSemantics { contentDescription = spoken },
        style = (if (isProminent) typography.displaySmallEmphasized else typography.headlineSmallEmphasized).monospace(),
        color = if (isEnding) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
    )
}

/** `123456` as `123 456`, eight digits as `1234 5678`. */
fun groupedCode(code: String): String = code.chunked(if (code.length == 8) 4 else 3).joinToString(" ")

@StackPreview
@Composable
private fun OneTimeCodesPreview() = PreviewTheme {
    Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.l)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.l), verticalAlignment = Alignment.CenterVertically) {
            StackOneTimeCode("123456")
            StackCountdownRing(0.7f, 21, isEnding = false)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.l), verticalAlignment = Alignment.CenterVertically) {
            StackOneTimeCode("987654", isEnding = true)
            StackCountdownRing(0.1f, 3, isEnding = true)
        }
    }
}
