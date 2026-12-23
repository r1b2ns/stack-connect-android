package one.zerosixteen.stackconnect.core.push.notify

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationChannelGroupCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.model.CodeDeploymentDecision
import one.zerosixteen.stackconnect.core.push.R
import one.zerosixteen.stackconnect.core.push.approval.ApprovalRequest
import one.zerosixteen.stackconnect.core.push.live.LiveNotification
import one.zerosixteen.stackconnect.core.push.live.LiveNotifier
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.approve
import one.zerosixteen.stackconnect.core.resources.ask_an_admin
import one.zerosixteen.stackconnect.core.resources.reject
import one.zerosixteen.stackconnect.core.resources.resolve
import org.jetbrains.compose.resources.getString
import java.util.Locale
import kotlin.time.Instant

/** The notifications of Android, one channel for each kind. */
internal class SystemNotifier(
    private val context: Context,
    private val images: NotificationImages,
    private val stale: (String, Instant) -> Unit,
) : Notifier,
    LiveNotifier {
    private val log = StackLog.tag("Notifications")
    private val manager = NotificationManagerCompat.from(context)
    private val intents = NotificationIntents(context)
    private val live = LiveStyle(context)
    private val preparing = Mutex()
    private var channelsLanguage: Locale? = null

    private val isAllowed: Boolean
        get() = manager.areNotificationsEnabled() &&
            (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || isGranted(Manifest.permission.POST_NOTIFICATIONS))

    private fun isGranted(permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    /** The names follow the language of the app. */
    suspend fun prepareChannels() = preparing.withLock {
        val language = Locale.getDefault()
        if (channelsLanguage == language) return@withLock
        manager.createNotificationChannelGroupsCompat(
            PushChannelGroup.entries.map { NotificationChannelGroupCompat.Builder(it.id).setName(getString(it.title)).build() },
        )
        manager.createNotificationChannelsCompat(
            PushChannel.entries.map {
                NotificationChannelCompat
                    .Builder(it.id, it.importance.value)
                    .setName(getString(it.title))
                    .setGroup(it.group.id)
                    // What follows a run is no news to count.
                    .setShowBadge(it.group != PushChannelGroup.LIVE)
                    .build()
            },
        )
        channelsLanguage = language
    }

    override suspend fun show(notification: PushNotification) {
        if (!isAllowed) return
        prepareChannels()
        val builder = builder(notification.channel, notification.title)
            .setSmallIcon(R.drawable.push_ic_app)
            .setContentText(withPlace(notification.lines.first().resolve(), notification.subText))
            .setStyle(styleOf(notification.lines, notification.subText))
            .setContentIntent(intents.open(notification.link))
            .setAutoCancel(true)
            .setSilent(notification.isSilent)
            .setLargeIcon(images.bitmap(notification.image))
            .setCategory(if (notification.channel == PushChannel.SUBSCRIPTION) Notification.CATEGORY_ERROR else null)
            .setGroup(notification.group)
        notification.approval?.let { addAnswers(builder, it) }
        notification.permissionRequest?.let {
            builder.addAction(R.drawable.push_ic_ask, getString(Res.string.ask_an_admin), intents.share(it, notification.tag))
        }
        post(notification.tag, builder.build())
        notification.group?.let { summarize(it, notification) }
    }

    override suspend fun show(notification: LiveNotification) {
        if (!isAllowed) return
        prepareChannels()
        val builder = builder(notification.channel, notification.title)
            .setContentIntent(intents.open(notification.link))
            .setDeleteIntent(intents.dismissed(notification.key))
            .setLargeIcon(images.bitmap(notification.image))
            .setOnlyAlertOnce(true)
            // Alone in its group: Android would hide the progress and the buttons of several under one line.
            .setGroup(notification.key)
        live.apply(builder, notification)
        notification.approval?.let { addAnswers(builder, it) }
        post(notification.key, builder.build())
    }

    override fun cancel(tag: String) {
        val shown = manager.activeNotifications
        manager.cancel(tag, ID)
        // The line above the group would stay without anything below it.
        val group = shown.find { it.tag == tag }?.notification?.group ?: return
        val isEmpty = shown.none { it.notification.group == group && it.tag != tag && it.tag != "$SUMMARY$group" }
        if (isEmpty) manager.cancel("$SUMMARY$group", ID)
    }

    override fun scheduleStale(key: String, at: Instant) = stale(key, at)

    override fun isBlocked(channel: PushChannel): Boolean =
        manager.getNotificationChannelCompat(channel.id)?.importance == NotificationManagerCompat.IMPORTANCE_NONE

    override fun openSettings(channel: PushChannel) = context.startActivity(
        Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .putExtra(Settings.EXTRA_CHANNEL_ID, channel.id)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )

    /** Names of apps, people and branches stay off a locked screen, unless the user lets it show them. */
    private suspend fun builder(channel: PushChannel, title: UiText): NotificationCompat.Builder {
        val hidden = NotificationCompat
            .Builder(context, channel.id)
            .setSmallIcon(R.drawable.push_ic_app)
            .setColor(ContextCompat.getColor(context, R.color.push_brand))
            .setContentTitle(getString(channel.title))
            .build()
        return NotificationCompat
            .Builder(context, channel.id)
            .setColor(ContextCompat.getColor(context, R.color.push_brand))
            .setContentTitle(title.resolve())
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(hidden)
    }

    private suspend fun styleOf(lines: List<UiText>, place: String?): NotificationCompat.Style {
        val texts = lines.map { it.resolve() }
        if (texts.size == 1) return NotificationCompat.BigTextStyle().bigText(texts.single()).setSummaryText(place)
        return NotificationCompat.InboxStyle().setSummaryText(place).also { style -> texts.forEach { style.addLine(it) } }
    }

    private suspend fun addAnswers(builder: NotificationCompat.Builder, request: ApprovalRequest) {
        builder.addAction(answer(R.drawable.push_ic_approve, getString(Res.string.approve), request, CodeDeploymentDecision.APPROVED))
        builder.addAction(answer(R.drawable.push_ic_reject, getString(Res.string.reject), request, CodeDeploymentDecision.REJECTED))
    }

    private fun answer(icon: Int, title: String, request: ApprovalRequest, decision: CodeDeploymentDecision) = NotificationCompat.Action
        .Builder(icon, title, intents.decide(request, decision))
        .setAuthenticationRequired(true)
        .setShowsUserInterface(!NotificationIntents.canAskForUnlock)
        .build()

    /** More than one of a repository or an app are shown as one, that opens. */
    private suspend fun summarize(group: String, latest: PushNotification) {
        val tag = "$SUMMARY$group"
        val count = manager.activeNotifications.count { it.notification.group == group && it.tag != tag }
        if (count < 2) return
        val summary = builder(latest.channel, latest.title)
            .setSmallIcon(R.drawable.push_ic_app)
            .setGroup(group)
            .setGroupSummary(true)
            .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN)
            .setAutoCancel(true)
            .setContentIntent(intents.open(null))
            .build()
        post(tag, summary)
    }

    @SuppressLint("MissingPermission")
    private fun post(tag: String, notification: Notification) = try {
        manager.notify(tag, ID, notification)
    } catch (error: SecurityException) {
        // The permission was taken back just now.
        log.w { "A notification was refused: ${error::class.simpleName}" }
    }

    private companion object {
        /** The tag tells them apart. */
        const val ID = 1
        const val SUMMARY = "group."
    }
}

/** Where it happened, after what happened: as `subText` it shares the line of the title, which is then cut. */
internal fun withPlace(text: String, place: String?): String = if (place.isNullOrEmpty()) text else "$text · $place"

private val PushChannel.Importance.value: Int
    get() = when (this) {
        PushChannel.Importance.LOW -> NotificationManagerCompat.IMPORTANCE_LOW
        PushChannel.Importance.DEFAULT -> NotificationManagerCompat.IMPORTANCE_DEFAULT
        PushChannel.Importance.HIGH -> NotificationManagerCompat.IMPORTANCE_HIGH
    }
