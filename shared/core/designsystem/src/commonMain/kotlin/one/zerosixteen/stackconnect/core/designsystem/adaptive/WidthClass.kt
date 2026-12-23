package one.zerosixteen.stackconnect.core.designsystem.adaptive

import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.window.core.layout.WindowSizeClass

/** The width of the window, never of the device: it changes with a fold, a rotation or a split screen. */
enum class WidthClass(val minWidthDp: Int) {
    COMPACT(0),
    MEDIUM(600),
    EXPANDED(840),
    LARGE(1200),
    EXTRA_LARGE(1600),
}

fun WindowSizeClass.widthClass(): WidthClass = WidthClass.entries.last { isWidthAtLeastBreakpoint(it.minWidthDp) }

@Composable
fun currentWidthClass(): WidthClass = currentWindowAdaptiveInfoV2().windowSizeClass.widthClass()
