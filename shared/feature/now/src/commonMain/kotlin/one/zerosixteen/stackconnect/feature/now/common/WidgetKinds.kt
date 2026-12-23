package one.zerosixteen.stackconnect.feature.now.common

import androidx.compose.runtime.Composable
import one.zerosixteen.stackconnect.core.appstoreui.compact
import one.zerosixteen.stackconnect.core.appstoreui.withOneDecimal
import one.zerosixteen.stackconnect.core.catalog.title
import one.zerosixteen.stackconnect.core.designsystem.component.Kpi
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.model.CrashFreeLevel
import one.zerosixteen.stackconnect.core.model.NowWidgetKind
import one.zerosixteen.stackconnect.core.now.NowMetric
import one.zerosixteen.stackconnect.core.now.NowWidgetGroup
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_now_description_pull_requests
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.critical
import one.zerosixteen.stackconnect.core.resources.healthy
import one.zerosixteen.stackconnect.core.resources.needs_attention
import one.zerosixteen.stackconnect.core.resources.now_widget_empty_numbers
import one.zerosixteen.stackconnect.core.resources.now_widget_list_empty_attention
import one.zerosixteen.stackconnect.core.resources.now_widget_list_empty_beta_feedback
import one.zerosixteen.stackconnect.core.resources.now_widget_list_empty_expirations
import one.zerosixteen.stackconnect.core.resources.now_widget_list_empty_live
import one.zerosixteen.stackconnect.core.resources.now_widget_list_empty_pipelines_health
import one.zerosixteen.stackconnect.core.resources.now_widget_list_empty_project_spotlight
import one.zerosixteen.stackconnect.core.resources.now_widget_list_empty_pull_requests
import one.zerosixteen.stackconnect.core.resources.now_widget_list_empty_ratings
import one.zerosixteen.stackconnect.core.resources.now_widget_list_empty_realtime
import one.zerosixteen.stackconnect.core.resources.now_widget_list_empty_release_radar
import one.zerosixteen.stackconnect.core.resources.now_widget_list_empty_remote_config
import one.zerosixteen.stackconnect.core.resources.now_widget_list_empty_reviews
import one.zerosixteen.stackconnect.core.resources.now_widget_list_empty_stability
import one.zerosixteen.stackconnect.core.resources.now_widget_title_beta_feedback
import one.zerosixteen.stackconnect.core.resources.now_widget_title_expirations
import one.zerosixteen.stackconnect.core.resources.now_widget_title_pipelines_health
import one.zerosixteen.stackconnect.core.resources.now_widget_title_project_spotlight
import one.zerosixteen.stackconnect.core.resources.now_widget_title_pull_requests
import one.zerosixteen.stackconnect.core.resources.now_widget_title_ratings
import one.zerosixteen.stackconnect.core.resources.now_widget_title_realtime
import one.zerosixteen.stackconnect.core.resources.now_widget_title_release_radar
import one.zerosixteen.stackconnect.core.resources.now_widget_title_remote_config
import one.zerosixteen.stackconnect.core.resources.now_widget_title_stability
import one.zerosixteen.stackconnect.core.resources.now_widgets_connect_app_store_connect
import one.zerosixteen.stackconnect.core.resources.now_widgets_connect_code_host
import one.zerosixteen.stackconnect.core.resources.now_widgets_connect_firebase
import one.zerosixteen.stackconnect.core.resources.now_widgets_connect_store
import one.zerosixteen.stackconnect.core.resources.now_widgets_description_activity
import one.zerosixteen.stackconnect.core.resources.now_widgets_description_attention
import one.zerosixteen.stackconnect.core.resources.now_widgets_description_beta_feedback
import one.zerosixteen.stackconnect.core.resources.now_widgets_description_expirations
import one.zerosixteen.stackconnect.core.resources.now_widgets_description_live
import one.zerosixteen.stackconnect.core.resources.now_widgets_description_numbers
import one.zerosixteen.stackconnect.core.resources.now_widgets_description_pipelines_health
import one.zerosixteen.stackconnect.core.resources.now_widgets_description_project_spotlight
import one.zerosixteen.stackconnect.core.resources.now_widgets_description_ratings
import one.zerosixteen.stackconnect.core.resources.now_widgets_description_realtime
import one.zerosixteen.stackconnect.core.resources.now_widgets_description_release_radar
import one.zerosixteen.stackconnect.core.resources.now_widgets_description_remote_config
import one.zerosixteen.stackconnect.core.resources.now_widgets_description_reviews
import one.zerosixteen.stackconnect.core.resources.now_widgets_description_stability
import one.zerosixteen.stackconnect.core.resources.now_widgets_group_code
import one.zerosixteen.stackconnect.core.resources.now_widgets_group_essentials
import one.zerosixteen.stackconnect.core.resources.now_widgets_group_growth
import one.zerosixteen.stackconnect.core.resources.now_widgets_group_projects
import one.zerosixteen.stackconnect.core.resources.now_widgets_group_stores
import one.zerosixteen.stackconnect.core.resources.today_all_activity_empty
import one.zerosixteen.stackconnect.core.resources.today_metric_active_now
import one.zerosixteen.stackconnect.core.resources.today_metric_average_rating
import one.zerosixteen.stackconnect.core.resources.today_metric_awaiting_review
import one.zerosixteen.stackconnect.core.resources.today_metric_crash_free
import one.zerosixteen.stackconnect.core.resources.today_metric_downloads
import one.zerosixteen.stackconnect.core.resources.today_metric_open_pull_requests
import one.zerosixteen.stackconnect.core.resources.today_metric_pipeline_breakdown
import one.zerosixteen.stackconnect.core.resources.today_metric_pipelines
import one.zerosixteen.stackconnect.core.resources.today_metric_synced_reviews
import one.zerosixteen.stackconnect.core.resources.today_metric_users
import one.zerosixteen.stackconnect.core.resources.today_metric_watched_repositories
import one.zerosixteen.stackconnect.core.resources.today_period_24hours
import one.zerosixteen.stackconnect.core.resources.today_period_30days
import one.zerosixteen.stackconnect.core.resources.today_period_30minutes
import one.zerosixteen.stackconnect.core.resources.today_period_7days
import one.zerosixteen.stackconnect.core.resources.today_section_activity
import one.zerosixteen.stackconnect.core.resources.today_section_attention
import one.zerosixteen.stackconnect.core.resources.today_section_live
import one.zerosixteen.stackconnect.core.resources.today_section_numbers
import one.zerosixteen.stackconnect.core.resources.today_section_reviews
import one.zerosixteen.stackconnect.core.resources.unknown
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource

