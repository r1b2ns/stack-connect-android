package one.zerosixteen.stackconnect.feature.now.board

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.catalog.body
import one.zerosixteen.stackconnect.core.common.Connectivity
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.NowWidgetKind
import one.zerosixteen.stackconnect.core.model.NowWidgetLayout
import one.zerosixteen.stackconnect.core.model.isLive
import one.zerosixteen.stackconnect.core.navigation.ConnectAccountRoute
import one.zerosixteen.stackconnect.core.navigation.ConnectSource
import one.zerosixteen.stackconnect.core.now.NowAccount
import one.zerosixteen.stackconnect.core.now.NowCard
import one.zerosixteen.stackconnect.core.now.NowCardContent
import one.zerosixteen.stackconnect.core.now.NowDestination
import one.zerosixteen.stackconnect.core.now.NowSection
import one.zerosixteen.stackconnect.core.now.NowWidget
import one.zerosixteen.stackconnect.core.now.NowWidgetBody
import one.zerosixteen.stackconnect.core.now.analyticsValue
import one.zerosixteen.stackconnect.core.now.data.NowLayoutStore
import one.zerosixteen.stackconnect.core.now.data.NowLiveRefresher
import one.zerosixteen.stackconnect.core.now.data.NowSnapshot
import one.zerosixteen.stackconnect.core.now.isList
import one.zerosixteen.stackconnect.core.now.totalBucket
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.apple_account_reconnected
import one.zerosixteen.stackconnect.core.sync.SyncState
import one.zerosixteen.stackconnect.feature.now.AllAppsRoute
import one.zerosixteen.stackconnect.feature.now.EditNowRoute
import one.zerosixteen.stackconnect.feature.now.NowGalleryRoute
import one.zerosixteen.stackconnect.feature.now.common.NowScreenDependencies
import one.zerosixteen.stackconnect.feature.now.common.NowScreenViewModel
import one.zerosixteen.stackconnect.feature.now.common.WidgetContext
import kotlin.time.Duration
import kotlin.time.Instant

@Immutable
internal data class NowState(
    val isLoading: Boolean = true,
    val now: Instant = Instant.DISTANT_PAST,
    val counts: Counts = Counts(),
    /** How old what is stored is, while there is no connection. */
    val offlineFor: Duration? = null,
    /** How many accounts of how many are done, while they sync. */
    val syncProgress: Pair<Int, Int>? = null,
    val signIns: List<AccountModel> = emptyList(),
    val failed: List<AccountModel> = emptyList(),
    val loading: List<AccountModel> = emptyList(),
    /** The ones with something, in the order of the user. */
    val widgets: List<NowWidget> = emptyList(),
    val hasWidgets: Boolean = false,
    val context: WidgetContext = WidgetContext(),
    val banners: Banners = Banners(),
) {
    @Immutable
    data class Counts(val live: Int = 0, val attention: Int = 0, val new: Int = 0) {
        /** Also with something new: that is only good news. */
        val isQuiet: Boolean get() = live + attention == 0
    }

    val hasAccounts: Boolean get() = context.accounts.isNotEmpty()

    /** Something on screen counts seconds. */
    val ticks: Boolean
        get() = widgets.any { widget ->
            (widget.body as? NowWidgetBody.Cards)?.cards.orEmpty().any { it.isRunning }
        }
}

internal val NowCard.isRunning: Boolean
    get() = when (val content = content) {
        is NowCardContent.PipelineRun -> content.run.isLive
        is NowCardContent.DeliveryProgress -> content.delivery.endedAt == null
        else -> false
    }

internal class NowDependencies(
    val screen: NowScreenDependencies,
    val layouts: NowLayoutStore,
    val live: NowLiveRefresher,
    val banners: BannerSource,
    val connectivity: Connectivity,
    val flags: FeatureFlags,
)

