package one.zerosixteen.stackconnect.core.designsystem.theme

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

/*
 * Colors tied to something outside the app: a brand, a kind of line in a diff, a kind of revenue. They follow
 * neither the scheme nor dynamic color.
 */

/** Text and background of one kind of line. */
@Immutable
data class TintPair(val text: Color, val background: Color)

@Immutable
data class DiffColors(val added: TintPair, val removed: TintPair, val hunk: TintPair, val changed: TintPair) {
    companion object {
        val Light = DiffColors(
            added = TintPair(Color(0xFF0B7A43), Color(0xFFE3F4EA)),
            removed = TintPair(Color(0xFFB42318), Color(0xFFFDECEC)),
            hunk = TintPair(Color(0xFF0B3D7A), Color(0xFFE5F0FF)),
            changed = TintPair(Color(0xFF8A4B00), Color(0xFFFFF1DB)),
        )
        val Dark = DiffColors(
            added = TintPair(Color(0xFF6FDC9A), Color(0xFF173524)),
            removed = TintPair(Color(0xFFFF9089), Color(0xFF3F1C1B)),
            hunk = TintPair(Color(0xFFA9C9FF), Color(0xFF172840)),
            changed = TintPair(Color(0xFFFFC27A), Color(0xFF3D2A10)),
        )

        val current: DiffColors
            @Composable
            @ReadOnlyComposable
            get() = if (LocalIsDarkTheme.current) Dark else Light
    }
}

/** The parts of code. They are read on the screen and on the backgrounds of [DiffColors]. */
@Immutable
data class CodeColors(val keyword: Color, val string: Color, val number: Color, val comment: Color) {
    companion object {
        val Light = CodeColors(Color(0xFF8E2A8B), Color(0xFF9A3B10), Color(0xFF1C4FA0), Color(0xFF4F5B66))
        val Dark = CodeColors(Color(0xFFFF9BD2), Color(0xFFFFB68A), Color(0xFFA9C9FF), Color(0xFFB2BCC6))

        val current: CodeColors
            @Composable
            @ReadOnlyComposable
            get() = if (LocalIsDarkTheme.current) Dark else Light
    }
}

/** Background and text of a block of code, the same in light and dark. */
object CodeBlockColors {
    val background = Color(0xFF1C1C1E)
    val text = Color(0xFFF2F2F7)
}

/** The pills of the network audit. The dark fills are the tints of iOS already mixed with the dark surface. */
@Immutable
data class AuditColors(
    val blue: TintPair,
    val orange: TintPair,
    val purple: TintPair,
    val green: TintPair,
    val red: TintPair,
    val indigo: TintPair,
) {
    companion object {
        val Light = AuditColors(
            blue = TintPair(Color(0xFF004A9E), Color(0xFFE5F0FF)),
            orange = TintPair(Color(0xFF8A3B00), Color(0xFFFFEBD9)),
            purple = TintPair(Color(0xFF4B2A9B), Color(0xFFEFE6FF)),
            green = TintPair(Color(0xFF1B6B32), Color(0xFFE6F5EA)),
            red = TintPair(Color(0xFFB3001A), Color(0xFFFFE5E8)),
            indigo = TintPair(Color(0xFF3634A3), Color(0xFFEBEBFF)),
        )
        val Dark = AuditColors(
            blue = TintPair(Color(0xFF64B5FF), Color(0xFF182F4B)),
            orange = TintPair(Color(0xFFFFB35C), Color(0xFF4E381A)),
            purple = TintPair(Color(0xFFD7A6FF), Color(0xFF3F284D)),
            green = TintPair(Color(0xFF6EE08E), Color(0xFF20432A)),
            red = TintPair(Color(0xFFFF7A70), Color(0xFF4E2527)),
            indigo = TintPair(Color(0xFFB9B7FF), Color(0xFF2C2B4F)),
        )

        val current: AuditColors
            @Composable
            @ReadOnlyComposable
            get() = if (LocalIsDarkTheme.current) Dark else Light
    }
}

object RevenueColors {
    val newSubscription = Color(0xFF1F7A3D)
    val renewal = Color(0xFF0A84FF)
    val purchase = Color(0xFF5E5CE6)
    val refund = Color(0xFFD70015)
    val cancellation = Color(0xFFC25E00)
    val billingProblem = Color(0xFFA1780A)
    val appStore = Color(0xFF0A6CD6)
    val googlePlay = Color(0xFF01875F)
}

object WorkItemColors {
    val bug = Color(0xFFCC293D)
    val story = Color(0xFF009CCC)
    val task = Color(0xFFF2CC1C)
    val feature = Color(0xFF783B94)
    val epic = Color(0xFFFF7A00)
}

/** The color a code host gives a label: six hexadecimal digits. `null` for anything else. */
fun labelColorOf(hex: String?): Color? = hex?.takeIf { it.length == HEX_DIGITS }?.toLongOrNull(radix = 16)?.let { Color(OPAQUE or it) }

private const val HEX_DIGITS = 6
private const val OPAQUE = 0xFF000000L

/** The tiles of navigation rows and feature icons. Dark enough for a white icon (3:1). */
object TileColors {
    val blue = Color(0xFF0A6CFF)
    val green = Color(0xFF248A3D)
    val orange = Color(0xFFD96C00)
    val red = Color(0xFFE0322B)
    val purple = Color(0xFFA44BD3)
    val pink = Color(0xFFE82A50)
    val teal = Color(0xFF26899B)
    val indigo = Color(0xFF5856D6)
    val yellow = Color(0xFFA47800)
    val gray = Color(0xFF76767B)
}

/** The Android robot next to a name. */
val androidGlyphColor: Color
    @Composable
    @ReadOnlyComposable
    get() = if (LocalIsDarkTheme.current) Color(0xFF45BF66) else Color(0xFF1A8038)
