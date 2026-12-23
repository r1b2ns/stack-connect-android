package one.zerosixteen.stackconnect.core.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import kotlinx.coroutines.Job
import one.zerosixteen.stackconnect.core.analytics.generated.SyncTrigger
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** A lightweight sync. It never retries by itself: the next period does. */
class SyncWorker(
    context: Context,
    parameters: WorkerParameters,
    private val sync: (SyncRequest) -> Job,
    private val isAppVisible: () -> Boolean,
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val isPush = inputData.getBoolean(IS_PUSH, false)
        // In front of the user the app syncs by itself, and shows the news instead of notifying them.
        if (!isPush && isAppVisible()) return Result.success()
        val request = if (isPush) {
            SyncRequest(SyncMode.LIGHTWEIGHT, SyncTrigger.SILENT_PUSH, timeout = pushTimeout)
        } else {
            SyncRequest(SyncMode.LIGHTWEIGHT, timeout = periodicTimeout)
        }
        sync(request).join()
        return Result.success()
    }

    companion object {
        internal const val IS_PUSH = "isPush"
        private val pushTimeout = 17.seconds

        /** Android stops a worker after 10 minutes. */
        private val periodicTimeout = 9.minutes
    }
}

/** Creates the workers of this module. Set it in the app's `Configuration.Provider`. */
class SyncWorkerFactory(private val service: () -> SyncService, private val isAppVisible: () -> Boolean) : WorkerFactory() {
    override fun createWorker(appContext: Context, workerClassName: String, workerParameters: WorkerParameters): ListenableWorker? =
        if (workerClassName ==
            SyncWorker::class.java.name
        ) {
            SyncWorker(appContext, workerParameters, service()::sync, isAppVisible)
        } else {
            null
        }
}