/** The board of Now. */
internal class NowViewModel(private val now: NowDependencies, tracker: AnalyticsTracker) :
    NowScreenViewModel(now.screen, tracker, AnalyticsScreen.TODAY) {
    val state: StateFlow<NowState> = combine(
        now.screen.repository.snapshots,
        now.layouts.layout,
        now.banners.banners,
        now.connectivity.isOnline,
        now.screen.sync.state,
        ::state,
    ).flowOn(Dispatchers.Default).stateIn(viewModelScope, whileShown, NowState())

    init {
        viewModelScope.launch { now.banners.reconnected.collect { tell(Res.string.apple_account_reconnected) } }
    }

    private fun state(
        snapshot: NowSnapshot,
        layout: NowWidgetLayout,
        banners: Banners,
        isOnline: Boolean,
        sync: SyncState,
    ): NowState {
        val board = snapshot.board
        val accounts = board.feed.accounts.groupBy({ it.state }, { it.account })
        val bannered = banners.signIns.map { it.id } + listOfNotNull(banners.code?.accountId)
        val isLoading = accounts[NowAccount.State.FIRST_LOAD].orEmpty()
        return NowState(
            isLoading = false,
            now = board.data.now,
            counts = NowState.Counts(
                live = board.feed.cards(NowSection.LIVE).size,
                attention = board.feed.cards(NowSection.ATTENTION).size,
                new = board.feed.newCount,
            ),
            offlineFor = snapshot.updatedAt?.takeIf { !isOnline }?.let { board.data.now - it },
            syncProgress = (sync.completedAccountCount to sync.accountCount).takeIf { sync.isSyncing && it.second > 0 },
            // The banner says it already; a row stays once it is closed.
            signIns = accounts[NowAccount.State.SIGN_IN_REQUIRED].orEmpty().filter { it.id !in bannered },
            failed = accounts[NowAccount.State.FAILED].orEmpty(),
            loading = isLoading,
            widgets = board.widgets(layout).filter { !it.body.isEmpty },
            hasWidgets = layout.widgets.isNotEmpty(),
            context = WidgetContext(
                board.data.accounts,
                board.feed.newCardIds,
                namesAppleId = now.flags.isEnabled(FeatureFlag.APPLE_ID_SIGN_IN),
            ),
            banners = banners,
        )
    }

    /** Everything that only runs while the board is on screen. Until it is cancelled. */
    suspend fun follow() = coroutineScope {
        launch { now.screen.readStates.opened() }
        launch { now.screen.refresher.follow() }
        launch { now.live.follow() }
        Unit
    }

    fun openWidget(widget: NowWidget) {
        action(
            AnalyticsAction.NOW_WIDGET_TAP,
            AnalyticsParameterKey.WIDGET to widget.kind.analyticsValue,
            AnalyticsParameterKey.ELEMENT to "header",
            AnalyticsParameterKey.DESTINATION to widget.destination.analytics,
        )
        if (widget.body.total > 0 && widget.kind.isList) {
            action(
                AnalyticsAction.NOW_WIDGET_SEE_ALL,
                AnalyticsParameterKey.KIND to widget.kind.analyticsValue,
                AnalyticsParameterKey.TOTAL to totalBucket(widget.body.total),
            )
        }
        open(widget.destination, card = null, accountIds)
    }

    fun openItem(widget: NowWidget, destination: NowDestination, card: NowCard?) {
        action(
            AnalyticsAction.NOW_WIDGET_TAP,
            AnalyticsParameterKey.WIDGET to widget.kind.analyticsValue,
            AnalyticsParameterKey.ELEMENT to widget.element,
            AnalyticsParameterKey.DESTINATION to destination.analytics,
        )
        open(destination, card, accountIds)
    }

    private val accountIds: Set<String> get() = state.value.context.accounts.keys

    private val NowWidget.element: String
        get() = when (kind) {
            NowWidgetKind.NUMBERS -> "metric"
            NowWidgetKind.REVIEWS -> "review"
            NowWidgetKind.RATINGS, NowWidgetKind.REALTIME, NowWidgetKind.STABILITY, NowWidgetKind.REMOTE_CONFIG -> "hero_value"
            NowWidgetKind.LIVE, NowWidgetKind.ATTENTION, NowWidgetKind.ACTIVITY -> "item"
            else -> "row"
        }

    fun openAllApps() {
        action(AnalyticsAction.NOW_ALL_APPS_OPENED)
        open(AllAppsRoute)
    }

    fun addAccount() {
        tap(AnalyticsButton.ADD_ACCOUNT)
        open(ConnectAccountRoute.choose(ConnectSource.NOW))
    }

    /** @param source for analytics */
    fun edit(source: String) = open(EditNowRoute(source))

    fun openGallery(source: String) = open(NowGalleryRoute(source))

    fun signIn(account: AccountModel) {
        tap(AnalyticsButton.SIGN_IN_AGAIN)
        open(ConnectAccountRoute.reconnect(account.id, ConnectSource.NOW))
    }

    fun chooseSignIn() = tap(AnalyticsButton.CHOOSE_SIGN_IN_AGAIN)

    fun enterCode(code: Banners.WaitingCode) {
        tap(AnalyticsButton.ENTER_CODE)
        open(ConnectAccountRoute.reconnect(code.accountId, ConnectSource.NOW))
    }

    fun closeSignIns() {
        tap(AnalyticsButton.DISMISS_SIGN_IN_AGAIN_BANNER)
        now.banners.closeSignIns(
            state.value.banners.signIns
                .map { it.id },
        )
    }

    fun reviewAgreements() = tap(AnalyticsButton.REVIEW_AGREEMENTS)

    fun shareAgreements() = tracker.track(
        AnalyticsEvent.action(
            AnalyticsAction.SHARE_AGREEMENTS_REQUEST,
            result = null,
            screen,
            mapOf(AnalyticsParameterKey.HAS_ACCOUNT_HOLDER to false.analytics),
        ),
    )

    fun closeAgreements(account: AccountModel) {
        tap(AnalyticsButton.DISMISS_AGREEMENTS_BANNER)
        now.banners.closeAgreements(account.id)
    }

    fun retry() {
        tap(AnalyticsButton.TRY_AGAIN)
        refresh()
    }
}
