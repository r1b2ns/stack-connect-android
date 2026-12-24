package one.zerosixteen.stackconnect.core.security

import android.os.Build
import android.view.Window
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.WeakHashMap

/** A window is secure while anything on it asks for that: two screens overlap for a moment when one opens another. */
internal object SecureWindows {
    private val requests = WeakHashMap<Window, Int>()
    var isEnabled = true

    fun acquire(window: Window) {
        val count = (requests[window] ?: 0) + 1
        requests[window] = count
        if (count == 1 && isEnabled) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    fun release(window: Window) {
        val count = (requests[window] ?: return) - 1
        if (count > 0) {
            requests[window] = count
        } else {
            requests.remove(window)
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }
}

/** For debug builds only: every screen can be captured and mirrored, also the ones with secrets. Release builds never call it. */
fun allowCapturesOfProtectedWindows() {
    SecureWindows.isEnabled = false
}

@Composable
actual fun ProtectedWindow() {
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window) {
        SecureWindows.acquire(window)
        onDispose { SecureWindows.release(window) }
    }
}

@Composable
actual fun rememberSendToBackground(): (() -> Unit)? {
    val activity = LocalActivity.current ?: return null
    return remember(activity) { { activity.moveTaskToBack(true) } }
}

/** Tells the lock when the user leaves the app and comes back. Turning the device is neither. Call once per process. */
fun AppLock.followProcess() = ProcessLifecycleOwner.get().lifecycle.addObserver(
    object : DefaultLifecycleObserver {
        override fun onStart(owner: LifecycleOwner) = onForeground()

        override fun onStop(owner: LifecycleOwner) = onBackground()
    },
)

/**
 * With the lock on, the list of recent apps shows no content. Before Android 13 only a secure window does that, which
 * also blocks screenshots.
 */
fun AppLock.hideRecentsOf(activity: ComponentActivity) {
    activity.lifecycleScope.launch {
        var isSecure = false
        // Until the setting was read it counts as on.
        status.map { it.isEnabled || !it.isLoaded }.distinctUntilChanged().collect { isHidden ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                activity.setRecentsScreenshotEnabled(!isHidden)
            } else if (isHidden != isSecure) {
                isSecure = isHidden
                if (isHidden) SecureWindows.acquire(activity.window) else SecureWindows.release(activity.window)
            }
        }
    }
}
