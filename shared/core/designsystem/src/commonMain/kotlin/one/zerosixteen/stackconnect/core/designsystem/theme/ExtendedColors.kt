package one.zerosixteen.stackconnect.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.materialkolor.blend.Blend
import com.materialkolor.palettes.TonalPalette

/** The four accent roles of one meaning. Text goes in [onContainer] on [container], or in [color] on a surface. */
@Immutable
data class SemanticColor(
    val color: Color,
    val onColor: Color,
    val container: Color,
    val onContainer: Color,
)

/** The meanings Material has no role for. Errors use the `error` roles of the scheme. */
@Immutable
data class ExtendedColors(
    val success: SemanticColor,
    val warning: SemanticColor,
    val info: SemanticColor,
    val merged: SemanticColor,
)

val LocalExtendedColors = staticCompositionLocalOf<ExtendedColors> { error("StackTheme is missing") }

val MaterialTheme.extendedColors: ExtendedColors
    @Composable
    @ReadOnlyComposable
    get() = LocalExtendedColors.current

/**
 * The fixed hues moved a little towards the primary color of the scheme, at the tones Material gives its accent
 * roles. The meaning of a color never changes, with dynamic color neither.
 */
fun extendedColors(primary: Color, isDark: Boolean): ExtendedColors {
    fun semantic(source: Long): SemanticColor {
        val palette = TonalPalette.fromInt(Blend.harmonize(source.toInt(), primary.toArgb()))

        fun tone(light: Int, dark: Int) = Color(palette.tone(if (isDark) dark else light))
        return SemanticColor(
            color = tone(light = 40, dark = 80),
            onColor = tone(light = 100, dark = 20),
            container = tone(light = 90, dark = 30),
            onContainer = tone(light = 30, dark = 90),
        )
    }
    return ExtendedColors(
        success = semantic(0xFF34C759),
        warning = semantic(0xFFFF9500),
        info = semantic(0xFF007AFF),
        merged = semantic(0xFFAF52DE),
    )
}

/** What something means, wherever it shows: a pill, an icon, a card or a series of a chart. */
enum class StatusTone { SUCCESS, WARNING, ERROR, INFO, MERGED, NEUTRAL }

fun StatusTone.colors(scheme: ColorScheme, extended: ExtendedColors): SemanticColor = when (this) {
    StatusTone.SUCCESS -> {
        extended.success
    }

    StatusTone.WARNING -> {
        extended.warning
    }

    StatusTone.INFO -> {
        extended.info
    }

    StatusTone.MERGED -> {
        extended.merged
    }

    StatusTone.ERROR -> {
        SemanticColor(scheme.error, scheme.onError, scheme.errorContainer, scheme.onErrorContainer)
    }

    StatusTone.NEUTRAL -> {
        SemanticColor(scheme.onSurfaceVariant, scheme.surface, scheme.surfaceContainerHighest, scheme.onSurfaceVariant)
    }
}

val StatusTone.colors: SemanticColor
    @Composable
    @ReadOnlyComposable
    get() = colors(MaterialTheme.colorScheme, LocalExtendedColors.current)
