package one.zerosixteen.stackconnect.feature.settings.audit

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.AppDispatchers
import one.zerosixteen.stackconnect.core.networkaudit.AuditEventSummary
import one.zerosixteen.stackconnect.core.networkaudit.AuditRetention
import one.zerosixteen.stackconnect.core.networkaudit.AuditSettings
import one.zerosixteen.stackconnect.core.networkaudit.AuditStore
import java.time.LocalDate
import java.time.ZoneId
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.toJavaInstant

@Immutable
internal data class AuditState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val retentionDays: Int = AuditRetention.FIFTEEN_DAYS.days,
    val today: LocalDate = LocalDate.MIN,
    val totals: AuditTotals = AuditTotals(),
    val hasEvents: Boolean = false,
    val filter: AuditFilter = AuditFilter.ALL,
    /** What the filter and the search leave. */
    val days: List<AuditDay> = emptyList(),
    val destinations: List<AuditDestination> = emptyList(),
) {
    val eventCount: Int get() = days.sumOf { it.events.size }
    val firstEventId: String? get() = days
        .firstOrNull()
        ?.events
        ?.first()
        ?.id
}

internal class AuditViewModel(
    initialFilter: AuditFilter,
    private val store: AuditStore,
    private val settings: AuditSettings,
    private val clock: Clock,
    private val dispatchers: AppDispatchers,
    private val analytics: AnalyticsTracker,
    private val zone: ZoneId = ZoneId.systemDefault(),
) : ViewModel() {
    val query = TextFieldState()
    private val filter = MutableStateFlow(initialFilter)
    private val refreshes = MutableStateFlow(0)
    private val current = MutableStateFlow(AuditState(filter = initialFilter))
    val state: StateFlow<AuditState> = current.asStateFlow()

    private class Log(val days: Int, val events: List<AuditEventSummary>)

    init {
        val log = combine(settings.retention, store.revision, refreshes) { retention, _, _ -> retention }
            .conflate()
            .map { retention -> Log(retention.days, store.summaries(retention.cutoff(clock.now()))) }
        viewModelScope.launch {
            combine(log, filter, snapshotFlow { query.text.toString() }) { events, filter, text -> state(events, filter, text) }
                .flowOn(dispatchers.default)
                .collect { current.value = it }
        }
    }

    private fun state(log: Log, filter: AuditFilter, text: String): AuditState {
        val today = clock
            .now()
            .toJavaInstant()
            .atZone(zone)
            .toLocalDate()
        val shown = log.events.matching(filter, text)
        return AuditState(
            isLoading = false,
            retentionDays = log.days,
            today = today,
            totals = log.events.totals(today, zone),
            hasEvents = log.events.isNotEmpty(),
            filter = filter,
            days = shown.byDay(zone),
            destinations = log.events.matching(AuditFilter.ALL, text).destinations(),
        )
    }

    fun setFilter(value: AuditFilter) {
        filter.value = value
    }

    fun refresh() {
        current.update { it.copy(isRefreshing = true) }
        refreshes.update { it + 1 }
    }

    fun tap(button: AnalyticsButton) = analytics.track(AnalyticsEvent.buttonTap(button, AnalyticsScreen.NETWORK_AUDIT))
}
