package one.zerosixteen.stackconnect.android.inspector

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.network.ktor3.KtorNetworkFetcherFactory
import io.github.r1b2ns.stackaudit.Access
import io.github.r1b2ns.stackaudit.StackAudit
import io.github.r1b2ns.stackaudit.ui.StackAuditActivity
import io.github.r1b2ns.stackaudit.ui.StackAuditUi
import io.ktor.client.HttpClient
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.common.DebugInspector
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.security.AppLock
import one.zerosixteen.stackconnect.core.security.hideRecentsOf

/** What StackAudit is fed with. Made only when it starts: a launch first has to say which data it wants. */
class InspectorSources(
    val lock: AppLock,
    val flags: InspectorFlags,
    val preferences: InspectorPreferences,
    val recorder: CleanRecorder,
)

/** StackAudit in this app: https://github.com/r1b2ns/stack-audit. */
class StackAuditInspector(
    private val context: Context,
    private val mayStart: () -> Boolean,
    private val sources: () -> InspectorSources,
) : DebugInspector {
    private val log = StackLog.tag("StackAudit")
    private var started: InspectorSources? = null

    override val name = "StackAudit"
    override val isRunning: Boolean get() = started != null

    override fun start() {
        when {
            isRunning -> Unit
            mayStart() -> startCapture()
            else -> log.i { "Not started: the demo or a test" }
        }
    }

    /** Without asking the policy. Only a test calls it directly. */
    internal fun startCapture() {
        val parts = sources()
        StackAudit.start {
            secrets = InspectorSecretNames.rules()
            access = Access.Open
        }
        // In place of the one that the library registers, which knows nothing of the app lock. Shaking comes through here too.
        StackAudit.registerViewer { if (!parts.lock.status.value.isLocked) show() }
        StackAuditUi.shakeToOpen = true
        parts.flags.start()
        parts.preferences.start()
        watchImages(parts.recorder)
        started = parts
        log.i { "Started: shake the device, or Settings > Developer tools" }
    }

    override fun open(): Boolean = started
        ?.lock
        ?.status
        ?.value
        ?.isLocked == false && StackAudit.show()

    private fun show() =
        context.startActivity(Intent(context, StackAuditActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

    /** The pictures of the screens have a client of their own. */
    private fun watchImages(recorder: CleanRecorder) = SingletonImageLoader.setSafe { context ->
        val client = lazy { HttpClient { InspectorKtorExtension(recorder, "images").install(this) } }
        ImageLoader
            .Builder(context)
            .components { add(KtorNetworkFetcherFactory(client::value)) }
            .build()
    }

    /** Keeps the viewer behind the app lock, and closes one that the system brings back in a new process. */
    internal val guard = object : Application.ActivityLifecycleCallbacks {
        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
            if (activity !is StackAuditActivity) return
            val lock = started?.lock
            if (lock == null || lock.status.value.isLocked) activity.finish() else follow(lock, activity)
        }

        override fun onActivityStarted(activity: Activity) = Unit

        override fun onActivityResumed(activity: Activity) = Unit

        override fun onActivityPaused(activity: Activity) = Unit

        override fun onActivityStopped(activity: Activity) = Unit

        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit

        override fun onActivityDestroyed(activity: Activity) = Unit
    }

    private fun follow(lock: AppLock, viewer: ComponentActivity) {
        lock.hideRecentsOf(viewer)
        viewer.lifecycleScope.launch { lock.status.collect { if (it.isLocked) viewer.finish() } }
    }
}
