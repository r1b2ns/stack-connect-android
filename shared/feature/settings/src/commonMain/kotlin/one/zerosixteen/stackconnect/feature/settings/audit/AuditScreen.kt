package one.zerosixteen.stackconnect.feature.settings.audit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import io.ktor.http.isSuccess
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.Kpi
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackFilterChips
import one.zerosixteen.stackconnect.core.designsystem.component.StackIconButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackKpiRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlaceholderRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSegmentedChoice
import one.zerosixteen.stackconnect.core.designsystem.component.StackSkeletonRows
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIconTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearchBar
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.TileColors
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.networkaudit.AuditCategory
import one.zerosixteen.stackconnect.core.networkaudit.AuditDirection
import one.zerosixteen.stackconnect.core.networkaudit.AuditEventKind
import one.zerosixteen.stackconnect.core.networkaudit.AuditEventSummary
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_audit_destinations_footer
import one.zerosixteen.stackconnect.core.resources.android_audit_events
import one.zerosixteen.stackconnect.core.resources.android_audit_events_filtered
import one.zerosixteen.stackconnect.core.resources.android_audit_requests
import one.zerosixteen.stackconnect.core.resources.audit
import one.zerosixteen.stackconnect.core.resources.copy
import one.zerosixteen.stackconnect.core.resources.destinations
import one.zerosixteen.stackconnect.core.resources.events_8d14
import one.zerosixteen.stackconnect.core.resources.export_3664
import one.zerosixteen.stackconnect.core.resources.export_records
import one.zerosixteen.stackconnect.core.resources.kept_for_days_older_events_are_deleted
import one.zerosixteen.stackconnect.core.resources.no_destinations_yet
import one.zerosixteen.stackconnect.core.resources.no_events_for_this_filter
import one.zerosixteen.stackconnect.core.resources.requests_today
import one.zerosixteen.stackconnect.core.resources.retention_and_storage
import one.zerosixteen.stackconnect.core.resources.search_host_or_path
import one.zerosixteen.stackconnect.core.resources.sent_received
import one.zerosixteen.stackconnect.core.resources.stays_on_this_device
import one.zerosixteen.stackconnect.core.resources.today
import one.zerosixteen.stackconnect.core.resources.where_the_app_connects_days
import one.zerosixteen.stackconnect.core.resources.yesterday
import one.zerosixteen.stackconnect.feature.settings.common.asWeekday
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import java.time.LocalDate
import java.time.ZoneId
import kotlin.time.Instant
import kotlin.time.toJavaInstant

internal class AuditActions(
    val onBack: () -> Unit = {},
    val onFilter: (AuditFilter) -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onOpen: (AuditEventSummary) -> Unit = {},
    val onRetention: () -> Unit = {},
    val onExport: () -> Unit = {},
    val onCopyHost: (String) -> Unit = {},
)

/** @param selectedId of the event at the side, `null` when the list is alone */
@Composable
internal fun AuditScreen(
    state: AuditState,
    query: TextFieldState,
    actions: AuditActions,
    snackbar: StackSnackbarState = rememberStackSnackbarState(),
    isBesideEvent: Boolean = false,
    selectedId: String? = null,
) {
    var showsDestinations by rememberSaveable { mutableStateOf(false) }
    StackScaffold(
        topBar = {
            StackTopAppBar(
                stringResource(Res.string.audit),
                onBack = actions.onBack,
                actions = listOf(
                    StackAction(
                        stringResource(Res.string.export_records),
                        StackIcons.Share,
                        isEnabled = state.hasEvents,
                        onClick = actions.onExport,
                    ),
                    StackAction(stringResource(Res.string.retention_and_storage), StackIcons.Settings, onClick = actions.onRetention),
                ),
                scrollBehavior = it,
            )
        },
        snackbar = snackbar,
    ) { padding ->
        if (state.isLoading) {
            StackSkeletonRows(Modifier.padding(padding))
        } else {
            StackPullToRefresh(state.isRefreshing, actions.onRefresh) {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = Spacing.l)) {
                    item("search") { Search(query, state.days, actions.onOpen) }
                    if (!isBesideEvent) item("where") { StoredHere(state.retentionDays, actions.onRetention) }
                    item("totals") { Totals(state, isBesideEvent) }
                    item("tabs") { Tabs(showsDestinations) { showsDestinations = it } }
                    if (showsDestinations) {
                        destinations(state, actions.onCopyHost)
                    } else {
                        events(state, actions, isBesideEvent, selectedId)
                    }
                }
            }
        }
    }
}

/** The list below keeps to what was typed too, and so does an export. */
@Composable
private fun Search(query: TextFieldState, days: List<AuditDay>, onOpen: (AuditEventSummary) -> Unit) =
    StackSearchBar(query, stringResource(Res.string.search_host_or_path), Modifier.padding(vertical = Spacing.s)) { close ->
        val found = remember(days) { days.flatMap { it.events } }
        if (found.isEmpty()) {
            StackNoResults(query.text.toString())
        } else {
            LazyColumn {
                stackGroup(found, key = AuditEventSummary::id) { event, position ->
                    EventRow(event, position) {
                        close()
                        onOpen(event)
                    }
                }
            }
        }
    }

@Composable
private fun StoredHere(days: Int, onClick: () -> Unit) = StackListRow(
    stringResource(Res.string.stays_on_this_device),
    Modifier.padding(vertical = Spacing.s),
    subtitle = stringResource(Res.string.kept_for_days_older_events_are_deleted, days),
    leading = { StackIconTile(StackIcons.LockFilled, TileColors.indigo) },
    onClick = onClick,
    position = RowPosition(0, 1),
)