internal val NowWidgetKind.title: UiText
    get() = UiText.of(
        when (this) {
            NowWidgetKind.LIVE -> Res.string.today_section_live
            NowWidgetKind.ATTENTION -> Res.string.today_section_attention
            NowWidgetKind.NUMBERS -> Res.string.today_section_numbers
            NowWidgetKind.ACTIVITY -> Res.string.today_section_activity
            NowWidgetKind.REVIEWS -> Res.string.today_section_reviews
            NowWidgetKind.RELEASE_RADAR -> Res.string.now_widget_title_release_radar
            NowWidgetKind.RATINGS -> Res.string.now_widget_title_ratings
            NowWidgetKind.BETA_FEEDBACK -> Res.string.now_widget_title_beta_feedback
            NowWidgetKind.EXPIRATIONS -> Res.string.now_widget_title_expirations
            NowWidgetKind.PIPELINES_HEALTH -> Res.string.now_widget_title_pipelines_health
            NowWidgetKind.PULL_REQUESTS -> Res.string.now_widget_title_pull_requests
            NowWidgetKind.REALTIME -> Res.string.now_widget_title_realtime
            NowWidgetKind.STABILITY -> Res.string.now_widget_title_stability
            NowWidgetKind.REMOTE_CONFIG -> Res.string.now_widget_title_remote_config
            NowWidgetKind.PROJECT_SPOTLIGHT -> Res.string.now_widget_title_project_spotlight
            NowWidgetKind.UNKNOWN -> Res.string.unknown
        },
    )

