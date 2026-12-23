package one.zerosixteen.stackconnect.core.designsystem.icon

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.sfSymbolIcons
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

/** @param contentDescription `null` when the icon only illustrates the text next to it. */
@Composable
fun StackIcon(
    icon: DrawableResource,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    tint: Color = LocalContentColor.current,
) {
    Icon(painterResource(icon), contentDescription, modifier.size(size), tint)
}

/** The icon for a symbol name stored by iOS, `null` when the app has none for it. */
fun iconForSfSymbol(name: String): DrawableResource? = sfSymbolIcons[name]

/** A mark that grows with the text beside it, at most to twice its size. */
@Composable
fun Dp.scaledWithText(): Dp = this * LocalDensity.current.fontScale.coerceIn(1f, MAX_SCALE)

private const val MAX_SCALE = 2f
