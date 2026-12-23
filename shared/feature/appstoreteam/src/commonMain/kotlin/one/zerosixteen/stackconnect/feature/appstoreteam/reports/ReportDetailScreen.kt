package one.zerosixteen.stackconnect.feature.appstoreteam.reports

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.MISSING
import one.zerosixteen.stackconnect.core.appstoreui.asDate
import one.zerosixteen.stackconnect.core.appstoreui.asDateTime
import one.zerosixteen.stackconnect.core.designsystem.chart.ChartSeries
import one.zerosixteen.stackconnect.core.designsystem.chart.StackBarChart
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorState
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSegmentedChoice
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.an_admin_must_enable_analytics_reports
import one.zerosixteen.stackconnect.core.resources.an_admin_must_reactivate_analytics
import one.zerosixteen.stackconnect.core.resources.analytics_reports_arent_enabled_for_this
import one.zerosixteen.stackconnect.core.resources.android_daily_data
import one.zerosixteen.stackconnect.core.resources.android_monthly_data
import one.zerosixteen.stackconnect.core.resources.android_report_chart_summary
import one.zerosixteen.stackconnect.core.resources.android_report_saved_copy
import one.zerosixteen.stackconnect.core.resources.android_weekly_data
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.check_again
import one.zerosixteen.stackconnect.core.resources.daily
import one.zerosixteen.stackconnect.core.resources.enable_analytics_reports
import one.zerosixteen.stackconnect.core.resources.expected_by
import one.zerosixteen.stackconnect.core.resources.files
import one.zerosixteen.stackconnect.core.resources.monthly
import one.zerosixteen.stackconnect.core.resources.other
import one.zerosixteen.stackconnect.core.resources.reactivate
import one.zerosixteen.stackconnect.core.resources.report_generation_was_paused_due_to
import one.zerosixteen.stackconnect.core.resources.requested_apple_usually_publishes
import one.zerosixteen.stackconnect.core.resources.requested_this_is_taking_longer_than_the
import one.zerosixteen.stackconnect.core.resources.this_report_has_been_requested_apple
import one.zerosixteen.stackconnect.core.resources.this_report_has_no_chartable_numeric
import one.zerosixteen.stackconnect.core.resources.waiting_for_apple
import one.zerosixteen.stackconnect.core.resources.weekly
import one.zerosixteen.stackconnect.core.sync.data.ReportAnswer
import one.zerosixteen.stackconnect.core.sync.data.ReportGranularity
import one.zerosixteen.stackconnect.core.sync.data.ReportPoint
import one.zerosixteen.stackconnect.core.sync.data.ReportSeries
import one.zerosixteen.stackconnect.feature.appstoreteam.ReportFilesRoute
import one.zerosixteen.stackconnect.feature.appstoreteam.common.refreshMenu
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.time.Instant

