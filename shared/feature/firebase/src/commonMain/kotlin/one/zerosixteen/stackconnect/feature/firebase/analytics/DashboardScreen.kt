package one.zerosixteen.stackconnect.feature.firebase.analytics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridScope
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.r1b2ns.stackcore.AnalyticsActiveUsersDay
import io.github.r1b2ns.stackcore.AnalyticsActiveUsersInfo
import io.github.r1b2ns.stackcore.AnalyticsCohortInfo
import io.github.r1b2ns.stackcore.AnalyticsDashboardInfo
import io.github.r1b2ns.stackcore.AnalyticsKeyMetricsInfo
import io.github.r1b2ns.stackcore.AnalyticsPropertyInfo
import io.github.r1b2ns.stackcore.AnalyticsRankedInfo
import io.github.r1b2ns.stackcore.AnalyticsRealtimeInfo
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.MISSING
import one.zerosixteen.stackconnect.core.designsystem.chart.ChartColors
import one.zerosixteen.stackconnect.core.designsystem.chart.ChartSeries
import one.zerosixteen.stackconnect.core.designsystem.chart.Cohort
import one.zerosixteen.stackconnect.core.designsystem.chart.RankedItem
import one.zerosixteen.stackconnect.core.designsystem.chart.StackBarChart
import one.zerosixteen.stackconnect.core.designsystem.chart.StackCohortGrid
import one.zerosixteen.stackconnect.core.designsystem.chart.StackLineChart
import one.zerosixteen.stackconnect.core.designsystem.chart.StackRankedBars
import one.zerosixteen.stackconnect.core.designsystem.component.Kpi
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoData
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.active_users
import one.zerosixteen.stackconnect.core.resources.active_users_in_the_past_30_days
import one.zerosixteen.stackconnect.core.resources.analytics_dashboard
import one.zerosixteen.stackconnect.core.resources.android_ga_chart
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.avg_engagement_time
import one.zerosixteen.stackconnect.core.resources.crash_free_users
import one.zerosixteen.stackconnect.core.resources.dau
import one.zerosixteen.stackconnect.core.resources.events_by_count
import one.zerosixteen.stackconnect.core.resources.key_events
import one.zerosixteen.stackconnect.core.resources.last_30_days
import one.zerosixteen.stackconnect.core.resources.mau
import one.zerosixteen.stackconnect.core.resources.min_ago
import one.zerosixteen.stackconnect.core.resources.new_users
import one.zerosixteen.stackconnect.core.resources.new_users_by_source_medium
import one.zerosixteen.stackconnect.core.resources.no_data_available
import one.zerosixteen.stackconnect.core.resources.now
import one.zerosixteen.stackconnect.core.resources.overview
import one.zerosixteen.stackconnect.core.resources.per_active_user
import one.zerosixteen.stackconnect.core.resources.refresh
import one.zerosixteen.stackconnect.core.resources.share_of_each_weeks_new_users_who_came
import one.zerosixteen.stackconnect.core.resources.text_28_days
import one.zerosixteen.stackconnect.core.resources.text_7_days
import one.zerosixteen.stackconnect.core.resources.today
import one.zerosixteen.stackconnect.core.resources.total_revenue
import one.zerosixteen.stackconnect.core.resources.user_activity_over_time
import one.zerosixteen.stackconnect.core.resources.user_retention
import one.zerosixteen.stackconnect.core.resources.users_by_app_version
import one.zerosixteen.stackconnect.core.resources.users_by_country
import one.zerosixteen.stackconnect.core.resources.users_by_platform
import one.zerosixteen.stackconnect.core.resources.users_in_last_30_minutes
import one.zerosixteen.stackconnect.core.resources.users_per_minute
import one.zerosixteen.stackconnect.core.resources.wau
import one.zerosixteen.stackconnect.core.resources.week
import one.zerosixteen.stackconnect.feature.firebase.common.FailureActions
import one.zerosixteen.stackconnect.feature.firebase.common.FailureView
import one.zerosixteen.stackconnect.feature.firebase.common.LoadState
import one.zerosixteen.stackconnect.feature.firebase.common.failureActions
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.time.Duration.Companion.days

