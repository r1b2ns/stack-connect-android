package one.zerosixteen.stackconnect.core.designsystem.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import one.zerosixteen.stackconnect.core.designsystem.adaptive.WidthClass
import one.zerosixteen.stackconnect.core.designsystem.adaptive.currentWidthClass

object Spacing {
    val xxs = 2.dp
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
    val xxxl = 40.dp

    /** Between two fields of a form. */
    val betweenFields = 20.dp
}

object Sizes {
    val minTarget = 48.dp
    val icon = 24.dp
    val iconSmall = 20.dp
    val iconInText = 16.dp
    val iconHero = 48.dp

    /** Forms and texts do not get wider than this. */
    val maxContentWidth = 600.dp

    /** Lists and cards do not get wider than this in a pane alone on a wide window: a row reads from one end to the other. */
    val maxListWidth = 840.dp

    /** A button that fills its place stops here, in the middle of it. */
    val maxButtonWidth = 400.dp
    val maxActionBarWidth = 480.dp
    val maxDialogWidth = 560.dp
    val maxDialogHeight = 640.dp
}

/** What a screen leaves at each side when it is wider than its content, `null` in a window of its own such as a dialog. */
internal val LocalWideMargin = compositionLocalOf<Dp?> { null }

/** The side margin of a screen: 16 dp on compact width, 24 dp from medium, more when [Sizes.maxListWidth] leaves room. */
@Composable
fun screenMargin(): Dp = LocalWideMargin.current ?: if (currentWidthClass() == WidthClass.COMPACT) Spacing.l else Spacing.xl
