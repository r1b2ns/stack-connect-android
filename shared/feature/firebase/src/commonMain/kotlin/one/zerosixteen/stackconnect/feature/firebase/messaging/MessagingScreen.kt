package one.zerosixteen.stackconnect.feature.firebase.messaging

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.FilterField
import one.zerosixteen.stackconnect.core.appstoreui.MISSING
import one.zerosixteen.stackconnect.core.appstoreui.ScreenScope
import one.zerosixteen.stackconnect.core.appstoreui.asDateTime
import one.zerosixteen.stackconnect.core.appstoreui.formatted
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackSearch
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFab
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackOverflowMenu
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSkeletonRows
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLabel
import one.zerosixteen.stackconnect.core.designsystem.component.StackSwipeRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackTabs
import one.zerosixteen.stackconnect.core.designsystem.component.StackTag
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearch
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.extendedColors
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.CampaignRecord
import one.zerosixteen.stackconnect.core.model.CampaignStatus
import one.zerosixteen.stackconnect.core.model.CampaignTarget
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.accepted
import one.zerosixteen.stackconnect.core.resources.android_fcm_apps
import one.zerosixteen.stackconnect.core.resources.android_fcm_campaigns
import one.zerosixteen.stackconnect.core.resources.android_fcm_partly_failed
import one.zerosixteen.stackconnect.core.resources.android_fcm_reports
import one.zerosixteen.stackconnect.core.resources.android_fcm_reports_failed
import one.zerosixteen.stackconnect.core.resources.android_fcm_unknown
import one.zerosixteen.stackconnect.core.resources.android_fcm_unknown_message
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.campaigns_sent_from_stackconnect_will
import one.zerosixteen.stackconnect.core.resources.collapsed
import one.zerosixteen.stackconnect.core.resources.delete
import one.zerosixteen.stackconnect.core.resources.delivered
import one.zerosixteen.stackconnect.core.resources.delivery_reports_for_android_apps_will
import one.zerosixteen.stackconnect.core.resources.dropped
import one.zerosixteen.stackconnect.core.resources.failed_031a
import one.zerosixteen.stackconnect.core.resources.failed_470d
import one.zerosixteen.stackconnect.core.resources.messaging
import one.zerosixteen.stackconnect.core.resources.new_campaign
import one.zerosixteen.stackconnect.core.resources.no_android_apps_found_delivery_reports
import one.zerosixteen.stackconnect.core.resources.no_campaigns
import one.zerosixteen.stackconnect.core.resources.no_reports
import one.zerosixteen.stackconnect.core.resources.refresh
import one.zerosixteen.stackconnect.core.resources.search_campaigns_or_reports
import one.zerosixteen.stackconnect.core.resources.sent
import one.zerosixteen.stackconnect.core.resources.sent_c16b
import one.zerosixteen.stackconnect.feature.firebase.common.FailureActions
import one.zerosixteen.stackconnect.feature.firebase.common.FailureView
import one.zerosixteen.stackconnect.feature.firebase.common.LoadState
import one.zerosixteen.stackconnect.feature.firebase.common.failureActions
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.time.Clock

internal class MessagingActions(
    val onAdd: () -> Unit = {},
    val onDelete: (CampaignRecord) -> Unit = {},
    val onOpenReports: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val failure: FailureActions = FailureActions(onBack = {}),
)

