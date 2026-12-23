package one.zerosixteen.stackconnect.core.push.notify

import one.zerosixteen.stackconnect.core.deliveries.DeliveryStageKind.CI
import one.zerosixteen.stackconnect.core.model.PushAlertCategory
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_push_channel_accounts
import one.zerosixteen.stackconnect.core.resources.android_push_channel_app_status
import one.zerosixteen.stackconnect.core.resources.android_push_channel_approvals
import one.zerosixteen.stackconnect.core.resources.android_push_channel_ci
import one.zerosixteen.stackconnect.core.resources.android_push_channel_deliveries
import one.zerosixteen.stackconnect.core.resources.android_push_channel_group_app
import one.zerosixteen.stackconnect.core.resources.android_push_channel_live_reviews
import one.zerosixteen.stackconnect.core.resources.android_push_channel_live_runs
import one.zerosixteen.stackconnect.core.resources.android_push_channel_stars
import one.zerosixteen.stackconnect.core.resources.code
import one.zerosixteen.stackconnect.core.resources.deployments
import one.zerosixteen.stackconnect.core.resources.live
import one.zerosixteen.stackconnect.core.resources.pull_requests
import one.zerosixteen.stackconnect.core.resources.push_settings_sub_header
import one.zerosixteen.stackconnect.core.resources.releases_security
import one.zerosixteen.stackconnect.core.resources.revenue
import one.zerosixteen.stackconnect.core.resources.reviews
import one.zerosixteen.stackconnect.core.resources.stores
import one.zerosixteen.stackconnect.core.resources.testflight
import org.jetbrains.compose.resources.StringResource

/** The groups of channels in the settings of the system. */
enum class PushChannelGroup(val id: String, val title: StringResource) {
    CODE("code", Res.string.code),
    STORES("stores", Res.string.stores),
    LIVE("live", Res.string.live),
    APP("app", Res.string.android_push_channel_group_app),
}

/**
 * What the user can silence on its own in the settings of the system. The ids are fixed: another id is another channel, with
 * the choices of the user gone.
 */
enum class PushChannel(
    val id: String,
    val group: PushChannelGroup,
    val title: StringResource,
    val importance: Importance = Importance.DEFAULT,
) {
    PULL_REQUESTS("pull_requests", PushChannelGroup.CODE, Res.string.pull_requests),
    CI("ci", PushChannelGroup.CODE, Res.string.android_push_channel_ci),
    DEPLOYMENTS("deployments", PushChannelGroup.CODE, Res.string.deployments),
    DEPLOYMENT_APPROVAL("deployment_approval", PushChannelGroup.CODE, Res.string.android_push_channel_approvals, Importance.HIGH),
    RELEASES_SECURITY("releases_security", PushChannelGroup.CODE, Res.string.releases_security),
    STARS("stars", PushChannelGroup.CODE, Res.string.android_push_channel_stars, Importance.LOW),
    APP_STATUS("app_status", PushChannelGroup.STORES, Res.string.android_push_channel_app_status),
    TESTFLIGHT("testflight", PushChannelGroup.STORES, Res.string.testflight),
    REVIEWS("reviews", PushChannelGroup.STORES, Res.string.reviews),
    REVENUE("revenue", PushChannelGroup.STORES, Res.string.revenue),
    LIVE_RUNS("live_runs", PushChannelGroup.LIVE, Res.string.android_push_channel_live_runs),
    LIVE_REVIEWS("live_reviews", PushChannelGroup.LIVE, Res.string.android_push_channel_live_reviews),
    DELIVERIES("deliveries", PushChannelGroup.APP, Res.string.android_push_channel_deliveries),
    ACCOUNTS("accounts", PushChannelGroup.APP, Res.string.android_push_channel_accounts),
    SUBSCRIPTION("subscription", PushChannelGroup.APP, Res.string.push_settings_sub_header, Importance.HIGH),
    ;

    enum class Importance { LOW, DEFAULT, HIGH }

    companion object {
        /** By the category the push service names: the switches of the app, `test` and `billing`. */
        fun of(category: String): PushChannel = when (category) {
            "billing" -> SUBSCRIPTION

            // The test of App Store Connect: it has no switch.
            "test" -> APP_STATUS

            else -> PushAlertCategory.entries.find { it.raw == category }?.channel ?: APP_STATUS
        }
    }
}

/** Where the alerts of a category appear, or `null` for a category without alerts. */
val PushAlertCategory.channel: PushChannel?
    get() = when (this) {
        PushAlertCategory.REVIEW_REQUESTED,
        PushAlertCategory.PULL_REQUEST_REVIEW,
        PushAlertCategory.PULL_REQUEST_MERGED,
        PushAlertCategory.PULL_REQUEST_COMMENT,
        -> PushChannel.PULL_REQUESTS

        PushAlertCategory.PULL_REQUEST_CHECK_FAILED, PushAlertCategory.CI_FAILED_ON_DEFAULT_BRANCH -> PushChannel.CI

        PushAlertCategory.DEPLOYMENT -> PushChannel.DEPLOYMENTS

        PushAlertCategory.DEPLOYMENT_APPROVAL -> PushChannel.DEPLOYMENT_APPROVAL

        PushAlertCategory.RELEASE, PushAlertCategory.SECURITY_ALERT -> PushChannel.RELEASES_SECURITY

        PushAlertCategory.STAR -> PushChannel.STARS

        PushAlertCategory.APP_VERSION_STATUS, PushAlertCategory.BUILD_PROCESSING -> PushChannel.APP_STATUS

        PushAlertCategory.TESTFLIGHT_REVIEW, PushAlertCategory.TESTFLIGHT_FEEDBACK -> PushChannel.TESTFLIGHT

        PushAlertCategory.REVENUE, PushAlertCategory.REVENUE_RENEWALS -> PushChannel.REVENUE

        PushAlertCategory.BACKGROUND_SYNC -> null
    }
