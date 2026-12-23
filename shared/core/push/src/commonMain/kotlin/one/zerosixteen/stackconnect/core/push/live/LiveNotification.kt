package one.zerosixteen.stackconnect.core.push.live

import one.zerosixteen.stackconnect.core.push.approval.ApprovalRequest
import one.zerosixteen.stackconnect.core.push.notify.NotificationImage
import one.zerosixteen.stackconnect.core.push.notify.PushChannel
import one.zerosixteen.stackconnect.core.resources.UiText
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/** The little sign of a live notification. */
enum class LiveIcon { QUEUED, RUNNING, WAITING, PASSED, FAILED, STOPPED, IN_REVIEW }

/** One part of the bar, as long as the others. */
data class LiveSegment(val tone: LiveTone, val isHighlighted: Boolean = false)

/** What a notification that follows something shows. The system draws it: no view of our own. */
data class LiveNotification(
    val key: String,
    val channel: PushChannel,
    val icon: LiveIcon,
    val tone: LiveTone,
    val title: UiText,
    /** Where it stands: "Running · Test · unit". */
    val status: UiText,
    /** For the big form, under the status. */
    val details: List<UiText> = emptyList(),
    /** A word or two for the status bar. */
    val chip: UiText,
    val subText: UiText,
    val segments: List<LiveSegment>,
    /** Of the whole bar, 0 to 1; `null` when nobody knows. */
    val progress: Double?,
    /** The time that passes. `null`: no clock. */
    val since: Instant?,
    val isFinal: Boolean,
    val link: String?,
    val image: NotificationImage? = null,
    /** Shows "Approve" and "Reject". */
    val approval: ApprovalRequest? = null,
) {
    /** How long the end stays when the user does not take it away. */
    val timeout: Duration? get() = STAYS.takeIf { isFinal }

    private companion object {
        val STAYS = 4.hours
    }
}

/** Shows live notifications. On the desktop there are none. */
interface LiveNotifier {
    /** Takes the place of the one with the same key, without a sound. */
    suspend fun show(notification: LiveNotification)

    /** @param tag its key */
    fun cancel(tag: String)

    /** Calls [LiveNotifications.onStale] at [at], also when the app is not running. A later call for the key replaces it. */
    fun scheduleStale(key: String, at: Instant)
}
