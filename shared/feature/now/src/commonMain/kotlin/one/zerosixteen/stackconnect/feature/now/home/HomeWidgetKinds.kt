package one.zerosixteen.stackconnect.feature.now.home

import one.zerosixteen.stackconnect.core.catalog.title
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.model.HomeWidgetKind
import one.zerosixteen.stackconnect.core.now.HomeWidgetGroup
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.active_users
import one.zerosixteen.stackconnect.core.resources.analytics
import one.zerosixteen.stackconnect.core.resources.approved_releases_and_staged_rollouts
import one.zerosixteen.stackconnect.core.resources.apps_waiting_on_review
import one.zerosixteen.stackconnect.core.resources.awaiting_release
import one.zerosixteen.stackconnect.core.resources.ci_runs_in_progress_or_queued_right_now
import one.zerosixteen.stackconnect.core.resources.code
import one.zerosixteen.stackconnect.core.resources.crash_free_users_of_a_firebase_project
import one.zerosixteen.stackconnect.core.resources.daily_weekly_and_monthly_active_users_of
import one.zerosixteen.stackconnect.core.resources.in_review_2677
import one.zerosixteen.stackconnect.core.resources.latest_customer_reviews_across_your_apps
import one.zerosixteen.stackconnect.core.resources.now_widget_title_stability
import one.zerosixteen.stackconnect.core.resources.now_widgets_group_stores
import one.zerosixteen.stackconnect.core.resources.realtime_users
import one.zerosixteen.stackconnect.core.resources.recent_reviews
import one.zerosixteen.stackconnect.core.resources.running_pipelines
import one.zerosixteen.stackconnect.core.resources.users_in_the_last_30_minutes_of_a
import org.jetbrains.compose.resources.DrawableResource

internal val HomeWidgetKind.title: UiText
    get() = UiText.of(
        when (this) {
            HomeWidgetKind.IN_REVIEW -> Res.string.in_review_2677
            HomeWidgetKind.AWAITING_RELEASE -> Res.string.awaiting_release
            HomeWidgetKind.RECENT_REVIEWS -> Res.string.recent_reviews
            HomeWidgetKind.FIREBASE_REALTIME -> Res.string.realtime_users
            HomeWidgetKind.FIREBASE_ACTIVE_USERS -> Res.string.active_users
            HomeWidgetKind.FIREBASE_STABILITY -> Res.string.now_widget_title_stability
            HomeWidgetKind.RUNNING_PIPELINES, HomeWidgetKind.UNKNOWN -> Res.string.running_pipelines
        },
    )

internal val HomeWidgetKind.summary: UiText
    get() = UiText.of(
        when (this) {
            HomeWidgetKind.IN_REVIEW -> Res.string.apps_waiting_on_review
            HomeWidgetKind.AWAITING_RELEASE -> Res.string.approved_releases_and_staged_rollouts
            HomeWidgetKind.RECENT_REVIEWS -> Res.string.latest_customer_reviews_across_your_apps
            HomeWidgetKind.FIREBASE_REALTIME -> Res.string.users_in_the_last_30_minutes_of_a
            HomeWidgetKind.FIREBASE_ACTIVE_USERS -> Res.string.daily_weekly_and_monthly_active_users_of
            HomeWidgetKind.FIREBASE_STABILITY -> Res.string.crash_free_users_of_a_firebase_project
            HomeWidgetKind.RUNNING_PIPELINES, HomeWidgetKind.UNKNOWN -> Res.string.ci_runs_in_progress_or_queued_right_now
        },
    )

internal val HomeWidgetKind.icon: DrawableResource
    get() = when (this) {
        HomeWidgetKind.IN_REVIEW -> StackIcons.Search
        HomeWidgetKind.AWAITING_RELEASE -> StackIcons.Send
        HomeWidgetKind.RECENT_REVIEWS -> StackIcons.Reviews
        HomeWidgetKind.FIREBASE_REALTIME -> StackIcons.Sensors
        HomeWidgetKind.FIREBASE_ACTIVE_USERS -> StackIcons.Group
        HomeWidgetKind.FIREBASE_STABILITY -> StackIcons.VerifiedUser
        HomeWidgetKind.RUNNING_PIPELINES, HomeWidgetKind.UNKNOWN -> StackIcons.Sync
    }

internal val HomeWidgetGroup.title: UiText
    get() = UiText.of(
        when (this) {
            HomeWidgetGroup.STORES -> Res.string.now_widgets_group_stores
            HomeWidgetGroup.ANALYTICS -> Res.string.analytics
            HomeWidgetGroup.CODE -> Res.string.code
        },
    )
