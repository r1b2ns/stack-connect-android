package one.zerosixteen.stackconnect.feature.appstoreteam.reports

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.key
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.active_subscriptions_by_state_including
import one.zerosixteen.stackconnect.core.resources.additions_and_removals_of_your_home
import one.zerosixteen.stackconnect.core.resources.android_live_activities
import one.zerosixteen.stackconnect.core.resources.app_crashes
import one.zerosixteen.stackconnect.core.resources.app_opt_in
import one.zerosixteen.stackconnect.core.resources.app_store_commerce
import one.zerosixteen.stackconnect.core.resources.app_store_engagement
import one.zerosixteen.stackconnect.core.resources.app_usage
import one.zerosixteen.stackconnect.core.resources.arkit_world_tracking
import one.zerosixteen.stackconnect.core.resources.carplay_app_usage
import one.zerosixteen.stackconnect.core.resources.carplay_navigation
import one.zerosixteen.stackconnect.core.resources.clip_usage
import one.zerosixteen.stackconnect.core.resources.core_location_authorization
import one.zerosixteen.stackconnect.core.resources.crash_counts_across_devices_and_app
import one.zerosixteen.stackconnect.core.resources.discovery_and_engagement
import one.zerosixteen.stackconnect.core.resources.downloads
import one.zerosixteen.stackconnect.core.resources.engagement_with_your_notifications
import one.zerosixteen.stackconnect.core.resources.first_time_downloads_redownloads_and
import one.zerosixteen.stackconnect.core.resources.flashlight_usage
import one.zerosixteen.stackconnect.core.resources.frameworks
import one.zerosixteen.stackconnect.core.resources.home_screen_widget_usage
import one.zerosixteen.stackconnect.core.resources.home_screen_widgets
import one.zerosixteen.stackconnect.core.resources.how_often_live_activities_from_your_app
import one.zerosixteen.stackconnect.core.resources.how_often_users_select_media_through_the
import one.zerosixteen.stackconnect.core.resources.how_often_your_app_matches_audio_using
import one.zerosixteen.stackconnect.core.resources.how_often_your_app_turns_on_the_device
import one.zerosixteen.stackconnect.core.resources.how_often_your_apps_shortcuts_are_run
import one.zerosixteen.stackconnect.core.resources.impressions_product_page_views_and_how
import one.zerosixteen.stackconnect.core.resources.installation_and_deletion
import one.zerosixteen.stackconnect.core.resources.installations_and_deletions_of_your_app
import one.zerosixteen.stackconnect.core.resources.installs_broken_down_by_platform_and
import one.zerosixteen.stackconnect.core.resources.interactions_and_views_of_your_home
import one.zerosixteen.stackconnect.core.resources.navigation_sessions_and_usage_of_your
import one.zerosixteen.stackconnect.core.resources.notification_summary_engagement
import one.zerosixteen.stackconnect.core.resources.number_and_duration_of_active_sessions
import one.zerosixteen.stackconnect.core.resources.outcomes_of_location_permission_prompts
import one.zerosixteen.stackconnect.core.resources.performance_of_re_engagement_and
import one.zerosixteen.stackconnect.core.resources.photos_library_access
import one.zerosixteen.stackconnect.core.resources.photos_picker
import one.zerosixteen.stackconnect.core.resources.platform_app_installs
import one.zerosixteen.stackconnect.core.resources.pre_orders
import one.zerosixteen.stackconnect.core.resources.pre_orders_started_and_canceled_before
import one.zerosixteen.stackconnect.core.resources.proceeds_sales_and_paying_users_from
import one.zerosixteen.stackconnect.core.resources.purchases
import one.zerosixteen.stackconnect.core.resources.rate_at_which_users_opt_in_to_share
import one.zerosixteen.stackconnect.core.resources.requests_and_grants_for_access_to_the
import one.zerosixteen.stackconnect.core.resources.retention_messaging
import one.zerosixteen.stackconnect.core.resources.sessions
import one.zerosixteen.stackconnect.core.resources.sessions_and_engagement_while_your_app
import one.zerosixteen.stackconnect.core.resources.sessions_and_installs_generated_by_your
import one.zerosixteen.stackconnect.core.resources.shareplay_sessions_grouped_by_the
import one.zerosixteen.stackconnect.core.resources.shareplay_usage
import one.zerosixteen.stackconnect.core.resources.shazamkit_usage
import one.zerosixteen.stackconnect.core.resources.shortcut_app_usage
import one.zerosixteen.stackconnect.core.resources.shortcuts_actions_usage
import one.zerosixteen.stackconnect.core.resources.subscription_events
import one.zerosixteen.stackconnect.core.resources.subscription_lifecycle_events_sign_ups
import one.zerosixteen.stackconnect.core.resources.subscription_state
import one.zerosixteen.stackconnect.core.resources.usage_of_arkit_world_tracking_sessions
import one.zerosixteen.stackconnect.core.resources.usage_of_the_app_actions_your_app
import one.zerosixteen.stackconnect.core.resources.views_and_engagement_from_your_apps
import one.zerosixteen.stackconnect.core.resources.web_preview
import one.zerosixteen.stackconnect.core.sync.data.AnalyticsReportKey
import org.jetbrains.compose.resources.StringResource

