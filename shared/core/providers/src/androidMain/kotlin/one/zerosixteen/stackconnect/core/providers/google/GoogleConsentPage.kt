package one.zerosixteen.stackconnect.core.providers.google

import android.app.Activity
import android.app.PendingIntent
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.CompletableDeferred

/** What came back from the page of Google. */
internal sealed interface ConsentResult {
    class Answered(val data: Intent) : ConsentResult

    data object Closed : ConsentResult

    data object DidNotOpen : ConsentResult
}

/**
 * The page of Google over the app. It needs an activity: see [attach].
 *
 * @param onOpen before it opens: going there is not leaving the app
 */
class GoogleConsentPage(private val onOpen: () -> Unit = {}, private val onClose: () -> Unit = {}) {
    private var launcher: ActivityResultLauncher<IntentSenderRequest>? = null
    private var answer: CompletableDeferred<ConsentResult>? = null

    /** Call in `onCreate`. A page that is open when the activity is made anew answers to the new one. */
    fun attach(activity: ComponentActivity) {
        val attached = activity.registerForActivityResult(StartIntentSenderForResult()) { result ->
            answer?.complete(consentResult(result.resultCode, result.data))
        }
        launcher = attached
        activity.lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onDestroy(owner: LifecycleOwner) {
                    if (activity.isChangingConfigurations || launcher !== attached) return
                    launcher = null
                    answer?.complete(ConsentResult.Closed)
                }
            },
        )
    }

    /** On the main thread, one at a time. */
    internal suspend fun show(page: PendingIntent): ConsentResult {
        val open = launcher ?: return ConsentResult.DidNotOpen
        val waiting = CompletableDeferred<ConsentResult>()
        answer = waiting
        onOpen()
        return try {
            open.launch(IntentSenderRequest.Builder(page.intentSender).build())
            waiting.await()
        } finally {
            answer = null
            onClose()
        }
    }
}

internal fun consentResult(resultCode: Int, data: Intent?): ConsentResult = when {
    data?.hasExtra(StartIntentSenderForResult.EXTRA_SEND_INTENT_EXCEPTION) == true -> ConsentResult.DidNotOpen

    // Google puts why it failed in the data also when the result is "cancelled".
    data != null -> ConsentResult.Answered(data)

    resultCode == Activity.RESULT_CANCELED -> ConsentResult.Closed

    else -> ConsentResult.DidNotOpen
}
