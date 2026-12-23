package one.zerosixteen.stackconnect.core.designsystem.theme

import androidx.compose.runtime.Composable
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
    val maxDialogWidth = 560.dp
    val maxDialogHeight = 640.dp
}

/** The side margin of a screen: 16 dp on compact width, 24 dp from medium. */
@Composable
fun screenMargin(): Dp = if (currentWidthClass() == WidthClass.COMPACT) Spacing.l else Spacing.xl
