package one.zerosixteen.stackconnect.core.push.notify

import android.content.Context
import android.os.Build
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import one.zerosixteen.stackconnect.core.model.CodeDeploymentDecision
import one.zerosixteen.stackconnect.core.model.StackJson
import one.zerosixteen.stackconnect.core.push.approval.ApprovalPerformer
import one.zerosixteen.stackconnect.core.push.approval.ApprovalRequest
import one.zerosixteen.stackconnect.core.push.hooks.PushDevice
import one.zerosixteen.stackconnect.core.push.hooks.RefreshLater
import one.zerosixteen.stackconnect.core.push.live.LiveNotifications
import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import java.util.concurrent.TimeUnit
import kotlin.time.Clock
import kotlin.time.Instant

/** Work of push that has to happen even when the system ends the app. */
internal class PushWork(private val workManager: () -> WorkManager, private val clock: Clock) : RefreshLater {
    /** One answer for each button: a second tap changes nothing. */
    fun decide(request: String, decision: String, tag: String) {
        val work = OneTimeWorkRequestBuilder<ApprovalWorker>()
            .setInputData(workDataOf(ApprovalWorker.REQUEST to request, ApprovalWorker.DECISION to decision))
            .apply {
                // Before Android 12 expedited work needs a visible notification of its own.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            }.build()
        val _ = workManager().enqueueUniqueWork("push.decide.$tag", ExistingWorkPolicy.KEEP, work)
    }

    fun stale(key: String, at: Instant) {
        val delay = (at - clock.now()).inWholeMilliseconds.coerceAtLeast(0)
        val work = OneTimeWorkRequestBuilder<StaleWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(StaleWorker.KEY to key))
            .build()
        val _ = workManager().enqueueUniqueWork("push.stale.$key", ExistingWorkPolicy.REPLACE, work)
    }

    /** Tells the push service the address of this device, now or once there is a connection, until it works. */
    override fun refreshLater() {
        val work = OneTimeWorkRequestBuilder<AddressWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, FIRST_RETRY_MINUTES, TimeUnit.MINUTES)
            .build()
        val _ = workManager().enqueueUniqueWork("push.address", ExistingWorkPolicy.KEEP, work)
    }

    private companion object {
        const val FIRST_RETRY_MINUTES = 1L
    }
}

/** Starts what the app needs before it reads its data, when a message or a worker is the first thing of the process. */
fun interface ProcessStart {
    fun start()
}

internal class ApprovalWorker(context: Context, parameters: WorkerParameters) :
    CoroutineWorker(context, parameters),
    KoinComponent {
    override suspend fun doWork(): Result {
        val request = inputData.getString(REQUEST) ?: return Result.failure()
        val decision = CodeDeploymentDecision.entries.find { it.name == inputData.getString(DECISION) } ?: return Result.failure()
        get<ProcessStart>().start()
        get<ApprovalPerformer>().perform(StackJson.decodeFromString(ApprovalRequest.serializer(), request), decision)
        return Result.success()
    }

    companion object {
        const val REQUEST = "request"
        const val DECISION = "decision"
    }
}

internal class StaleWorker(context: Context, parameters: WorkerParameters) :
    CoroutineWorker(context, parameters),
    KoinComponent {
    override suspend fun doWork(): Result {
        get<ProcessStart>().start()
        inputData.getString(KEY)?.let { get<LiveNotifications>().onStale(it) }
        return Result.success()
    }

    companion object {
        const val KEY = "key"
    }
}

internal class AddressWorker(context: Context, parameters: WorkerParameters) :
    CoroutineWorker(context, parameters),
    KoinComponent {
    override suspend fun doWork(): Result {
        get<ProcessStart>().start()
        return if (get<PushDevice>().refresh()) Result.success() else Result.retry()
    }
}
