package one.zerosixteen.stackconnect.core.designsystem.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

/**
 * What has one order in every language: the digits of a code, the days of a chart, which is drawn from the left. The rest
 * of the screen follows the language of the device, also one the app is not translated to.
 */
@Composable
internal fun LeftToRight(content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr, content)
