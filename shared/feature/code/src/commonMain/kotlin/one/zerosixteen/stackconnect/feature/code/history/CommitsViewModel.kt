package one.zerosixteen.stackconnect.feature.code.history

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.map
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeRef
import one.zerosixteen.stackconnect.core.model.Page
import one.zerosixteen.stackconnect.feature.code.browsing.CommitRow
import one.zerosixteen.stackconnect.feature.code.browsing.reference
import one.zerosixteen.stackconnect.feature.code.browsing.toRow
import one.zerosixteen.stackconnect.feature.code.browsing.with
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.Paged
import one.zerosixteen.stackconnect.feature.code.common.Pager
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.RepositoryViewModel
import one.zerosixteen.stackconnect.feature.code.diff.change
import kotlin.time.Duration.Companion.days

@Immutable
data class CommitsState(
    val host: CodeHostKind,
    val reference: CodeRef,
    val commits: Paged<CommitRow> = Paged(),
    val days: List<CommitDay> = emptyList(),
    val isRefreshing: Boolean = false,
)

/** The history of a branch or a tag. */
class CommitsViewModel(
    target: RepositoryRef,
    private val reference: CodeRef,
    hosts: CodeHosts,
    private val store: HistoryStore,
    tracker: AnalyticsTracker,
) : RepositoryViewModel(hosts, tracker, AnalyticsScreen.CODE_COMMITS, target) {
    private val refreshing = MutableStateFlow(false)
    private val pager = Pager(
        viewModelScope,
        host,
        CommitRow::sha,
        load = { cursor ->
            ask { history.commits(it, reference, cursor) }.map { page -> Page(page.items.map { it.toRow() }, page.nextPageToken) }
        },
        onPage = { page ->
            store.remember(target, page)
            // Best effort: without an answer the places stay empty.
            val statuses = ask { pipelines.commitStatuses(it, page.map(CommitRow::sha), reference) }.getOrNull()
            val known = page.with(statuses).associateBy(CommitRow::sha)
            change { rows -> rows.map { known[it.sha] ?: it } }
        },
    )

    val state: StateFlow<CommitsState> = combine(pager.state, refreshing) { commits, isRefreshing ->
        CommitsState(host, reference, commits, commits.items.orEmpty().byDay(), isRefreshing)
    }.stateIn(viewModelScope, whileShown, CommitsState(host, reference))

    init {
        val _ = pager.reload()
    }

    fun refresh() {
        if (refreshing.value) return
        refreshing.value = true
        viewModelScope.launch {
            pager.reload().join()
            refreshing.value = false
            val problem = pager.state.value.problem
            track(AnalyticsAction.REFRESH, if (problem == null) Outcome.Success(Unit) else Outcome.Failure(AppError.Unknown()))
        }
    }

    fun retry() {
        tap(AnalyticsButton.TRY_AGAIN)
        val _ = pager.reload()
    }

    fun loadMore() {
        if (pager.state.value.isLoadingMore) return
        tap(AnalyticsButton.LOAD_MORE)
        pager.more()
    }
}
