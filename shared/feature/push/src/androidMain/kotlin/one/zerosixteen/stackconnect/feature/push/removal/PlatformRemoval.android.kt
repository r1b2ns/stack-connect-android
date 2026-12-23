package one.zerosixteen.stackconnect.feature.push.removal

import android.content.Context
import android.os.Build
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import org.koin.android.ext.koin.androidContext
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import org.koin.core.module.Module
import org.koin.dsl.module

internal actual val platformRemovalModule: Module = module {
    single<RemovalRunner> {
        val context = androidContext()
        RemovalRunner {
            val work = OneTimeWorkRequestBuilder<RemovalWorker>()
                .apply {
                    // Before Android 12 expedited work needs a visible notification of its own.
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                }.build()
            val _ = WorkManager.getInstance(context).enqueueUniqueWork(RemovalWorker.NAME, ExistingWorkPolicy.KEEP, work)
        }
    }
}

/** Takes the webhooks back also when the user leaves the app, and goes on after the system ended it. */
internal class RemovalWorker(context: Context, parameters: WorkerParameters) :
    CoroutineWorker(context, parameters),
    KoinComponent {
    private val removal by inject<WebhookRemoval>()

    override suspend fun doWork(): Result {
        removal.run()
        return Result.success()
    }

    companion object {
        const val NAME = "push.removal"
    }
}
