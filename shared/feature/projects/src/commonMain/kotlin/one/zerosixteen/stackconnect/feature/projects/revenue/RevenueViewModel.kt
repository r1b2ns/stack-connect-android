package one.zerosixteen.stackconnect.feature.projects.revenue

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.FeatureViewModel
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.RevenueEvent
import one.zerosixteen.stackconnect.core.model.RevenueEventKind
import one.zerosixteen.stackconnect.core.model.RevenueEventProvider
import one.zerosixteen.stackconnect.core.model.StackProjectItem
import one.zerosixteen.stackconnect.core.model.isAppleIdSession
import one.zerosixteen.stackconnect.core.model.providerType
import one.zerosixteen.stackconnect.core.navigation.RevenueRoute
import one.zerosixteen.stackconnect.core.resources.resolve
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.data.ProjectInventory
import one.zerosixteen.stackconnect.core.sync.data.RevenueRange
import one.zerosixteen.stackconnect.core.sync.data.RevenueRepository
import one.zerosixteen.stackconnect.core.sync.data.RevenueSummary
import java.time.ZoneId
import kotlin.time.Clock
import kotlin.time.Instant

/** Why there is nothing to list yet. */
enum class RevenueGate { ALERTS_OFF, NEEDS_API_KEY }

@Immutable
data class RevenueUiState(
    val isLoading: Boolean = true,
    val provider: RevenueEventProvider = RevenueEventProvider.APP_STORE,
    /** Google Play apps are called by their package, as on iOS. */
    val appName: String = "",
    val gate: RevenueGate? = null,
    val range: RevenueRange = RevenueRange.TODAY,
    val filter: RevenueEventKind? = null,
    val summary: RevenueSummary = RevenueSummary.of(emptyList(), RevenueEventProvider.APP_STORE, Instant.DISTANT_PAST, "USD"),
    /** The one whose details are open. */
    val event: RevenueEvent? = null,
)

internal class RevenueDependencies(
    val revenue: RevenueRepository,
    val accounts: AccountRepository,
    val inventory: ProjectInventory,
    val flags: FeatureFlags,
    val clock: Clock,
)

/** The sales of one app, from the push alerts this device received. No store is asked for anything. */
internal class RevenueViewModel(
    route: RevenueRoute,
    private val dependencies: RevenueDependencies,
    tracker: AnalyticsTracker,
) : FeatureViewModel(tracker, AnalyticsScreen.REVENUE) {
    private val accountId = route.accountId
    private val appId = route.appId

    private data class Choice(
        val range: RevenueRange = RevenueRange.TODAY,
        val filter: RevenueEventKind? = null,
        val event: RevenueEvent? = null,
    )

    private data class App(val provider: RevenueEventProvider, val name: String, val hasAppleIdSession: Boolean)

    private val choice = MutableStateFlow(Choice())

    /** A new day, or an hour later, moves what "today" and "the last 7 days" are. */
    private val clock = MutableStateFlow(dependencies.clock.now())

    private val app = combine(dependencies.accounts.accounts, dependencies.inventory.observe()) { accounts, items ->
        val account = accounts.firstOrNull { it.id == accountId }
        if (account?.providerType == ProviderType.GOOGLE_PLAY) {
            App(RevenueEventProvider.GOOGLE_PLAY, appId, hasAppleIdSession = false)
        } else {
            val found = items.resolve(StackProjectItem.AppStoreApp(accountId, appId))
            App(RevenueEventProvider.APP_STORE, found?.takeIf { !it.isMissing }?.title.orEmpty(), account?.isAppleIdSession == true)
        }
    }.distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val alerts = app
        .map { it.provider }
        .distinctUntilChanged()
        .flatMapLatest { dependencies.revenue.observeAlertsOn(it, accountId, appId) }

    val state: StateFlow<RevenueUiState> = combine(
        app,
        alerts,
        dependencies.revenue.observe(accountId, appId),
        choice,
        combine(clock, dependencies.flags.changes) { now, flags -> now to flags.isEnabled(FeatureFlag.APPLE_ID_SIGN_IN) },
    ) { app, hasAlerts, events, choice, (now, hasAppleId) ->
        val since = choice.range.start(now, ZoneId.systemDefault())
        RevenueUiState(
            isLoading = false,
            provider = app.provider,
            appName = app.name,
            gate = when {
                app.hasAppleIdSession && hasAppleId -> RevenueGate.NEEDS_API_KEY
                !hasAlerts -> RevenueGate.ALERTS_OFF
                else -> null
            },
            range = choice.range,
            filter = choice.filter,
            summary = RevenueSummary.of(events, app.provider, since, localCurrency()),
            event = choice.event,
        )
    }.stateIn(viewModelScope, whileShown, RevenueUiState())

    /** Called while the screen is in front, about once a minute. */
    fun onTime(now: Instant) {
        clock.value = now
    }

    fun setRange(range: RevenueRange) {
        tap(AnalyticsButton.REVENUE_RANGE)
        choice.value = Choice(range)
    }

    /** The same tile again shows all. */
    fun toggleFilter(kind: RevenueEventKind) {
        tap(AnalyticsButton.REVENUE_TILE)
        choice.update { it.copy(filter = kind.takeIf { _ -> it.filter != kind }) }
    }

    fun showAll() {
        tap(AnalyticsButton.REVENUE_SHOW_ALL)
        choice.update { it.copy(filter = null) }
    }

    fun open(event: RevenueEvent) {
        tap(AnalyticsButton.REVENUE_EVENT)
        choice.update { it.copy(event = event) }
    }

    fun closeEvent() = choice.update { it.copy(event = null) }
}
