package one.zerosixteen.stackconnect.core.push.notify

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.PendingIntentCompat
import one.zerosixteen.stackconnect.core.analytics.generated.DeepLinkSource
import one.zerosixteen.stackconnect.core.model.CodeDeploymentDecision
import one.zerosixteen.stackconnect.core.model.StackJson
import one.zerosixteen.stackconnect.core.navigation.DeepLink
import one.zerosixteen.stackconnect.core.push.approval.ApprovalRequest
import one.zerosixteen.stackconnect.core.push.approval.PermissionMessage

/** A [DeepLinkSource] value beside a link: who sent it. */
const val EXTRA_LINK_SOURCE = "one.zerosixteen.stackconnect.LINK_SOURCE"

/** What a tap on a notification or on one of its buttons starts. */
internal class NotificationIntents(private val context: Context) {
    /** The links of the app open its own screen, which makes the way back. */
    fun open(link: String?): PendingIntent {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(link ?: DeepLink.Home.url))
            .setPackage(context.packageName)
            .putExtra(EXTRA_LINK_SOURCE, DeepLinkSource.NOTIFICATION.value)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return activity(intent)
    }

    /**
     * From Android 12 the system asks for the unlock before it runs the button. Before that a screen of ours has to, and the
     * answer goes from there.
     */
    fun decide(request: ApprovalRequest, decision: CodeDeploymentDecision): PendingIntent {
        val target = if (canAskForUnlock) NotificationReceiver::class.java else UnlockActivity::class.java
        val intent = Intent(context, target)
            .setAction(ACTION_DECIDE)
            // Two buttons differ by it: the system does not compare extras.
            .setData(own(decision.name, request.tag))
            .putExtra(EXTRA_REQUEST, StackJson.encodeToString(ApprovalRequest.serializer(), request))
            .putExtra(EXTRA_DECISION, decision.name)
        return if (canAskForUnlock) broadcast(intent) else activity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun dismissed(key: String): PendingIntent =
        broadcast(Intent(context, NotificationReceiver::class.java).setAction(ACTION_DISMISSED).setData(own("dismissed", key)))

    fun share(message: PermissionMessage, tag: String): PendingIntent = activity(
        Intent(context, PermissionShareActivity::class.java)
            .setData(own("share", tag))
            .putExtra(EXTRA_REQUEST, StackJson.encodeToString(PermissionMessage.serializer(), message))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )

    private fun activity(intent: Intent) =
        checkNotNull(PendingIntentCompat.getActivity(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT, false))

    private fun broadcast(intent: Intent) =
        checkNotNull(PendingIntentCompat.getBroadcast(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT, false))

    companion object {
        const val ACTION_DECIDE = "one.zerosixteen.stackconnect.push.DECIDE"
        const val ACTION_DISMISSED = "one.zerosixteen.stackconnect.push.DISMISSED"
        const val EXTRA_REQUEST = "request"
        const val EXTRA_DECISION = "decision"
        private const val OWN_SCHEME = "stackconnect-notification"

        val canAskForUnlock: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

        private fun own(kind: String, id: String): Uri = Uri.fromParts(OWN_SCHEME, "$kind/$id", null)

        /** What [own] made it with. */
        fun idOf(intent: Intent): String? = intent.data?.schemeSpecificPart?.substringAfter('/')
    }
}