@Composable
internal fun ReportDetail(accountId: String, appId: String, name: String, navigator: Navigator, onBack: (() -> Unit)?) {
    val viewModel = koinViewModel<ReportDetailViewModel> { parametersOf(accountId, appId, name) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isWriting by viewModel.isWriting.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    FeatureScreen(viewModel, snackbar) {
        ReportDetailScreen(
            viewModel.report,
            state,
            isWriting,
            snackbar,
            ReportDetailActions(
                onBack = onBack,
                onRefresh = viewModel::refresh,
                onFiles = {
                    viewModel.tap(AnalyticsButton.FILES)
                    navigator.open(ReportFilesRoute(accountId, appId, name))
                },
                onPick = viewModel::pick,
                onTryAgain = viewModel::tryAgain,
                onEnable = viewModel::enable,
            ),
        )
    }
}

internal class ReportDetailActions(
    val onBack: (() -> Unit)? = {},
    val onRefresh: () -> Unit = {},
    val onFiles: () -> Unit = {},
    val onPick: (ReportGranularity) -> Unit = {},
    val onTryAgain: () -> Unit = {},
    val onEnable: (isAgain: Boolean) -> Unit = {},
)

@Composable
internal fun ReportDetailScreen(
    report: CatalogReport,
    state: ReportDetailState,
    isWriting: Boolean,
    snackbar: StackSnackbarState,
    actions: ReportDetailActions,
    modifier: Modifier = Modifier,
) = StackScaffold(
    topBar = {
        StackTopAppBar(
            stringResource(report.title),
            onBack = actions.onBack,
            actions = listOf(StackAction(stringResource(Res.string.files), StackIcons.Folder, onClick = actions.onFiles)),
            menu = refreshMenu(actions.onRefresh),
            scrollBehavior = it,
        )
    },
    modifier = modifier,
    snackbar = snackbar,
) { padding ->
    StackPullToRefresh(state.isLoading && state.answer != null, actions.onRefresh) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = Spacing.xl)) {
            item(key = "granularity") {
                val labels = ReportGranularity.entries.associateWith { stringResource(it.label) }
                StackSegmentedChoice(
                    ReportGranularity.entries,
                    state.granularity,
                    labels::getValue,
                    actions.onPick,
                    Modifier.fillMaxWidth().padding(horizontal = screenMargin(), vertical = Spacing.s),
                )
            }
            when (val answer = state.answer) {
                null -> item(key = "none") {
                    if (state.error != null) StackErrorState(state.error.asString(), onRetry = actions.onTryAgain) else StackLoading()
                }

                ReportAnswer.NotEnabled -> item(key = "none") { NotEnabled(state.canEnable, isWriting) { actions.onEnable(false) } }

                is ReportAnswer.Waiting -> item(key = "none") { Waiting(answer.requestedAt, state, actions.onTryAgain) }

                is ReportAnswer.Loaded -> loaded(report, answer, state, isWriting, actions)
            }
        }
    }
}

@Composable
private fun NotEnabled(canEnable: Boolean, isWriting: Boolean, onEnable: () -> Unit) = StackEmptyState(
    stringResource(Res.string.analytics_reports_arent_enabled_for_this),
    message = if (canEnable) null else stringResource(Res.string.an_admin_must_enable_analytics_reports),
    icon = StackIcons.BarChartFilled,
    extra = {
        if (canEnable) StackButton(stringResource(Res.string.enable_analytics_reports), onEnable, isBusy = isWriting)
    },
)

@Composable
private fun Waiting(requestedAt: Instant?, state: ReportDetailState, onCheck: () -> Unit) {
    val expected = requestedAt?.plus(usualWait)
    val message = when {
        expected == null -> stringResource(Res.string.this_report_has_been_requested_apple)

        expected < state.now -> stringResource(Res.string.requested_this_is_taking_longer_than_the, requestedAt.asDateTime())

        else -> stringResource(Res.string.requested_apple_usually_publishes, requestedAt.asDateTime()) + "\n" +
            stringResource(Res.string.expected_by, expected.asDate())
    }
    StackEmptyState(
        stringResource(Res.string.waiting_for_apple),
        message = message,
        icon = StackIcons.Schedule,
        extra = {
            state.error?.let { StackInlineError(it.asString()) }
            StackButton(stringResource(Res.string.check_again), onCheck, isBusy = state.isLoading, emphasis = ButtonEmphasis.TONAL)
        },
    )
}

private fun LazyListScope.loaded(
    report: CatalogReport,
    answer: ReportAnswer.Loaded,
    state: ReportDetailState,
    isWriting: Boolean,
    actions: ReportDetailActions,
) {
    item(key = "notices") { Notices(answer, state, isWriting, actions) }
    val series = answer.series
    if (series == null || series.points.isEmpty()) {
        item(key = "none") {
            StackEmptyState(stringResource(Res.string.this_report_has_no_chartable_numeric), icon = StackIcons.Inbox)
        }
        return
    }
    item(key = "chart") { ReportChart(stringResource(report.title), series, state.granularity) }
    item(key = "table") { StackSectionHeader(stringResource(state.granularity.dataTitle)) }
    stackGroup(series.points.asReversed(), key = { "point-${it.label}" }) { point, position ->
        val other = stringResource(Res.string.other)
        StackListRow(
            point.date(state.granularity),
            subtitle = series.parts
                .mapIndexed { index, part -> "${part.ifEmpty { other }}: ${point.values[index].asNumber()}" }
                .joinToString("\n")
                .ifEmpty { null },
            value = point.total.asNumber(),
            position = position,
        )
    }
}

