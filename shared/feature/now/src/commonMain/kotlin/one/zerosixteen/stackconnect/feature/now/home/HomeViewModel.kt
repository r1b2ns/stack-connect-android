package one.zerosixteen.stackconnect.feature.now.home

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
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.HomeWidgetConfiguration
import one.zerosixteen.stackconnect.core.model.HomeWidgetKind
import one.zerosixteen.stackconnect.core.model.NowWidgetKind
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.navigation.AccountsRoute
import one.zerosixteen.stackconnect.core.navigation.ConnectAccountRoute
import one.zerosixteen.stackconnect.core.navigation.ConnectSource
import one.zerosixteen.stackconnect.core.navigation.accountHomeRoute
import one.zerosixteen.stackconnect.core.now.FirebaseProjectNumbers
import one.zerosixteen.stackconnect.core.now.HomeWidgets
import one.zerosixteen.stackconnect.core.now.NowData
import one.zerosixteen.stackconnect.core.now.NowDestination
import one.zerosixteen.stackconnect.core.now.PipelineRunRow
import one.zerosixteen.stackconnect.core.now.ReleaseEntry
import one.zerosixteen.stackconnect.core.now.Releases
import one.zerosixteen.stackconnect.core.now.ReviewEntry
import one.zerosixteen.stackconnect.core.now.data.HomeWidgetStore
import one.zerosixteen.stackconnect.core.now.data.NowLiveRefresher
import one.zerosixteen.stackconnect.core.now.providers
import one.zerosixteen.stackconnect.core.providers.AccountIssue
import one.zerosixteen.stackconnect.feature.now.CustomizeWidgetsRoute
import one.zerosixteen.stackconnect.feature.now.common.NowScreenDependencies
import one.zerosixteen.stackconnect.feature.now.common.NowScreenViewModel
import kotlin.time.Instant

/** What a widget of "All apps and accounts" shows. */
@Immutable
internal sealed interface HomeWidgetBody {
    data class Releases(val entries: List<ReleaseEntry>) : HomeWidgetBody

    /** @param hasPlayReviews Google Play only gives those of a week, which the widget says */
    data class Reviews(val entries: List<ReviewEntry>, val hasPlayReviews: Boolean) : HomeWidgetBody

    /** @param project `null` while there is none: [chosen] tells whether the user picked one that is gone */
    data class Firebase(val project: FirebaseProjectNumbers?, val chosen: Boolean, val hasAccount: Boolean) : HomeWidgetBody

    data class Pipelines(val runs: List<PipelineRunRow>, val checkedAt: Instant?, val hasAccount: Boolean) : HomeWidgetBody
}

@Immutable
internal data class HomeWidget(val configuration: HomeWidgetConfiguration, val body: HomeWidgetBody)

@Immutable
internal data class HomeAccount(val account: AccountModel, val issue: AccountIssue?)

@Immutable
internal data class HomeState(
    val isLoading: Boolean = true,
    val now: Instant = Instant.DISTANT_PAST,
    val accounts: List<HomeAccount> = emptyList(),
    val widgets: List<HomeWidget> = emptyList(),
    val issues: Map<String, AccountIssue> = emptyMap(),
)

/** "All apps and accounts": every account, and a list of widgets the user puts together. */
internal class HomeViewModel(
    screen: NowScreenDependencies,
    widgets: HomeWidgetStore,
    private val live: NowLiveRefresher,
    tracker: AnalyticsTracker,
) : NowScreenViewModel(screen, tracker, AnalyticsScreen.HOME) {
    val state: StateFlow<HomeState> = combine(screen.repository.snapshots, widgets.widgets) { snapshot, configurations ->
        val data = snapshot.board.data
        HomeState(
            isLoading = false,
            now = data.now,
            accounts = data.accounts.values.map { HomeAccount(it, data.issues[it.id]) },
            widgets = configurations.map { HomeWidget(it, body(it, data)) },
            issues = data.issues,
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, whileShown, HomeState())

    private fun body(widget: HomeWidgetConfiguration, data: NowData): HomeWidgetBody = when (widget.kind) {
        HomeWidgetKind.IN_REVIEW -> {
            HomeWidgetBody.Releases(Releases.inReview(data))
        }

        HomeWidgetKind.AWAITING_RELEASE -> {
            HomeWidgetBody.Releases(Releases.awaitingRelease(data))
        }

        HomeWidgetKind.RECENT_REVIEWS -> {
            val newest = data.reviews.take(HomeWidgets.REVIEWS)
            HomeWidgetBody.Reviews(newest, hasPlayReviews = newest.any { it.provider == ProviderType.GOOGLE_PLAY })
        }

        HomeWidgetKind.FIREBASE_REALTIME, HomeWidgetKind.FIREBASE_ACTIVE_USERS, HomeWidgetKind.FIREBASE_STABILITY -> {
            HomeWidgetBody.Firebase(
                HomeWidgets.firebaseProject(widget, data),
                chosen = widget.firebaseProject != null,
                hasAccount = data.accounts.values.any { it.providerType == ProviderType.FIREBASE },
            )
        }

        HomeWidgetKind.RUNNING_PIPELINES, HomeWidgetKind.UNKNOWN -> {
            HomeWidgetBody.Pipelines(
                HomeWidgets.runningPipelines(data),
                HomeWidgets.pipelinesCheckedAt(data),
                hasAccount = data.accounts.values.any { it.providerType in NowWidgetKind.PIPELINES_HEALTH.providers },
            )
        }
    }

    /** While it is on screen. Until it is cancelled. */
    suspend fun follow() = coroutineScope {
        launch { dependencies.refresher.follow() }
        launch { live.follow() }
        Unit
    }

    fun openAccount(account: AccountModel) {
        accountHomeRoute(account.id, account.providerType)?.let(::open)
    }

    fun manageAccounts() {
        tap(AnalyticsButton.ACCOUNTS)
        open(AccountsRoute())
    }

    fun customize() {
        tap(AnalyticsButton.CUSTOMIZE_WIDGETS)
        open(CustomizeWidgetsRoute)
    }

    fun addAccount() {
        tap(AnalyticsButton.HOME_EMPTY_ADD_ACCOUNT)
        open(ConnectAccountRoute.choose(ConnectSource.HOME))
    }

    fun openItem(button: AnalyticsButton, destination: NowDestination) {
        tap(button)
        open(destination, card = null, state.value.accounts.mapTo(mutableSetOf()) { it.account.id })
    }
}