@Composable
internal fun Messaging(accountId: String, projectId: String, navigator: Navigator) {
    val viewModel = koinViewModel<MessagingViewModel> { parametersOf(accountId, projectId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    var isAdding by rememberSaveable { mutableStateOf(false) }
    FeatureScreen(viewModel, snackbar) {
        MessagingScreen(
            state,
            MessagingActions(
                {
                    viewModel.tap(AnalyticsButton.ADD)
                    isAdding = true
                },
                viewModel::delete,
                viewModel::openReports,
                viewModel::refresh,
                failureActions(viewModel, accountId, navigator, onRetry = viewModel::refresh),
            ),
            snackbar,
        )
    }
    if (isAdding) {
        ScreenScope {
            NewCampaign(accountId, projectId) { result ->
                result?.let(viewModel::tellSent)
                isAdding = false
            }
        }
    }
}

private enum class MessagingTab { CAMPAIGNS, REPORTS }

private val MessagingTab.title: StringResource
    get() = if (this == MessagingTab.CAMPAIGNS) Res.string.android_fcm_campaigns else Res.string.android_fcm_reports

@Composable
internal fun MessagingScreen(
    state: MessagingState,
    actions: MessagingActions,
    snackbar: StackSnackbarState,
    modifier: Modifier = Modifier,
    startsOnReports: Boolean = false,
) {
    val pager = rememberPagerState(if (startsOnReports) 1 else 0) { MessagingTab.entries.size }
    val isOnReports = pager.targetPage == MessagingTab.REPORTS.ordinal
    LaunchedEffect(isOnReports) { if (isOnReports) actions.onOpenReports() }
    StackScaffold(
        topBar = {
            val refresh = StackAction(stringResource(Res.string.refresh), StackIcons.Refresh, onClick = actions.onRefresh)
            StackTopAppBar(
                stringResource(Res.string.messaging),
                onBack = actions.failure.onBack,
                menu = if (isOnReports) listOf(listOf(refresh)) else emptyList(),
                scrollBehavior = it,
            )
        },
        modifier = modifier,
        snackbar = snackbar,
        floatingActionButton = {
            if (!isOnReports && !state.campaigns.isNullOrEmpty()) {
                StackFab(stringResource(Res.string.new_campaign), StackIcons.Add, actions.onAdd)
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
            StackTabs(MessagingTab.entries.map { stringResource(it.title) }, pager)
            // The rows swipe, so the pages do not.
            HorizontalPager(pager, Modifier.weight(1f), userScrollEnabled = false) { page ->
                val inside = PaddingValues(bottom = padding.calculateBottomPadding())
                when (MessagingTab.entries[page]) {
                    MessagingTab.CAMPAIGNS -> CampaignList(state.campaigns, actions, inside)
                    MessagingTab.REPORTS -> Reports(state.reports, actions, inside)
                }
            }
        }
    }
}

@Composable
private fun CampaignList(campaigns: List<CampaignRecord>?, actions: MessagingActions, padding: PaddingValues) {
    val query = rememberTextFieldState()
    when {
        campaigns == null -> {
            StackSkeletonRows(Modifier.padding(padding))
        }

        campaigns.isEmpty() -> {
            StackEmptyState(
                stringResource(Res.string.no_campaigns),
                Modifier.padding(padding),
                stringResource(Res.string.campaigns_sent_from_stackconnect_will),
                StackIcons.NotificationsOff,
                stringResource(Res.string.new_campaign),
                actions.onAdd,
            )
        }

        else -> {
            val text = query.text.trim().toString()
            val found = StackSearch.filter(campaigns, text) { listOf(it.title, it.body, it.targetValue, it.analyticsLabel) }
            LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = ROOM_FOR_BUTTON)) {
                item(key = "search") { MessagingSearch(query, text, found.size) }
                stackGroup(found, key = CampaignRecord::id) { campaign, position -> CampaignEntry(campaign, position, actions.onDelete) }
            }
        }
    }
}

@Composable
private fun MessagingSearch(query: TextFieldState, text: String, count: Int) = Column {
    TrackSearch(text, count)
    FilterField(
        query,
        stringResource(Res.string.search_campaigns_or_reports),
        Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s),
    )
    if (count == 0 && text.isNotEmpty()) StackNoResults(text)
}

@Composable
private fun CampaignEntry(campaign: CampaignRecord, position: RowPosition, onDelete: (CampaignRecord) -> Unit) {
    val delete = StackAction(stringResource(Res.string.delete), StackIcons.Delete, isDestructive = true) { onDelete(campaign) }
    StackSwipeRow(endAction = delete) {
        StackRow(
            position = position,
            leading = { StatusIcon(campaign.status) },
            trailing = { StackOverflowMenu(listOf(listOf(delete))) },
            supporting = { CampaignFacts(campaign) },
            name = campaign.title,
        ) { Text(campaign.title) }
    }
}

