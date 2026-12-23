package one.zerosixteen.stackconnect.core.push.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.common.ApplicationScope
import one.zerosixteen.stackconnect.core.push.live.LiveNotifications
import org.koin.core.component.KoinComponent
import org.koin.core.component.get

/** The buttons of the notifications, and the swipe that takes one away. */
class NotificationReceiver :
    BroadcastReceiver(),
    KoinComponent {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            NotificationIntents.ACTION_DECIDE -> decide(intent)
            NotificationIntents.ACTION_DISMISSED -> NotificationIntents.idOf(intent)?.let(::dismissed)
        }
    }

    private fun decide(intent: Intent) = get<PushWork>().decide(intent)

    private fun dismissed(key: String) {
        val pending = goAsync()
        val _ = get<CoroutineScope>(ApplicationScope).launch {
            try {
                get<LiveNotifications>().onDismissed(key)
            } finally {
                pending.finish()
            }
        }
    }
}

internal fun PushWork.decide(intent: Intent) {
    val request = intent.getStringExtra(NotificationIntents.EXTRA_REQUEST) ?: return
    val decision = intent.getStringExtra(NotificationIntents.EXTRA_DECISION) ?: return
    decide(request, decision, NotificationIntents.idOf(intent).orEmpty())
}
