package one.zerosixteen.stackconnect.core.push.notify

import one.zerosixteen.stackconnect.core.push.approval.ApprovalRequest
import one.zerosixteen.stackconnect.core.push.approval.PermissionMessage
import one.zerosixteen.stackconnect.core.resources.UiText

/** The picture beside a notification. */
sealed interface NotificationImage {
    data class App(val accountId: String, val appId: String) : NotificationImage

    /** The letters of a code host. */
    data class Host(val name: String) : NotificationImage
}

/** A notification without buttons that stay on the screen: an alert, or what a sync found. */
data class PushNotification(
    /** A newer one with the same tag takes its place. */
    val tag: String,
    val channel: PushChannel,
    val title: UiText,
    /** More than one for a list. */
    val lines: List<UiText>,
    /** The path of the repository. */
    val subText: String? = null,
    val group: String? = null,
    /** A `stackconnect://` link; without one a tap opens the app. */
    val link: String? = null,
    val isSilent: Boolean = false,
    val image: NotificationImage? = null,
    /** Shows "Approve" and "Reject". */
    val approval: ApprovalRequest? = null,
    /** Shows "Ask an admin", which shares this message. */
    val permissionRequest: PermissionMessage? = null,
)

/** Shows notifications. On the desktop there are none. */
interface Notifier {
    /** Does nothing while the user does not allow notifications. */
    suspend fun show(notification: PushNotification)

    fun cancel(tag: String)

    /** The user turned this kind off in the settings of the system. */
    fun isBlocked(channel: PushChannel): Boolean

    fun openSettings(channel: PushChannel)
}