@Composable
private fun CampaignFacts(campaign: CampaignRecord) = Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
    if (campaign.status != CampaignStatus.SENT) StackStatusLabel(stringResource(campaign.status.title), campaign.status.tone)
    Text(campaign.body, maxLines = 2, overflow = TextOverflow.Ellipsis)
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        StackIcon(campaign.targetType.icon, contentDescription = null, Modifier.size(TARGET_ICON))
        Text(campaign.targetText, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
    val counts = listOfNotNull(
        if (campaign.sentCount > 0) stringResource(Res.string.sent, campaign.sentCount) else null,
        if (campaign.failedCount > 0) stringResource(Res.string.failed_470d, campaign.failedCount) else null,
    )
    if (campaign.sentCount + campaign.failedCount > 1 || campaign.failedCount > 0) Text(counts.joinToString(" · "))
    if (campaign.status == CampaignStatus.UNKNOWN) Text(stringResource(Res.string.android_fcm_unknown_message))
    Text(campaign.sentAt.asDateTime(), style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun StatusIcon(status: CampaignStatus) {
    val icon = when (status) {
        CampaignStatus.SENT -> StackIcons.CheckCircleFilled
        CampaignStatus.PARTIALLY_FAILED -> StackIcons.WarningFilled
        CampaignStatus.FAILED -> StackIcons.ErrorFilled
        CampaignStatus.UNKNOWN -> StackIcons.Help
    }
    val colors = MaterialTheme.extendedColors
    val tint = when (status.tone) {
        StatusTone.SUCCESS -> colors.success.color
        StatusTone.ERROR -> MaterialTheme.colorScheme.error
        else -> colors.warning.color
    }
    StackIcon(icon, stringResource(status.title), tint = tint)
}

private val CampaignStatus.tone: StatusTone
    get() = when (this) {
        CampaignStatus.SENT -> StatusTone.SUCCESS
        CampaignStatus.PARTIALLY_FAILED, CampaignStatus.UNKNOWN -> StatusTone.WARNING
        CampaignStatus.FAILED -> StatusTone.ERROR
    }

private val CampaignStatus.title: StringResource
    get() = when (this) {
        CampaignStatus.SENT -> Res.string.sent_c16b
        CampaignStatus.PARTIALLY_FAILED -> Res.string.android_fcm_partly_failed
        CampaignStatus.FAILED -> Res.string.failed_031a
        CampaignStatus.UNKNOWN -> Res.string.android_fcm_unknown
    }

private val CampaignTarget.icon: DrawableResource
    get() = when (this) {
        CampaignTarget.CONDITION -> StackIcons.FilterList
        CampaignTarget.USER_SEGMENT -> StackIcons.Group
        CampaignTarget.TOPIC, CampaignTarget.UNKNOWN -> StackIcons.Tag
    }

private val CampaignRecord.targetText: String
    @Composable get() {
        if (targetType != CampaignTarget.USER_SEGMENT) return targetValue
        val count = targetValue.split(",").size
        return pluralStringResource(Res.plurals.android_fcm_apps, count, count)
    }

// Reports

@Composable
private fun Reports(state: ReportsState, actions: MessagingActions, padding: PaddingValues) {
    val failure = state.load.blocking(hasContent = state.reports != null)
    StackPullToRefresh(state.load.isSyncing && state.reports != null, actions.onRefresh) {
        when {
            failure != null -> FailureView(failure, actions.failure, Modifier.padding(padding))

            state.reports == null -> StackSkeletonRows(Modifier.padding(padding))

            state.reports.isEmpty() && state.failed.isEmpty() -> StackEmptyState(
                stringResource(Res.string.no_reports),
                Modifier.padding(padding),
                stringResource(
                    if (state.hasAndroidApps) {
                        Res.string.delivery_reports_for_android_apps_will
                    } else {
                        Res.string.no_android_apps_found_delivery_reports
                    },
                ),
                StackIcons.BarChartFilled,
            )

            else -> ReportList(state.reports, state.failed, actions.onRefresh, padding)
        }
    }
}

@Composable
private fun ReportList(reports: List<DeliveryReport>, failed: List<FailedReport>, onRefresh: () -> Unit, padding: PaddingValues) {
    val query = rememberTextFieldState()
    val text = query.text.trim().toString()
    val found = StackSearch.filter(reports, text) { listOf(it.date?.toString(), it.label, it.appName) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = Spacing.xl)) {
        item(key = "search") { MessagingSearch(query, text, found.size) }
        items(failed, key = { "failed.${it.appId}" }) { app ->
            StackInlineError(
                "${stringResource(Res.string.android_fcm_reports_failed, app.appName)}. ${app.message.asString()}",
                Modifier.padding(horizontal = screenMargin(), vertical = Spacing.xs),
                onRetry = onRefresh,
            )
        }
        stackGroup(found, key = DeliveryReport::id) { report, position -> ReportRow(report, position) }
    }
}

@Composable
private fun ReportRow(report: DeliveryReport, position: RowPosition) = StackRow(
    position = position,
    overline = { Text(report.appName) },
    supporting = {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            report.label?.let { StackTag(it) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Figure(Res.string.accepted, report.accepted.toInt().formatted())
                Figure(Res.string.delivered, report.delivered.asPercent())
                Figure(Res.string.collapsed, report.collapsed.asPercent())
                Figure(Res.string.dropped, report.dropped.asPercent())
            }
        }
    },
) { Text(report.date?.asText() ?: MISSING) }

