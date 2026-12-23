package one.zerosixteen.stackconnect.core.push.notify

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.push.hooks.RefreshLater
import one.zerosixteen.stackconnect.core.push.messages.PushInbox
import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import kotlin.time.Duration.Companion.seconds

/** The messages of the push service, whether the app runs or not. The system calls it on a thread of its own and gives it 20 s. */
class PushMessagingService :
    FirebaseMessagingService(),
    KoinComponent {
    override fun onMessageReceived(message: RemoteMessage) {
        get<ProcessStart>().start()
        val isDone = runBlocking {
            withTimeoutOrNull(MOST) {
                get<PushInbox>().receive(message.data)
                true
            }
        }
        if (isDone == null) StackLog.tag("Push").w { "A message took too long" }
    }

    /** The address of the device changed. The screen of the app may be closed, so a worker tells the push service. */
    @Suppress("OVERRIDE_DEPRECATION")
    override fun onNewToken(token: String) = get<RefreshLater>().refreshLater()

    override fun onDeletedMessages() = get<PushInbox>().onMessagesLost()

    private companion object {
        val MOST = 15.seconds
    }
}
