package one.zerosixteen.stackconnect.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** How many dialogs, sheets and covers of the design system are open, so that the app puts nothing of its own over one. */
class OpenWindows {
    private val open = MutableStateFlow(0)
    val count: StateFlow<Int> = open.asStateFlow()

    internal fun onOpened() = open.update { it + 1 }

    internal fun onClosed() = open.update { it - 1 }
}

/** Set by the shell. */
val LocalOpenWindows = staticCompositionLocalOf<OpenWindows?> { null }

/** Every window of the design system calls it. */
@Composable
internal fun CountsAsOpenWindow() {
    val windows = LocalOpenWindows.current ?: return
    DisposableEffect(windows) {
        windows.onOpened()
        onDispose { windows.onClosed() }
    }
}
