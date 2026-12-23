package one.zerosixteen.stackconnect.feature.now.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.layout.layout
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.analyticsKind
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.analytics.generated.SyncTrigger
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.FeatureViewModel
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Connectivity
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.model.NowWidgetKind
import one.zerosixteen.stackconnect.core.model.NowWidgetTarget
import one.zerosixteen.stackconnect.core.navigation.AccountsRoute
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.Route
import one.zerosixteen.stackconnect.core.now.NowAccount
import one.zerosixteen.stackconnect.core.now.NowCard
import one.zerosixteen.stackconnect.core.now.NowDestination
import one.zerosixteen.stackconnect.core.now.analyticsValue
import one.zerosixteen.stackconnect.core.now.data.FirebaseNumbersRepository
import one.zerosixteen.stackconnect.core.now.data.HomeWidgetStore
import one.zerosixteen.stackconnect.core.now.data.NowLayoutStore
import one.zerosixteen.stackconnect.core.now.data.NowReadStates
import one.zerosixteen.stackconnect.core.now.data.NowRepository
import one.zerosixteen.stackconnect.core.now.data.ServiceSnapshotRefresher
import one.zerosixteen.stackconnect.core.now.section
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.now_card_dismissed
import one.zerosixteen.stackconnect.core.resources.now_card_undo
import one.zerosixteen.stackconnect.core.resources.now_missing_account_message
import one.zerosixteen.stackconnect.core.resources.now_missing_account_open_accounts
import one.zerosixteen.stackconnect.core.resources.now_missing_account_title
import one.zerosixteen.stackconnect.core.resources.ok
import one.zerosixteen.stackconnect.core.sync.SyncMode
import one.zerosixteen.stackconnect.core.sync.SyncRequest
import one.zerosixteen.stackconnect.core.sync.SyncService
import one.zerosixteen.stackconnect.feature.now.home.HomeScreen
import one.zerosixteen.stackconnect.feature.now.homescreen.HomeScreen
import one.zerosixteen.stackconnect.feature.now.route
import org.jetbrains.compose.resources.stringResource

/** What the screens that show items of Now do the same way: open them, dismiss them and read everything again. */
internal abstract class NowScreenViewModel(
    protected val dependencies: NowScreenDependencies,
    tracker: AnalyticsTracker,
    screen: AnalyticsScreen,
) : FeatureViewModel(tracker, screen) {
    private val opened = Channel<Route>(Channel.BUFFERED)
    private val lost = MutableStateFlow(false)
    private val refreshing = MutableStateFlow(false)

    /** Where to go now. */
    val routes: Flow<Route> = opened.receiveAsFlow()

    /** The account of the item the user tapped is not in the app any more. */
    val isAccountMissing: StateFlow<Boolean> = lost.asStateFlow()

    /** The user asked for it. A sync that started on its own does not count. */
    val isRefreshing: StateFlow<Boolean> = refreshing.asStateFlow()

    fun closeMissingAccount() {
        lost.value = false
    }

    protected fun open(route: Route) {
        val _ = opened.trySend(route)
    }

    /** @param accountIds the accounts the app has */
    protected fun open(destination: NowDestination, card: NowCard?, accountIds: Set<String>) {
        if (card != null) {
            // Also when nothing opens: the user saw it.
            viewModelScope.launch { dependencies.readStates.markSeen(card.id) }
            action(
                AnalyticsAction.TODAY_CARD_OPENED,
                AnalyticsParameterKey.KIND to card.content.analyticsKind,
                AnalyticsParameterKey.SECTION to card.section.analyticsValue,
                AnalyticsParameterKey.PROVIDER to card.source.provider.raw,
            )
        }
        val accountId = destination.accountId
        if (accountId != null && accountId !in accountIds) {
            lost.value = true
        } else {
            destination.route()?.let(::open)
        }
    }

    fun dismiss(card: NowCard, method: DismissMethod) {
        viewModelScope.launch { dependencies.readStates.dismiss(card.id) }
        action(
            AnalyticsAction.NOW_CARD_DISMISSED,
            AnalyticsParameterKey.WIDGET to card.section.kind.analyticsValue,
            AnalyticsParameterKey.KIND to card.content.analyticsKind,
            AnalyticsParameterKey.PROVIDER to card.source.provider.raw,
            AnalyticsParameterKey.METHOD to method.value,
        )
        offer(UiText.of(Res.string.now_card_dismissed), UiText.of(Res.string.now_card_undo)) {
            viewModelScope.launch { dependencies.readStates.restore(card.id) }
        }
    }

    /** Syncs every account, then reads what the widgets add to it. A second one while it runs does nothing. */
    fun refresh() {
        if (!refreshing.compareAndSet(expect = false, update = true)) return
        viewModelScope.launch {
            try {
                dependencies.sync.sync(SyncRequest(SyncMode.FULL, SyncTrigger.MANUAL, screen)).join()
                dependencies.refresher.refreshStale()
                val accounts = dependencies.repository.snapshots
                    .first()
                    .board.feed.accounts
                val hasFailed = dependencies.sync.state.value.lastRun
                    ?.error != null || accounts.any { it.state == NowAccount.State.FAILED }
                track(AnalyticsAction.REFRESH, if (hasFailed) Outcome.Failure(AppError.Unknown()) else Outcome.Success(Unit))
            } finally {
                refreshing.value = false
            }
        }
    }

    protected fun action(action: AnalyticsAction, vararg details: Pair<String, String>) =
        tracker.track(AnalyticsEvent.action(action, result = null, screen, details.associate { it.first to it.second.analytics }))
}

