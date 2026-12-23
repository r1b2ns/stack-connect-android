package one.zerosixteen.stackconnect.core.sync

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import androidx.work.workDataOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import one.zerosixteen.stackconnect.core.analytics.generated.SyncTrigger
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@RunWith(RobolectricTestRunner::class)
class SyncWorkerTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val requests = mutableListOf<SyncRequest>()

    private fun run(isPush: Boolean, isAppVisible: Boolean): ListenableWorker.Result = runBlocking {
        TestListenableWorkerBuilder<SyncWorker>(context)
            .setInputData(workDataOf(SyncWorker.IS_PUSH to isPush))
            .setWorkerFactory(
                object : WorkerFactory() {
                    override fun createWorker(appContext: Context, workerClassName: String, workerParameters: WorkerParameters) =
                        SyncWorker(
                            appContext,
                            workerParameters,
                            sync = {
                                requests += it
                                CompletableDeferred(Unit)
                            },
                            isAppVisible = { isAppVisible },
                        )
                },
            ).build()
            .doWork()
    }

    @Test
    fun aPeriodIsLightAndEndsBeforeAndroidStopsIt() {
        assertEquals(ListenableWorker.Result.success(), run(isPush = false, isAppVisible = false))
        assertEquals(SyncRequest(SyncMode.LIGHTWEIGHT, SyncTrigger.BACKGROUND, screen = null, timeout = 9.minutes), requests.single())
    }

    @Test
    fun inFrontOfTheUserOnlyAPushSyncs() {
        assertEquals(ListenableWorker.Result.success(), run(isPush = false, isAppVisible = true))
        assertTrue(requests.isEmpty())
        run(isPush = true, isAppVisible = true)
        assertEquals(SyncTrigger.SILENT_PUSH to 17.seconds, requests.single().let { it.trigger to it.timeout })
    }

    @Test
    fun theScheduleIsUnique() {
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        val manager = WorkManager.getInstance(context)
        val scheduler = WorkSyncScheduler { manager }

        fun states(name: String) = manager.getWorkInfosForUniqueWork(name).get().map { it.state }
        repeat(2) {
            scheduler.schedulePeriodic()
            scheduler.requestNow()
        }
        assertEquals(listOf(WorkInfo.State.ENQUEUED), states(WorkSyncScheduler.PERIODIC))
        assertEquals(listOf(WorkInfo.State.ENQUEUED), states(WorkSyncScheduler.PUSH))
        scheduler.cancel()
        assertEquals(listOf(WorkInfo.State.CANCELLED), states(WorkSyncScheduler.PERIODIC))
    }
}