internal val NowWidgetKind.icon: DrawableResource
    get() = when (this) {
        NowWidgetKind.LIVE -> StackIcons.Sensors
        NowWidgetKind.ATTENTION -> StackIcons.Warning
        NowWidgetKind.NUMBERS -> StackIcons.BarChartFilled
        NowWidgetKind.ACTIVITY -> StackIcons.History
        NowWidgetKind.REVIEWS -> StackIcons.Reviews
        NowWidgetKind.RELEASE_RADAR -> StackIcons.Flight
        NowWidgetKind.RATINGS -> StackIcons.Star
        NowWidgetKind.BETA_FEEDBACK -> StackIcons.ForumFilled
        NowWidgetKind.EXPIRATIONS -> StackIcons.Key
        NowWidgetKind.PIPELINES_HEALTH -> StackIcons.Sync
        NowWidgetKind.PULL_REQUESTS -> StackIcons.GitPullRequest
        NowWidgetKind.REALTIME -> StackIcons.Group
        NowWidgetKind.STABILITY -> StackIcons.VerifiedUser
        NowWidgetKind.REMOTE_CONFIG -> StackIcons.Tune
        NowWidgetKind.PROJECT_SPOTLIGHT, NowWidgetKind.UNKNOWN -> StackIcons.Folder
    }

/** What the gallery says about it. */
internal val NowWidgetKind.description: UiText
    get() = UiText.of(
        when (this) {
            NowWidgetKind.LIVE -> Res.string.now_widgets_description_live
            NowWidgetKind.ATTENTION -> Res.string.now_widgets_description_attention
            NowWidgetKind.NUMBERS -> Res.string.now_widgets_description_numbers
            NowWidgetKind.ACTIVITY -> Res.string.now_widgets_description_activity
            NowWidgetKind.REVIEWS -> Res.string.now_widgets_description_reviews
            NowWidgetKind.RELEASE_RADAR -> Res.string.now_widgets_description_release_radar
            NowWidgetKind.RATINGS -> Res.string.now_widgets_description_ratings
            NowWidgetKind.BETA_FEEDBACK -> Res.string.now_widgets_description_beta_feedback
            NowWidgetKind.EXPIRATIONS -> Res.string.now_widgets_description_expirations
            NowWidgetKind.PIPELINES_HEALTH -> Res.string.now_widgets_description_pipelines_health
            NowWidgetKind.PULL_REQUESTS -> Res.string.android_now_description_pull_requests
            NowWidgetKind.REALTIME -> Res.string.now_widgets_description_realtime
            NowWidgetKind.STABILITY -> Res.string.now_widgets_description_stability
            NowWidgetKind.REMOTE_CONFIG -> Res.string.now_widgets_description_remote_config
            NowWidgetKind.PROJECT_SPOTLIGHT, NowWidgetKind.UNKNOWN -> Res.string.now_widgets_description_project_spotlight
        },
    )

/** Of a widget and of its list, while they have nothing. */
internal val NowWidgetKind.emptyText: UiText
    get() = UiText.of(
        when (this) {
            NowWidgetKind.LIVE -> Res.string.now_widget_list_empty_live
            NowWidgetKind.ATTENTION -> Res.string.now_widget_list_empty_attention
            NowWidgetKind.NUMBERS -> Res.string.now_widget_empty_numbers
            NowWidgetKind.ACTIVITY -> Res.string.today_all_activity_empty
            NowWidgetKind.REVIEWS -> Res.string.now_widget_list_empty_reviews
            NowWidgetKind.RELEASE_RADAR -> Res.string.now_widget_list_empty_release_radar
            NowWidgetKind.RATINGS -> Res.string.now_widget_list_empty_ratings
            NowWidgetKind.BETA_FEEDBACK -> Res.string.now_widget_list_empty_beta_feedback
            NowWidgetKind.EXPIRATIONS -> Res.string.now_widget_list_empty_expirations
            NowWidgetKind.PIPELINES_HEALTH -> Res.string.now_widget_list_empty_pipelines_health
            NowWidgetKind.PULL_REQUESTS -> Res.string.now_widget_list_empty_pull_requests
            NowWidgetKind.REALTIME -> Res.string.now_widget_list_empty_realtime
            NowWidgetKind.STABILITY -> Res.string.now_widget_list_empty_stability
            NowWidgetKind.REMOTE_CONFIG -> Res.string.now_widget_list_empty_remote_config
            NowWidgetKind.PROJECT_SPOTLIGHT, NowWidgetKind.UNKNOWN -> Res.string.now_widget_list_empty_project_spotlight
        },
    )

