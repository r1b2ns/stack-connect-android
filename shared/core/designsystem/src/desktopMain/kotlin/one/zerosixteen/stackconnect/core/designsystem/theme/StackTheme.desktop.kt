package one.zerosixteen.stackconnect.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable

actual val isDynamicColorAvailable: Boolean = false

@Composable
internal actual fun dynamicColorScheme(isDark: Boolean): ColorScheme? = null

@Composable
internal actual fun rememberReducedMotion(): Boolean = false
