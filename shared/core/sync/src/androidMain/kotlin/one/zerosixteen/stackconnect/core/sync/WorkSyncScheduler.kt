package one.zerosixteen.stackconnect.core.sync

import android.os.Build
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

class WorkSyncScheduler(private val workManager: () -> WorkManager) : SyncScheduler {
    private val connected = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    override fun schedulePeriodic() {
        val request = PeriodicWorkRequestBuilder<SyncWorker>(INTERVAL_MINUTES, TimeUnit.MINUTES)
            .setInitialDelay(INTERVAL_MINUTES, TimeUnit.MINUTES)
            .setConstraints(connected)
            .build()
        val _ = workManager().enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    override fun requestNow() {
        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(connected)
            .setInputData(workDataOf(SyncWorker.IS_PUSH to true))
            .apply {
                // Before Android 12 expedited work needs a visible notification of its own.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            }.build()
        val _ = workManager().enqueueUniqueWork(PUSH, ExistingWorkPolicy.KEEP, request)
    }

    override fun cancel() {
        val _ = workManager().cancelUniqueWork(PERIODIC)
        val _ = workManager().cancelUniqueWork(PUSH)
    }

    companion object {
        const val PERIODIC = "sync.periodic"
        const val PUSH = "sync.push"
        private const val INTERVAL_MINUTES = 30L
    }
}
