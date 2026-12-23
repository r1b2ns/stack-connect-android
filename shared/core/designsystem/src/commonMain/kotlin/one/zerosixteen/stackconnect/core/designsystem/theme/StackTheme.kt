package one.zerosixteen.stackconnect.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalUriHandler

/**
 * The theme of every screen, dialog and preview.
 *
 * @param dynamicColor the user chose the colors of the device. Ignored where the system has none.
 */
@Composable
fun StackTheme(
    isDark: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val brand = if (isDark) BrandDarkColorScheme else BrandLightColorScheme
    val scheme = (if (dynamicColor) dynamicColorScheme(isDark) else null) ?: brand
    val extended = remember(scheme.primary, isDark) { extendedColors(scheme.primary, isDark) }
    val links = LocalUriHandler.current.let { system -> remember(system) { system as? LinkHandler ?: LinkHandler(system) } }
    CompositionLocalProvider(
        LocalIsDarkTheme provides isDark,
        LocalExtendedColors provides extended,
        LocalReducedMotion provides rememberReducedMotion(),
        LocalUriHandler provides links,
    ) {
        MaterialTheme(colorScheme = scheme, motionScheme = MotionScheme.standard(), content = content)
    }
}

/** For the fixed palettes, which have a light and a dark value. Everything else reads the color scheme. */
val LocalIsDarkTheme = staticCompositionLocalOf { false }

/** The user turned animations off: show the final state, never loop. */
val LocalReducedMotion = staticCompositionLocalOf { false }

/** `null` where the system has no dynamic color: before Android 12, on the desktop. */
@Composable
internal expect fun dynamicColorScheme(isDark: Boolean): ColorScheme?

/** Whether the switch for dynamic color makes sense on this device. */
expect val isDynamicColorAvailable: Boolean

@Composable
internal expect fun rememberReducedMotion(): Boolean