@Composable
private fun Notices(answer: ReportAnswer.Loaded, state: ReportDetailState, isWriting: Boolean, actions: ReportDetailActions) = Column(
    Modifier.padding(horizontal = screenMargin()),
    verticalArrangement = Arrangement.spacedBy(Spacing.s),
) {
    state.error?.let { StackInlineError(it.asString(), onRetry = actions.onTryAgain) }
    answer.savedAt?.let {
        StackMessageCard(stringResource(Res.string.android_report_saved_copy, it.asDateTime()), icon = StackIcons.WifiOff)
    }
    if (answer.isStopped) {
        StackMessageCard(
            stringResource(Res.string.report_generation_was_paused_due_to) +
                if (state.canEnable) "" else "\n" + stringResource(Res.string.an_admin_must_reactivate_analytics),
            tone = StatusTone.WARNING,
            actions = if (state.canEnable) {
                { StackButton(stringResource(Res.string.reactivate), { actions.onEnable(true) }, isBusy = isWriting) }
            } else {
                null
            },
        )
    }
}

@Composable
private fun ReportChart(title: String, series: ReportSeries, granularity: ReportGranularity) {
    val other = stringResource(Res.string.other)
    val names = series.parts.map { it.ifEmpty { other } }.ifEmpty { listOf(title) }
    val labels = series.points.map { it.date(granularity) }
    StackCard(Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s)) {
        StackBarChart(
            names.mapIndexed { index, name -> ChartSeries(name, series.points.map { it.values.getOrElse(index) { 0.0 } }) },
            labels,
            { it.asNumber() },
            stringResource(
                Res.string.android_report_chart_summary,
                title,
                labels.first(),
                labels.last(),
                series.points.sumOf { it.total }.asNumber(),
            ),
            Modifier.fillMaxWidth(),
            height = 240.dp,
        )
    }
}

internal val ReportGranularity.label: StringResource
    get() = when (this) {
        ReportGranularity.DAILY -> Res.string.daily
        ReportGranularity.WEEKLY -> Res.string.weekly
        ReportGranularity.MONTHLY -> Res.string.monthly
    }

private val ReportGranularity.dataTitle: StringResource
    get() = when (this) {
        ReportGranularity.DAILY -> Res.string.android_daily_data
        ReportGranularity.WEEKLY -> Res.string.android_weekly_data
        ReportGranularity.MONTHLY -> Res.string.android_monthly_data
    }

/** In the language of the app. A date that is written in another way stays as it is. */
internal fun ReportPoint.date(granularity: ReportGranularity): String {
    val date = day ?: return label.ifEmpty { MISSING }
    val locale = Locale.getDefault()
    val format = if (granularity == ReportGranularity.MONTHLY) {
        DateTimeFormatter.ofPattern("LLLL yyyy", locale)
    } else {
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
    }
    return format.format(date).replaceFirstChar { it.titlecase(locale) }
}

internal fun Double.asNumber(): String = NumberFormat.getNumberInstance().apply { maximumFractionDigits = 2 }.format(this)

// Previews

internal val previewSeries = ReportSeries(
    (1..7).map { ReportPoint("2026-12-0$it", LocalDate.of(2026, 12, it), listOf(900.0 + it * 70, 300.0 + it * 20)) },
    listOf("First-time download", "Redownload"),
)

@Composable
private fun Preview(state: ReportDetailState) = PreviewTheme {
    ReportDetailScreen(ReportCatalog.all[3], state, isWriting = false, rememberStackSnackbarState(), ReportDetailActions())
}

@StackScreenPreview
@Composable
private fun ReportPreview() =
    Preview(ReportDetailState(answer = ReportAnswer.Loaded(previewSeries, isStopped = true), isLoading = false, canEnable = true))

@StackScreenPreview
@Composable
private fun NotEnabledPreview() = Preview(ReportDetailState(answer = ReportAnswer.NotEnabled, isLoading = false, canEnable = true))

@StackScreenPreview
@Composable
private fun WaitingPreview() = Preview(ReportDetailState(answer = ReportAnswer.Waiting(null), isLoading = false))