@Composable
private fun Totals(state: AuditState, isBesideEvent: Boolean) = StackKpiRow(
    listOfNotNull(
        Kpi(stringResource(Res.string.requests_today), state.totals.requests.toString()),
        Kpi(stringResource(Res.string.sent_received), sizesText(state.totals.sent, state.totals.received, separator = "\n")),
        Kpi(stringResource(Res.string.destinations), state.destinations.size.toString()).takeUnless { isBesideEvent },
    ),
    Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s),
)

@Composable
private fun Tabs(showsDestinations: Boolean, onChange: (Boolean) -> Unit) {
    val events = stringResource(Res.string.events_8d14)
    val destinations = stringResource(Res.string.destinations)
    StackSegmentedChoice(
        listOf(false, true),
        showsDestinations,
        { if (it) destinations else events },
        onChange,
        Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s),
    )
}

private fun LazyListScope.events(state: AuditState, actions: AuditActions, isBesideEvent: Boolean, selectedId: String?) {
    item("filters") {
        val titles = AuditFilter.entries.associateWith { filter -> filter.title?.let { stringResource(it) } ?: filter.text }
        StackFilterChips(AuditFilter.entries, state.filter, { titles.getValue(it) }, actions.onFilter)
    }
    if (state.days.isEmpty()) {
        item("empty") { StackPlaceholderRow(stringResource(Res.string.no_events_for_this_filter)) }
        return
    }
    item("count") {
        StackSectionHeader(pluralStringResource(Res.plurals.android_audit_events_filtered, state.eventCount, state.eventCount)) {
            StackButton(stringResource(Res.string.export_3664), actions.onExport, emphasis = ButtonEmphasis.TEXT)
        }
    }
    state.days.forEach { day ->
        stickyHeader(day.date.toString()) { DayHeader(day, state.today) }
        stackGroup(day.events, key = AuditEventSummary::id) { event, position ->
            EventRow(
                event,
                position,
                isCompact = isBesideEvent,
                isSelected = if (isBesideEvent) event.id == selectedId else null,
                onClick = { actions.onOpen(event) },
            )
        }
    }
}

@Composable
private fun DayHeader(day: AuditDay, today: LocalDate) {
    val name = when (day.date) {
        today -> stringResource(Res.string.today)
        today.minusDays(1) -> stringResource(Res.string.yesterday)
        else -> day.date.asWeekday()
    }
    Surface {
        val count = day.events.size
        StackSectionHeader("$name · ${pluralStringResource(Res.plurals.android_audit_events, count, count)}")
    }
}

private fun LazyListScope.destinations(state: AuditState, onCopy: (String) -> Unit) {
    item("where-header") { StackSectionHeader(stringResource(Res.string.where_the_app_connects_days, state.retentionDays)) }
    if (state.destinations.isEmpty()) {
        item("no-destinations") { StackPlaceholderRow(stringResource(Res.string.no_destinations_yet)) }
        return
    }
    stackGroup(state.destinations, key = AuditDestination::host) { destination, position ->
        DestinationRow(destination, position) { onCopy(destination.host) }
    }
    item("where-footer") { StackSectionFooter(stringResource(Res.string.android_audit_destinations_footer)) }
}

@Composable
private fun DestinationRow(destination: AuditDestination, position: RowPosition, onCopy: () -> Unit) = StackRow(
    position = position,
    trailing = {
        StackIconButton(StackIcons.ContentCopy, stringResource(Res.string.copy) + ": " + destination.host, onCopy)
    },
    supporting = {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(stringResource(destination.purpose))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                CategoryTag(destination.category)
                Text(stringResource(Res.string.android_audit_requests, destination.requests), style = MaterialTheme.typography.labelMedium)
                Text(sizesText(destination.sent, destination.received), style = MaterialTheme.typography.labelMedium)
            }
        }
    },
) { Text(destination.host) }

private val previewDate = Instant.fromEpochSeconds(1_780_000_000)

internal val previewEvents = listOf(
    AuditEventSummary(
        "1",
        AuditEventKind.HTTP,
        AuditDirection.OUTBOUND,
        AuditCategory.APPLE,
        previewDate,
        "GET",
        "api.appstoreconnect.apple.com",
        "/v1/apps",
        200,
        isSuccess = true,
        bytesSent = 0,
        bytesReceived = 18_400,
    ),
    AuditEventSummary(
        "2",
        AuditEventKind.HTTP,
        AuditDirection.OUTBOUND,
        AuditCategory.CODE,
        previewDate,
        "GET",
        "api.github.com",
        "/repos/northwind/trailhead-app/actions/runs",
        404,
        isSuccess = false,
        bytesReceived = 120,
    ),
)

internal val previewAudit = AuditState(
    isLoading = false,
    today = previewDate.toJavaInstant().atZone(ZoneId.of("UTC")).toLocalDate(),
    totals = AuditTotals(2, 0, 18_520),
    hasEvents = true,
    days = previewEvents.byDay(ZoneId.of("UTC")),
    destinations = previewEvents.destinations(),
)

@StackScreenPreview
@Composable
private fun AuditPreview() = PreviewTheme { AuditScreen(previewAudit, TextFieldState(), AuditActions()) }

@StackScreenPreview
@Composable
private fun EmptyAuditPreview() = PreviewTheme {
    AuditScreen(AuditState(isLoading = false), TextFieldState(), AuditActions())
}