@Composable
private fun Figure(label: StringResource, value: String) = Column(Modifier.semantics(mergeDescendants = true) { }) {
    Text(value, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium)
    Text(stringResource(label), style = MaterialTheme.typography.labelMedium)
}

private fun Double?.asPercent(): String = if (this == null) MISSING else NumberFormat.getPercentInstance().format(this / PERCENT)

private fun LocalDate.asText(): String =
    DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.getDefault()).format(this)

private const val PERCENT = 100
private val TARGET_ICON = 16.dp

/** The last row can be scrolled above the button. */
private val ROOM_FOR_BUTTON = 96.dp

private fun previewCampaign(id: String, status: CampaignStatus, sent: Int, failed: Int) = CampaignRecord(
    id,
    "New trails near you",
    "Three loops were added this week. Open the map to see them.",
    targetType = if (sent + failed > 1) CampaignTarget.USER_SEGMENT else CampaignTarget.TOPIC,
    targetValue = if (sent + failed > 1) "a,b" else "news",
    sentAt = Clock.System.now(),
    status = status,
    sentCount = sent,
    failedCount = failed,
)

@Composable
private fun PreviewMessaging(state: MessagingState, startsOnReports: Boolean = false) = PreviewTheme {
    MessagingScreen(state, MessagingActions(), rememberStackSnackbarState(), startsOnReports = startsOnReports)
}

@StackScreenPreview
@Composable
private fun CampaignsPreview() = PreviewMessaging(
    MessagingState(
        listOf(
            previewCampaign("1", CampaignStatus.SENT, 1, 0),
            previewCampaign("2", CampaignStatus.PARTIALLY_FAILED, 1, 1),
            previewCampaign("3", CampaignStatus.FAILED, 0, 1),
            previewCampaign("4", CampaignStatus.UNKNOWN, 0, 0),
        ),
    ),
)

@StackScreenPreview
@Composable
private fun NoCampaignsPreview() = PreviewMessaging(MessagingState(emptyList()))

@StackScreenPreview
@Composable
private fun ReportsPreview() = PreviewMessaging(
    MessagingState(
        emptyList(),
        ReportsState(
            LoadState(isSyncing = false),
            listOf(DeliveryReport("1", "Trailhead Android", LocalDate.now(), "weekly_digest", 18_240, 93.2, 0.0, 5.1)),
            listOf(FailedReport("2", "Trailhead Wear", UiText.of(Res.string.no_reports))),
        ),
    ),
    startsOnReports = true,
)
