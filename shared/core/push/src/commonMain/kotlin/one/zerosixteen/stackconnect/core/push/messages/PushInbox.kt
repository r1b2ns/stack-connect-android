package one.zerosixteen.stackconnect.core.push.messages

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.serializer
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.CacheType
import one.zerosixteen.stackconnect.core.push.live.LiveNotifications
import one.zerosixteen.stackconnect.core.push.notify.Notifier

/** The messages already handled, the newest last. */
@Serializable
private data class SeenMessages(val ids: List<String> = emptyList()) {
    companion object {
        val type = CacheType("PushSeenMessages", serializer())
        const val ID = "push.seen"
    }
}

/** What else happens with a message. Both return at once. */
interface InboxActions {
    /** A sync in the background, as the one of the schedule. */
    fun requestSync()

    /** Google Play told the push service of the subscription. */
    fun refreshSubscription()
}

/** Every message of the push service comes through here, whether the app shows or not. */
class PushInbox(
    private val alerts: AlertReader,
    private val live: LiveNotifications,
    private val notifier: Notifier,
    private val caches: CacheStore,
    private val actions: InboxActions,
) {
    private val log = StackLog.tag("Push")
    private val handling = Mutex()

    /** @param data the message as Firebase gives it. It is never logged. */
    suspend fun receive(data: Map<String, String>) = handling.withLock {
        val message = PushMessage.of(data) ?: return@withLock log.w { "A message this version cannot read" }
        val seen = caches.find(SeenMessages.type, SeenMessages.ID) ?: SeenMessages()
        // The push service sends a message again when it is not sure that it went out.
        if (message.id in seen.ids) return@withLock log.d { "A message came twice" }
        handle(message)
        // After it was shown: a process that dies before may show it twice, but never loses it.
        val _ = caches.save(SeenMessages.type, SeenMessages.ID, SeenMessages((seen.ids + message.id).takeLast(KEPT)), accountId = null)
    }

    /** Firebase dropped messages it kept for too long: only a sync tells what they were about. */
    fun onMessagesLost() = actions.requestSync()

    private suspend fun handle(message: PushMessage) {
        log.i { "Received $message" }
        when (val content = message.content) {
            is PushMessage.Content.Alert -> {
                notifier.show(alerts.read(message.id, content.alert))
                if (content.alert.category == BILLING) actions.refreshSubscription()
            }

            is PushMessage.Content.Live -> {
                live.onMessage(content.category, content.payload)
            }

            PushMessage.Content.Sync -> {
                actions.requestSync()
            }
        }
    }

    private companion object {
        const val KEPT = 300
        const val BILLING = "billing"
    }
}