/** For analytics: how a card was dismissed. */
internal enum class DismissMethod(val value: String) { SWIPE("swipe"), MENU("context_menu") }

internal class NowScreenDependencies(
    val repository: NowRepository,
    val readStates: NowReadStates,
    val sync: SyncService,
    val refresher: WidgetRefresher,
)

/** Reads what the board shows and the sync does not: the summaries of the services and the numbers of Firebase. */
internal class WidgetRefresher(
    private val snapshots: ServiceSnapshotRefresher,
    private val numbers: FirebaseNumbersRepository,
    layouts: NowLayoutStore,
    home: HomeWidgetStore,
    homeScreen: HomeScreen?,
    private val connectivity: Connectivity,
) {
    /** The projects that a widget follows come first, and only their numbers are read. */
    private val pinned: Flow<Pinned> = combine(
        layouts.layout,
        home.widgets,
        homeScreen?.followedProjects ?: flowOf(emptySet()),
    ) { layout, widgets, onHomeScreen ->
        val now = layout.widgets.filter { it.target is NowWidgetTarget.FirebaseProject }
        val targets = now.groupBy({ it.kind }, { it.target as NowWidgetTarget.FirebaseProject })
        val ofHome = widgets.mapNotNull { it.firebaseProject }.map { NowWidgetTarget.FirebaseProject(it.accountId, it.projectId) }
        Pinned(
            config = targets[NowWidgetKind.REMOTE_CONFIG].orEmpty().toSet(),
            numbers = (targets.filterKeys { it != NowWidgetKind.REMOTE_CONFIG }.values.flatten() + ofHome + onHomeScreen).toSet(),
        )
    }.distinctUntilChanged()

    private data class Pinned(val config: Set<NowWidgetTarget.FirebaseProject>, val numbers: Set<NowWidgetTarget.FirebaseProject>)

    suspend fun refreshStale() = refresh(pinned.first())

    /** Now, and again when a widget starts to follow another project or the connection is back. Until it is cancelled. */
    suspend fun follow() = combine(pinned, connectivity.isOnline) { pinned, isOnline -> pinned.takeIf { isOnline } }
        .distinctUntilChanged()
        .collectLatest { if (it != null) refresh(it) }

    private suspend fun refresh(pinned: Pinned) = coroutineScope {
        launch { snapshots.refreshStale(pinned.config) }
        launch { numbers.refreshStale(pinned.numbers) }
        Unit
    }
}

/** The effects and the dialogs every one of these screens has. */
@Composable
internal fun NowScreenScope(
    viewModel: NowScreenViewModel,
    navigator: Navigator,
    snackbar: StackSnackbarState,
    content: @Composable () -> Unit,
) = FeatureScreen(viewModel, snackbar) {
    val isMissing by viewModel.isAccountMissing.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel, navigator) { viewModel.routes.collect(navigator::open) }
    content()
    if (isMissing) {
        StackConfirmDialog(
            title = stringResource(Res.string.now_missing_account_title),
            message = stringResource(Res.string.now_missing_account_message),
            confirmText = stringResource(Res.string.now_missing_account_open_accounts),
            onConfirm = {
                viewModel.tap(AnalyticsButton.ACCOUNTS)
                viewModel.closeMissingAccount()
                navigator.open(AccountsRoute())
            },
            onDismiss = viewModel::closeMissingAccount,
            dismissText = stringResource(Res.string.ok),
        )
    }
}