/** @param raw how Apple's API calls it */
enum class ReportCategory(val raw: String, val title: StringResource) {
    ENGAGEMENT("APP_STORE_ENGAGEMENT", Res.string.app_store_engagement),
    COMMERCE("COMMERCE", Res.string.app_store_commerce),
    USAGE("APP_USAGE", Res.string.app_usage),
    FRAMEWORKS("FRAMEWORK_USAGE", Res.string.frameworks),
}

/** @param name as Apple writes it: it finds the report, and it is what pins and hides it. Never translated. */
@Immutable
data class CatalogReport(val name: String, val category: ReportCategory, val title: StringResource, val subtitle: StringResource) {
    fun key(appId: String) = AnalyticsReportKey(appId, category.raw, name)
}

/** The reports of Apple that say something about an app. */
object ReportCatalog {
    private val engagement = listOf(
        report(
            "App Store Discovery and Engagement",
            Res.string.discovery_and_engagement,
            Res.string.impressions_product_page_views_and_how,
        ),
        report("App Store Web Preview", Res.string.web_preview, Res.string.views_and_engagement_from_your_apps),
        report("App Store Retention Messaging", Res.string.retention_messaging, Res.string.performance_of_re_engagement_and),
    ).map { it(ReportCategory.ENGAGEMENT) }

    private val commerce = listOf(
        report("App Store Downloads", Res.string.downloads, Res.string.first_time_downloads_redownloads_and),
        report("App Store Pre-orders", Res.string.pre_orders, Res.string.pre_orders_started_and_canceled_before),
        report("App Store Purchases", Res.string.purchases, Res.string.proceeds_sales_and_paying_users_from),
        report("App Store Subscription State", Res.string.subscription_state, Res.string.active_subscriptions_by_state_including),
        report("App Store Subscription Event", Res.string.subscription_events, Res.string.subscription_lifecycle_events_sign_ups),
    ).map { it(ReportCategory.COMMERCE) }

    private val usage = listOf(
        report("Shortcut App Usage", Res.string.shortcut_app_usage, Res.string.how_often_your_apps_shortcuts_are_run),
        report(
            "App Store Installations and Deletions",
            Res.string.installation_and_deletion,
            Res.string.installations_and_deletions_of_your_app,
        ),
        report("App Sessions", Res.string.sessions, Res.string.number_and_duration_of_active_sessions),
        report("App Clip Usage", Res.string.clip_usage, Res.string.sessions_and_installs_generated_by_your),
        report("App Crashes", Res.string.app_crashes, Res.string.crash_counts_across_devices_and_app),
        report("Platform App Installs", Res.string.platform_app_installs, Res.string.installs_broken_down_by_platform_and),
        report("Shortcuts Actions Usage", Res.string.shortcuts_actions_usage, Res.string.usage_of_the_app_actions_your_app),
        report("App Store Opt-in", Res.string.app_opt_in, Res.string.rate_at_which_users_opt_in_to_share),
        report("CarPlay App Usage", Res.string.carplay_app_usage, Res.string.sessions_and_engagement_while_your_app),
    ).map { it(ReportCategory.USAGE) }

    private val frameworks = listOf(
        report("Photos Picker", Res.string.photos_picker, Res.string.how_often_users_select_media_through_the),
        report("Photos Library Access", Res.string.photos_library_access, Res.string.requests_and_grants_for_access_to_the),
        report("Home Screen Widgets", Res.string.home_screen_widgets, Res.string.additions_and_removals_of_your_home),
        report("Home Screen Widget Usage", Res.string.home_screen_widget_usage, Res.string.interactions_and_views_of_your_home),
        report("Live Activity Use", Res.string.android_live_activities, Res.string.how_often_live_activities_from_your_app),
        report(
            "Notification Summary Engagement",
            Res.string.notification_summary_engagement,
            Res.string.engagement_with_your_notifications,
        ),
        report("CarPlay Navigation", Res.string.carplay_navigation, Res.string.navigation_sessions_and_usage_of_your),
        report(
            "Core Location Authorization Results",
            Res.string.core_location_authorization,
            Res.string.outcomes_of_location_permission_prompts,
        ),
        report("ARKit World Tracking", Res.string.arkit_world_tracking, Res.string.usage_of_arkit_world_tracking_sessions),
        report("ShazamKit Usage", Res.string.shazamkit_usage, Res.string.how_often_your_app_matches_audio_using),
        report("SharePlay Usage by Activity Type", Res.string.shareplay_usage, Res.string.shareplay_sessions_grouped_by_the),
        report("Flashlight Usage", Res.string.flashlight_usage, Res.string.how_often_your_app_turns_on_the_device),
    ).map { it(ReportCategory.FRAMEWORKS) }

    val all: List<CatalogReport> = engagement + commerce + usage + frameworks

    fun find(name: String): CatalogReport? = all.firstOrNull { it.name == name }

    private fun report(name: String, title: StringResource, subtitle: StringResource): (ReportCategory) -> CatalogReport =
        { CatalogReport(name, it, title, subtitle) }
}
