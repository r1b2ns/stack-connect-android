package one.zerosixteen.stackconnect.android

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.common.AppDispatchers
import one.zerosixteen.stackconnect.core.common.AppInfo
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.flags.RemoteFlagSource
import one.zerosixteen.stackconnect.core.rustcore.installCoreLogger
import java.util.concurrent.atomic.AtomicBoolean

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
    private val tasks: List<StartupTask>,
    private val data: () -> DataStartup,
) {
    private val isStarted = AtomicBoolean()

    fun start() {
        if (!isStarted.compareAndSet(false, true)) return
        remoteFlags.start()
        scope.launch {
            // Loads the native library.
            withContext(dispatchers.io) { installCoreLogger(appInfo.isDebug) }
            tasks.forEach { it.run() }
            // Built here, off the main thread: it opens the database.
            data().start()
            StackLog.tag("App").i { "Started ${appInfo.versionName} (${appInfo.versionCode})" }
        }
    }
}
