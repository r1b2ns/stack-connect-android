package one.zerosixteen.stackconnect.feature.now.list

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.model.NowWidgetKind
import one.zerosixteen.stackconnect.core.now.NowCard
import one.zerosixteen.stackconnect.core.now.NowDestination
import one.zerosixteen.stackconnect.core.now.NowGroup
import one.zerosixteen.stackconnect.core.now.NowRow
import one.zerosixteen.stackconnect.core.now.NowRowReaders
import one.zerosixteen.stackconnect.core.now.analyticsValue
import one.zerosixteen.stackconnect.core.now.data.NowLiveRefresher
import one.zerosixteen.stackconnect.core.now.groupedByAccount
import one.zerosixteen.stackconnect.core.now.section
import one.zerosixteen.stackconnect.feature.now.board.isRunning
import one.zerosixteen.stackconnect.feature.now.common.NowScreenDependencies
import one.zerosixteen.stackconnect.feature.now.common.NowScreenViewModel
import one.zerosixteen.stackconnect.feature.now.common.WidgetContext
import kotlin.time.Instant

/** What the list is about. */
internal sealed interface ListSubject {
    data class Widget(val kind: NowWidgetKind) : ListSubject

    /** The runs of the last day. */
    data object RecentRuns : ListSubject

    /** Whose texts and icon it has. */
    val widgetKind: NowWidgetKind get() = if (this is Widget) kind else NowWidgetKind.PIPELINES_HEALTH

    val analytics: String get() = if (this is Widget) kind.analyticsValue else "pipeline_runs"
}

@Immutable
internal data class WidgetListState(
    val isLoading: Boolean = true,
    val now: Instant = Instant.DISTANT_PAST,
    /** Either cards or rows, by account. */
    val cards: List<NowGroup<NowCard>> = emptyList(),
    val rows: List<NowGroup<NowRow>> = emptyList(),
    val context: WidgetContext = WidgetContext(),
) {
    val isEmpty: Boolean get() = cards.isEmpty() && rows.isEmpty()
    val ticks: Boolean get() = cards.any { group -> group.items.any { it.isRunning } }
}

/** Every item of one widget, in its order. */
internal class WidgetListViewModel(
    val subject: ListSubject,
    screen: NowScreenDependencies,
    private val live: NowLiveRefresher,
    flags: FeatureFlags,
    tracker: AnalyticsTracker,
) : NowScreenViewModel(screen, tracker, AnalyticsScreen.NOW_WIDGET_LIST) {
    val state: StateFlow<WidgetListState> = screen.repository.snapshots
        .map { snapshot ->
            val board = snapshot.board
            val accounts = board.data.accounts
            val section = (subject as? ListSubject.Widget)?.kind?.section
            WidgetListState(
                isLoading = false,
                now = board.data.now,
                cards = section?.let(board.feed::cards).orEmpty().groupedByAccount(accounts) { it.source.accountId },
                rows = when {
                    section != null -> emptyList()
                    subject is ListSubject.Widget -> board.rows(subject.kind)
                    else -> NowRowReaders.recentRuns(board.data)
                }.groupedByAccount(accounts) { it.accountId },
                context = WidgetContext(
                    accounts,
                    board.feed.newCardIds,
                    namesAppleId = flags.isEnabled(FeatureFlag.APPLE_ID_SIGN_IN),
                ),
            )
        }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, whileShown, WidgetListState())

    /** Live runs move here too. Until it is cancelled. */
    suspend fun follow() = live.follow()

    fun openItem(destination: NowDestination, card: NowCard?) {
        action(
            AnalyticsAction.NOW_WIDGET_TAP,
            AnalyticsParameterKey.WIDGET to subject.analytics,
            AnalyticsParameterKey.ELEMENT to if (card == null) "row" else "item",
            AnalyticsParameterKey.DESTINATION to destination.analytics,
        )
        open(destination, card, state.value.context.accounts.keys)
    }
}