@Composable
internal fun Dashboard(accountId: String, projectId: String, navigator: Navigator) {
    val viewModel = koinViewModel<DashboardViewModel> { parametersOf(accountId, projectId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    FeatureScreen(viewModel, snackbar) {
        DashboardScreen(
            state,
            viewModel::refresh,
            failureActions(viewModel, accountId, navigator, onRetry = viewModel::refresh),
            snackbar,
        )
    }
}

@Composable
internal fun DashboardScreen(
    state: DashboardState,
    onRefresh: () -> Unit,
    failureActions: FailureActions,
    snackbar: StackSnackbarState,
    modifier: Modifier = Modifier,
) {
    val failure = state.load.blocking(hasContent = state.dashboard != null)
    StackScaffold(
        topBar = {
            StackTopAppBar(
                stringResource(Res.string.analytics_dashboard),
                onBack = failureActions.onBack,
                menu = listOf(listOf(StackAction(stringResource(Res.string.refresh), StackIcons.Refresh, onClick = onRefresh))),
                scrollBehavior = it,
            )
        },
        modifier = modifier,
        snackbar = snackbar,
        fillsWidth = true,
    ) { padding ->
        StackPullToRefresh(state.load.isSyncing && state.dashboard != null, onRefresh) {
            when {
                failure != null -> FailureView(failure, failureActions, Modifier.padding(padding))
                state.dashboard == null -> StackLoading(Modifier.padding(padding))
                else -> Cards(state.dashboard, padding)
            }
        }
    }
}

private class RankedCard(
    val title: StringResource,
    val icon: DrawableResource,
    val items: List<AnalyticsRankedInfo>,
    val color: @Composable () -> Color,
)

@Composable
private fun Cards(dashboard: AnalyticsDashboardInfo, padding: PaddingValues) {
    val events = listOf(
        RankedCard(Res.string.events_by_count, StackIcons.ListAlt, dashboard.topEvents) { ChartColors.current[0] },
        RankedCard(Res.string.key_events, StackIcons.Star, dashboard.keyEvents) { ChartColors.current[1] },
    )
    val audience = listOf(
        RankedCard(Res.string.users_by_country, StackIcons.Language, dashboard.countries) { ChartColors.current[2] },
        RankedCard(Res.string.users_by_platform, StackIcons.Smartphone, dashboard.platforms) { ChartColors.current[3] },
        RankedCard(Res.string.users_by_app_version, StackIcons.Tag, dashboard.appVersions) { ChartColors.current[4] },
        RankedCard(Res.string.new_users_by_source_medium, StackIcons.Download, dashboard.acquisition) { ChartColors.current[5] },
    )
    LazyVerticalStaggeredGrid(
        StaggeredGridCells.Adaptive(CARD_WIDTH),
        Modifier.fillMaxSize().padding(horizontal = screenMargin()),
        contentPadding = padding.withExtra(top = Spacing.s, bottom = Spacing.xl),
        verticalItemSpacing = Spacing.m,
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        wide("realtime") { Realtime(dashboard.realtime) }
        wide("overview") { Overview(dashboard.keyMetrics, dashboard.crashFreeUsersRate) }
        wide("active") { ActiveUsers(dashboard.activeUsers.latest) }
        wide("activity") { Activity(dashboard.activeUsers.days) }
        ranked(events)
        wide("retention") { Retention(dashboard.retention) }
        ranked(audience)
    }
}

private fun LazyStaggeredGridScope.wide(key: String, content: @Composable () -> Unit) =
    item(key = key, contentType = key, span = StaggeredGridItemSpan.FullLine) { content() }

private fun LazyStaggeredGridScope.ranked(cards: List<RankedCard>) = cards.forEach { card ->
    item(key = card.title.key, contentType = "ranked") {
        StackCard(title = stringResource(card.title), subtitle = stringResource(Res.string.last_30_days), icon = card.icon) {
            val largest = card.items.maxOfOrNull { it.value }?.coerceAtLeast(1) ?: 1
            if (card.items.isEmpty()) {
                StackNoData()
            } else {
                StackRankedBars(
                    card.items.map { RankedItem(it.name, it.value.formatted(), it.value.toFloat() / largest) },
                    color = card.color(),
                )
            }
        }
    }
}

@Composable
private fun Realtime(realtime: AnalyticsRealtimeInfo?) =
    StackCard(title = stringResource(Res.string.users_in_last_30_minutes), icon = StackIcons.Sensors) {
        if (realtime == null) {
            StackNoData()
            return@StackCard
        }
        val title = stringResource(Res.string.users_per_minute)
        Text(realtime.totalUsers.formatted(), style = MaterialTheme.typography.displaySmall)
        Text(title, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
        // Google counts back from the current minute.
        val minutes = realtime.usersPerMinute.indices.reversed()
        val now = stringResource(Res.string.now)
        val labels = minutes.map { if (it == 0) now else stringResource(Res.string.min_ago, it) }
        StackBarChart(
            listOf(ChartSeries(title, minutes.map { realtime.usersPerMinute[it].toDouble() })),
            labels,
            { it.toLong().formatted() },
            chartSummary(title, labels),
            height = REALTIME_HEIGHT,
        )
    }

@Composable
private fun chartSummary(title: String, labels: List<String>) =
    if (labels.isEmpty()) title else stringResource(Res.string.android_ga_chart, title, labels.first(), labels.last())

@Composable
private fun Overview(metrics: AnalyticsKeyMetricsInfo?, crashFree: Double?) = StackCard(
    title = stringResource(Res.string.overview),
    subtitle = stringResource(Res.string.last_30_days),
) {
    val none = stringResource(Res.string.no_data_available)

    fun kpi(title: String, value: String?, footnote: String? = null) = Kpi(title, value ?: MISSING, if (value == null) none else footnote)
    KpiGrid(
        listOf(
            kpi(stringResource(Res.string.new_users), metrics?.newUsers?.formatted()),
            kpi(
                stringResource(Res.string.avg_engagement_time),
                metrics?.averageEngagementSeconds?.let(::duration)?.asString(),
                stringResource(Res.string.per_active_user),
            ),
            kpi(stringResource(Res.string.total_revenue), metrics?.let { money(it.totalRevenue, it.currencyCode) }),
            kpi(stringResource(Res.string.crash_free_users), crashFree?.asPercent(decimals = 2)),
        ),
        MONEY_TILE,
    )
}

@Composable
private fun ActiveUsers(latest: AnalyticsActiveUsersDay?) = StackCard(title = stringResource(Res.string.active_users)) {
    KpiGrid(
        listOf(
            Kpi(stringResource(Res.string.today), latest?.daily?.formatted() ?: MISSING, stringResource(Res.string.dau)),
            Kpi(stringResource(Res.string.text_7_days), latest?.weekly?.formatted() ?: MISSING, stringResource(Res.string.wau)),
            Kpi(stringResource(Res.string.text_28_days), latest?.monthly?.formatted() ?: MISSING, stringResource(Res.string.mau)),
        ),
        COUNT_TILE,
    )
}

@Composable
private fun Activity(days: List<AnalyticsActiveUsersDay>) {
    val title = stringResource(Res.string.active_users_in_the_past_30_days)
    StackCard(title = stringResource(Res.string.user_activity_over_time), subtitle = title) {
        if (days.isEmpty()) {
            StackNoData()
            return@StackCard
        }
        val labels = days.map { shortDay(it.date) }
        StackLineChart(
            listOf(
                ChartSeries(stringResource(Res.string.dau), days.map { it.daily.toDouble() }),
                ChartSeries(stringResource(Res.string.wau), days.map { it.weekly.toDouble() }),
                ChartSeries(stringResource(Res.string.mau), days.map { it.monthly.toDouble() }),
            ),
            labels,
            { it.toLong().formatted() },
            chartSummary(title, labels),
            height = ACTIVITY_HEIGHT,
        )
    }
}

@Composable
private fun Retention(cohorts: List<AnalyticsCohortInfo>) = StackCard(
    title = stringResource(Res.string.user_retention),
    subtitle = stringResource(Res.string.share_of_each_weeks_new_users_who_came),
    icon = StackIcons.History,
) {
    if (cohorts.isEmpty()) {
        StackNoData()
    } else {
        StackCohortGrid(
            List(cohorts.maxOf { it.retention.size }) { stringResource(Res.string.week, it) },
            cohorts.map { cohort -> Cohort(shortDay(cohort.weekStart), cohort.users.formatted(), cohort.retention.map { it?.toFloat() }) },
            { it.toDouble().asPercent(decimals = 1) },
        )
    }
}

private val CARD_WIDTH = 320.dp
private val MONEY_TILE = 144.dp
private val COUNT_TILE = 88.dp
private val REALTIME_HEIGHT = 120.dp
private val ACTIVITY_HEIGHT = 220.dp

private val previewDashboard = AnalyticsDashboardInfo(
    property = AnalyticsPropertyInfo("1", "Trailhead"),
    activeUsers = List(30) { AnalyticsActiveUsersDay("2026-11-%02d".format(it + 1), 900L + it * 10, 3_400L + it * 20, 9_000L + it * 40) }
        .let { AnalyticsActiveUsersInfo(it, it.last()) },
    keyMetrics = AnalyticsKeyMetricsInfo(4_210, 134.0, 1_829.4, "USD"),
    topEvents = listOf(AnalyticsRankedInfo("screen_view", 48_210), AnalyticsRankedInfo("select_content", 12_004)),
    keyEvents = emptyList(),
    countries = listOf(AnalyticsRankedInfo("Brazil", 2_140), AnalyticsRankedInfo("Portugal", 610)),
    platforms = listOf(AnalyticsRankedInfo("iOS", 2_900), AnalyticsRankedInfo("Android", 1_310)),
    appVersions = listOf(AnalyticsRankedInfo("4.3.0", 2_004)),
    acquisition = listOf(AnalyticsRankedInfo("(direct) / (none)", 1_900)),
    crashFreeUsersRate = 0.9987,
    retention = listOf(
        AnalyticsCohortInfo("2026-11-01", 1_204, listOf(1.0, 0.31, 0.22)),
        AnalyticsCohortInfo("2026-11-08", 1_310, listOf(1.0, 0.28, null)),
    ),
    realtime = AnalyticsRealtimeInfo(48, List(30) { (it * 7L) % 11 }),
)

@Composable
private fun PreviewDashboard(state: DashboardState) =
    PreviewTheme { DashboardScreen(state, {}, FailureActions(onBack = {}), rememberStackSnackbarState()) }

@StackScreenPreview
@Composable
private fun NumbersPreview() = PreviewDashboard(DashboardState(LoadState(isSyncing = false), previewDashboard))

@StackScreenPreview
@Composable
private fun EmptyCardsPreview() = PreviewDashboard(
    DashboardState(
        LoadState(isSyncing = false),
        previewDashboard.copy(
            keyMetrics = null,
            topEvents = emptyList(),
            retention = emptyList(),
            realtime = null,
            crashFreeUsersRate = null,
        ),
    ),
)

@StackScreenPreview
@Composable
private fun LoadingDashboardPreview() = PreviewDashboard(DashboardState())