/** What to connect before it can show something. */
internal val NowWidgetKind.connectText: UiText
    get() = UiText.of(
        when (this) {
            NowWidgetKind.BETA_FEEDBACK, NowWidgetKind.EXPIRATIONS -> Res.string.now_widgets_connect_app_store_connect
            NowWidgetKind.PIPELINES_HEALTH, NowWidgetKind.PULL_REQUESTS -> Res.string.now_widgets_connect_code_host
            NowWidgetKind.REALTIME, NowWidgetKind.STABILITY, NowWidgetKind.REMOTE_CONFIG -> Res.string.now_widgets_connect_firebase
            else -> Res.string.now_widgets_connect_store
        },
    )

internal val NowWidgetGroup.title: UiText
    get() = UiText.of(
        when (this) {
            NowWidgetGroup.ESSENTIALS -> Res.string.now_widgets_group_essentials
            NowWidgetGroup.STORES -> Res.string.now_widgets_group_stores
            NowWidgetGroup.CODE -> Res.string.now_widgets_group_code
            NowWidgetGroup.GROWTH -> Res.string.now_widgets_group_growth
            NowWidgetGroup.PROJECTS -> Res.string.now_widgets_group_projects
        },
    )

/** The kind with the project it follows. */
@Composable
internal fun widgetTitle(kind: NowWidgetKind, targetName: String?): String =
    listOfNotNull(kind.title.asString(), targetName).joinToString(" · ")

@Composable
internal fun NowMetric.toKpi(onClick: (() -> Unit)?): Kpi = Kpi(
    title = title.asString(),
    value = when (kind) {
        NowMetric.Kind.AVERAGE_RATING -> value.withOneDecimal()
        NowMetric.Kind.CRASH_FREE_USERS -> percent(value)
        else -> value.toLong().compact()
    },
    footnote = footnote,
    tone = tone,
    onClick = onClick,
)

private val NowMetric.title: UiText
    get() = UiText.of(
        when (kind) {
            NowMetric.Kind.DOWNLOADS -> Res.string.today_metric_downloads
            NowMetric.Kind.AVERAGE_RATING -> Res.string.today_metric_average_rating
            NowMetric.Kind.ACTIVE_NOW -> Res.string.today_metric_active_now
            NowMetric.Kind.USERS -> Res.string.today_metric_users
            NowMetric.Kind.CRASH_FREE_USERS -> Res.string.today_metric_crash_free
            NowMetric.Kind.OPEN_PULL_REQUESTS -> Res.string.today_metric_open_pull_requests
            NowMetric.Kind.PIPELINES -> Res.string.today_metric_pipelines
        },
    )

private val NowMetric.footnote: String
    @Composable get() {
        val period = when (kind) {
            NowMetric.Kind.DOWNLOADS, NowMetric.Kind.USERS -> stringResource(Res.string.today_period_7days)

            NowMetric.Kind.AVERAGE_RATING -> stringResource(Res.string.today_metric_synced_reviews)

            NowMetric.Kind.ACTIVE_NOW -> stringResource(Res.string.today_period_30minutes)

            NowMetric.Kind.CRASH_FREE_USERS -> stringResource(Res.string.today_period_30days)

            NowMetric.Kind.OPEN_PULL_REQUESTS -> if (awaitingReview > 0) {
                stringResource(Res.string.today_metric_awaiting_review, awaitingReview)
            } else {
                stringResource(Res.string.today_metric_watched_repositories)
            }

            NowMetric.Kind.PIPELINES -> runs?.let {
                stringResource(Res.string.today_metric_pipeline_breakdown, it.passed, it.failed, it.running)
            } ?: stringResource(Res.string.today_period_24hours)
        }
        return listOfNotNull(scope, period).joinToString(" · ")
    }

private val NowMetric.tone: StatusTone?
    get() = when (kind) {
        NowMetric.Kind.CRASH_FREE_USERS -> CrashFreeLevel.of(value).tone
        NowMetric.Kind.PIPELINES -> if ((runs?.failed ?: 0) > 0) StatusTone.ERROR else null
        else -> null
    }

internal val CrashFreeLevel.tone: StatusTone
    get() = when (this) {
        CrashFreeLevel.GOOD -> StatusTone.SUCCESS
        CrashFreeLevel.WARNING -> StatusTone.WARNING
        CrashFreeLevel.CRITICAL -> StatusTone.ERROR
    }

internal val CrashFreeLevel.text: UiText
    get() = UiText.of(
        when (this) {
            CrashFreeLevel.GOOD -> Res.string.healthy
            CrashFreeLevel.WARNING -> Res.string.needs_attention
            CrashFreeLevel.CRITICAL -> Res.string.critical
        },
    )
