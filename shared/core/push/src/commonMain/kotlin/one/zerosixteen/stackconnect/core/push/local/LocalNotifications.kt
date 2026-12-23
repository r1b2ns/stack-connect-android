package one.zerosixteen.stackconnect.core.push.local

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import one.zerosixteen.stackconnect.core.catalog.body
import one.zerosixteen.stackconnect.core.catalog.label
import one.zerosixteen.stackconnect.core.catalog.stageLine
import one.zerosixteen.stackconnect.core.catalog.title
import one.zerosixteen.stackconnect.core.deliveries.Delivery
import one.zerosixteen.stackconnect.core.deliveries.DeliveryNotifier
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseAlert
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.navigation.DeepLink
import one.zerosixteen.stackconnect.core.push.hooks.AppStorePush
import one.zerosixteen.stackconnect.core.push.hooks.repository
import one.zerosixteen.stackconnect.core.push.notify.NotificationImage
import one.zerosixteen.stackconnect.core.push.notify.Notifier
import one.zerosixteen.stackconnect.core.push.notify.PushChannel
import one.zerosixteen.stackconnect.core.push.notify.PushNotification
import one.zerosixteen.stackconnect.core.push.notify.channel
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.and_more
import one.zerosixteen.stackconnect.core.resources.android_push_app_line
import one.zerosixteen.stackconnect.core.resources.android_push_new_reviews
import one.zerosixteen.stackconnect.core.resources.apps_changed_status
import one.zerosixteen.stackconnect.core.resources.google_play_release_updates
import one.zerosixteen.stackconnect.core.resources.new_reviews_6573
import one.zerosixteen.stackconnect.core.resources.received_a_new_review
import one.zerosixteen.stackconnect.core.sync.SyncChange
import one.zerosixteen.stackconnect.core.sync.SyncNotifications
import java.text.NumberFormat
import kotlin.time.Clock

/** What a sync in the background found, for everybody: neither the push service nor a subscription is needed. */
class LocalNotifications(private val notifier: Notifier, private val appStore: AppStorePush, private val clock: Clock) :
    SyncNotifications,
    DeliveryNotifier {
    /** App Store Connect already told of an app with a webhook. */
    override suspend fun withoutPushed(changes: List<SyncChange.StatusChange>): List<SyncChange.StatusChange> {
        if (changes.isEmpty()) return changes
        val pushed = appStore.apps
            .first()
            .filter { !it.isWebhookOff }
            .map { it.hook.accountId to it.app.appId }
        return changes.filter { (it.accountId to it.appId) !in pushed }
    }

    override suspend fun show(changes: SyncChange) {
        listOfNotNull(statusChanges(changes.statusChanges), newReviews(changes.newReviews), releases(changes.releaseAlerts))
            .forEach { notifier.show(it) }
    }

    override suspend fun notifyEnded(deliveries: List<Delivery>) = deliveries.take(MAX_DELIVERIES).forEach { delivery ->
        notifier.show(
            PushNotification(
                // It ends once: never two of them.
                tag = "delivery.${delivery.id}",
                channel = PushChannel.DELIVERIES,
                title = delivery.title,
                lines = listOf(delivery.stageLine(delivery.endedAt ?: clock.now())),
                subText = delivery.repository.fullPath,
                group = "deliveries",
                link = DeepLink.Delivery(delivery.accountId, delivery.repository.id, delivery.run.id).url,
            ),
        )
    }

    private fun statusChanges(changes: List<SyncChange.StatusChange>): PushNotification? {
        val first = changes.firstOrNull() ?: return null
        if (changes.size == 1) {
            return PushNotification(
                tag = "status.${first.accountId}.${first.appId}",
                channel = PushChannel.APP_STATUS,
                title = UiText.Plain(first.appName),
                lines = listOf(first.state.label.text),
                link = DeepLink.App(first.accountId, first.appId).url,
                image = NotificationImage.App(first.accountId, first.appId),
            )
        }
        return PushNotification(
            tag = "status",
            channel = PushChannel.APP_STATUS,
            title = UiText.of(Res.string.apps_changed_status, changes.size),
            lines = shortened(changes.map { ofApp(it.appName, it.state.label.text) }),
            link = DeepLink.Home.url,
        )
    }

    private fun newReviews(reviews: List<SyncChange.NewReview>): PushNotification? {
        val first = reviews.firstOrNull() ?: return null
        if (reviews.size == 1) {
            return PushNotification(
                tag = "reviews.${first.reviewId}",
                channel = PushChannel.REVIEWS,
                title = UiText.Plain(first.appName),
                lines = listOf(UiText.of(Res.string.received_a_new_review)),
                link = DeepLink.Review(first.accountId, first.appId, first.reviewId).url,
                image = NotificationImage.App(first.accountId, first.appId),
            )
        }
        val apps = reviews.groupBy { it.accountId to it.appId }.values
        return PushNotification(
            tag = "reviews",
            channel = PushChannel.REVIEWS,
            title = UiText.of(Res.string.new_reviews_6573),
            lines = shortened(apps.map { UiText.of(Res.plurals.android_push_new_reviews, it.size, it.first().appName, it.size) }),
            link = DeepLink.Home.url,
        )
    }

    private fun releases(alerts: List<GooglePlayReleaseAlert>): PushNotification? {
        val first = alerts.firstOrNull() ?: return null
        val isOneApp = alerts.all { it.accountId == first.accountId && it.packageName == first.packageName }
        if (isOneApp) {
            return PushNotification(
                tag = "googleplay-release.${first.accountId}.${first.packageName}",
                channel = PushChannel.APP_STATUS,
                title = UiText.Plain(first.appName),
                lines = shortened(alerts.map { it.body(::percent) }),
                link = DeepLink.App(first.accountId, first.packageName).url,
                image = NotificationImage.App(first.accountId, first.packageName),
            )
        }
        return PushNotification(
            tag = "googleplay-release",
            channel = PushChannel.APP_STATUS,
            title = UiText.of(Res.string.google_play_release_updates, alerts.size),
            lines = shortened(alerts.map { ofApp(it.appName, it.body(::percent)) }),
            link = DeepLink.Home.url,
        )
    }

    private fun ofApp(name: String, text: UiText): UiText = UiText.of(Res.string.android_push_app_line, name, text)

    private fun shortened(lines: List<UiText>): List<UiText> =
        if (lines.size <= MAX_LINES) lines else lines.take(MAX_LINES) + UiText.of(Res.string.and_more, lines.size - MAX_LINES)

    private fun percent(fraction: Double): String = NumberFormat.getPercentInstance().apply { maximumFractionDigits = 2 }.format(fraction)

    private companion object {
        const val MAX_LINES = 5
        const val MAX_DELIVERIES = 3
    }
}
