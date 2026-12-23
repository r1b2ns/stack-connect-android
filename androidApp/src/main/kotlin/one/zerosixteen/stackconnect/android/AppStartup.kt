package one.zerosixteen.stackconnect.android

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import one.zerosixteen.stackconnect.core.common.AppDispatchers
import one.zerosixteen.stackconnect.core.common.AppInfo
import one.zerosixteen.stackconnect.core.common.DebugInspector
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.flags.RemoteFlagSource
import one.zerosixteen.stackconnect.core.rustcore.installCoreLogger
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.time.Duration.Companion.seconds

/** Work of a build type before the app reads its data. */
fun interface StartupTask {
    suspend fun run()
}

/**
 * What every process does once, whatever started it: the first screen, a worker or a notification. Never blocks
 * the caller.
 */
class AppStartup(
    private val scope: CoroutineScope,
    private val dispatchers: AppDispatchers,
    private val appInfo: AppInfo,
    private val remoteFlags: RemoteFlagSource,
    private val inspector: DebugInspector,
    private val tasks: List<StartupTask>,
    private val finishDeletion: suspend () -> Unit,
    private val data: () -> DataStartup,
) {
    private val isStarted = AtomicBoolean()

    fun start() {
        if (!isStarted.compareAndSet(false, true)) return
        // First, to see everything. Not in Application.onCreate: only the launch intent says whether this is the demo.
        inspector.start()
        remoteFlags.start()
        scope.launch {
            // Loads the native library.
            withContext(dispatchers.io) { installCoreLogger(appInfo.isDebug) }
            tasks.forEach { it.run() }
            // Before anything uses the accounts. A service that does not answer must not keep the app from its data.
            val finishing = scope.launch { finishDeletion() }
            withTimeoutOrNull(MAX_DELETION_WAIT) { finishing.join() }
            // Built here, off the main thread: it opens the database.
            data().start()
            StackLog.tag("App").i { "Started ${appInfo.versionName} (${appInfo.versionCode})" }
        }
    }

    private companion object {
        val MAX_DELETION_WAIT = 15.seconds
    }
}
