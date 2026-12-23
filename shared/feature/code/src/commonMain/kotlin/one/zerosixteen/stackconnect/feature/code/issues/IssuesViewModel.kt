package one.zerosixteen.stackconnect.feature.code.issues

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.viewModelScope
import io.ktor.util.toMap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeIssue
import one.zerosixteen.stackconnect.core.model.CodeIssueFilter
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostRules
import one.zerosixteen.stackconnect.core.providers.codehosts.issueFilters
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.Paged
import one.zerosixteen.stackconnect.feature.code.common.Pager
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.RepositoryViewModel
import one.zerosixteen.stackconnect.feature.code.common.Viewers
import one.zerosixteen.stackconnect.feature.code.common.outcome
import one.zerosixteen.stackconnect.feature.code.common.page
import one.zerosixteen.stackconnect.feature.code.diff.change
import one.zerosixteen.stackconnect.feature.code.list.host

@Immutable
data class IssuesState(
    val host: CodeHostKind,
    val filters: List<CodeIssueFilter>,
    val filter: CodeIssueFilter,
    val lists: Map<CodeIssueFilter, Paged<CodeIssue>> = emptyMap(),
    val webUrl: String? = null,
    val isRefreshing: Boolean = false,
) {
    val list: Paged<CodeIssue> get() = lists[filter] ?: Paged()
}

/** The issues of a repository. Every chip has its own list, so that all of them can say how many they hold. */
class IssuesViewModel(
    target: RepositoryRef,
    hosts: CodeHosts,
    private val store: IssueStore,
    private val viewers: Viewers,
    private val rules: CodeHostRules,
    tracker: AnalyticsTracker,
) : RepositoryViewModel(hosts, tracker, AnalyticsScreen.CODE_ISSUES, target) {
    private data class Choice(val filter: CodeIssueFilter, val webUrl: String? = null, val isRefreshing: Boolean = false)

    private val filters = target.host.issueFilters.ifEmpty { listOf(CodeIssueFilter.OPEN) }
    private val pagers = filters.associateWith { filter ->
        Pager<CodeIssue>(
            viewModelScope,
            target.host,
            CodeIssue::number,
            load = { cursor -> ask { repository -> issues.list(repository, filter, viewers.of(accountId), cursor) } },
            onPage = { store.remember(target, it) },
        )
    }
    private val choice = MutableStateFlow(Choice(filters.first()))
    val state: StateFlow<IssuesState> = combine(choice, combine(pagers.values.map { it.state }) { it.toList() }) { choice, lists ->
        IssuesState(host, filters, choice.filter, filters.zip(lists).toMap(), choice.webUrl, choice.isRefreshing)
    }.stateIn(viewModelScope, whileShown, IssuesState(host, filters, filters.first()))

    init {
        pagers.values.forEach { val _ = it.reload() }
        viewModelScope.launch {
            val url = hosts.repository(target).getOrNull()?.page(gitHub = "issues", gitLab = "issues", azure = null)
            choice.update { it.copy(webUrl = url) }
        }
        viewModelScope.launch { store.changes.filter { (from) -> from == target }.collect { (_, issue) -> place(issue) } }
    }

    /** A changed issue moves between the lists without asking the host again. */
    private suspend fun place(issue: CodeIssue) {
        val viewer = viewers.of(accountId)
        for ((filter, pager) in pagers) {
            val belongs = rules.issueMatches(issue, filter, viewer)
            pager.change { rows ->
                when {
                    !belongs -> rows.filterNot { it.number == issue.number }
                    rows.any { it.number == issue.number } -> rows.map { if (it.number == issue.number) issue else it }
                    else -> listOf(issue) + rows
                }
            }
        }
    }

    fun setFilter(filter: CodeIssueFilter) = choice.update { it.copy(filter = filter) }

    fun loadMore() {
        val pager = pagers.getValue(choice.value.filter)
        if (pager.state.value.isLoadingMore) return
        tap(AnalyticsButton.LOAD_MORE)
        pager.more()
    }

    fun refresh() {
        if (choice.value.isRefreshing) return
        choice.update { it.copy(isRefreshing = true) }
        viewModelScope.launch {
            pagers.values.map { it.reload() }.joinAll()
            choice.update { it.copy(isRefreshing = false) }
            val problem = pagers
                .getValue(choice.value.filter)
                .state.value.problem
            track(AnalyticsAction.REFRESH, problem.outcome())
        }
    }

    fun retry() {
        tap(AnalyticsButton.TRY_AGAIN)
        val failed = pagers.values.filter { it.state.value.problem != null }
        failed.forEach { val _ = it.reload() }
    }
}
