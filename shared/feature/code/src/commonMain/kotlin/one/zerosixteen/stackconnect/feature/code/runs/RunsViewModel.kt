package one.zerosixteen.stackconnect.feature.code.runs

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodePipelineStatus
import one.zerosixteen.stackconnect.core.model.CodeRef
import one.zerosixteen.stackconnect.core.model.CodeRefKind
import one.zerosixteen.stackconnect.core.model.CodeRunFilter
import one.zerosixteen.stackconnect.core.model.CodeRunStatusFilter
import one.zerosixteen.stackconnect.core.model.Page
import one.zerosixteen.stackconnect.core.model.isLive
import one.zerosixteen.stackconnect.core.model.pipelineStatus
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostWrite
import one.zerosixteen.stackconnect.core.providers.codehosts.isNamed
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.code_write_toast_queued
import one.zerosixteen.stackconnect.feature.code.browsing.reference
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.Paged
import one.zerosixteen.stackconnect.feature.code.common.Pager
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.RepositoryViewModel
import one.zerosixteen.stackconnect.feature.code.common.Viewers
import one.zerosixteen.stackconnect.feature.code.common.outcome
import one.zerosixteen.stackconnect.feature.code.common.page
import one.zerosixteen.stackconnect.feature.code.diff.change
import one.zerosixteen.stackconnect.feature.code.home.shown
import one.zerosixteen.stackconnect.feature.code.list.host

enum class RunFilter { ALL, FAILED, RUNNING, MINE }

/** What a list of runs is about: all of them, or those of a branch, a tag or a commit. */
@Immutable
data class RunScope(val reference: CodeRef? = null, val commitSha: String? = null) {
    val isWhole: Boolean get() = reference == null && commitSha == null
}

@Immutable
data class RunsState(
    val host: CodeHostKind,
    val scope: RunScope,
    val filter: RunFilter = RunFilter.ALL,
    val list: Paged<CodePipelineRun> = Paged(),
    /** Where a run would start; `null` hides the button. */
    val branch: CodeRef? = null,
    val webUrl: String? = null,
    val isRefreshing: Boolean = false,
)

class RunsViewModel(
    target: RepositoryRef,
    private val scope: RunScope,
    onlyFailed: Boolean,
    hosts: CodeHosts,
    private val store: RunStore,
    private val viewers: Viewers,
    tracker: AnalyticsTracker,
) : RepositoryViewModel(hosts, tracker, AnalyticsScreen.CODE_RUNS, target) {
    private val around = MutableStateFlow(
        RunsState(host, scope, if (onlyFailed) RunFilter.FAILED else RunFilter.ALL, branch = scope.reference),
    )
    private val pager = Pager<CodePipelineRun>(
        viewModelScope,
        target.host,
        CodePipelineRun::id,
        load = ::page,
        onPage = { store.remember(target, it) },
    )
    val state: StateFlow<RunsState> =
        combine(around, pager.state) { around, list -> around.copy(list = list) }.stateIn(viewModelScope, whileShown, around.value)

    init {
        val _ = pager.reload()
        viewModelScope.launch {
            val repository = hosts.repository(target).getOrNull() ?: return@launch
            around.update { state ->
                state.copy(
                    branch = state.branch ?: repository.defaultBranch?.let { CodeRef(it, CodeRefKind.BRANCH) },
                    webUrl = repository.page(gitHub = "actions", gitLab = "pipelines", azure = null),
                )
            }
        }
        viewModelScope.launch { store.changes.filter { (from) -> from == target }.collect { (_, run) -> place(run) } }
    }

    private suspend fun page(cursor: String?): Outcome<Page<CodePipelineRun>> {
        val filter = around.value.filter
        val viewer = if (filter == RunFilter.MINE) viewers.of(accountId) ?: return Outcome.Success(Page(emptyList())) else null
        val status = when (filter) {
            RunFilter.FAILED -> CodeRunStatusFilter.FAILED
            RunFilter.RUNNING -> CodeRunStatusFilter.IN_PROGRESS
            RunFilter.ALL, RunFilter.MINE -> null
        }
        return ask { pipelines.runs(it, CodeRunFilter(scope.reference, status, viewer, scope.commitSha), cursor) }
    }

    private suspend fun belongs(run: CodePipelineRun): Boolean {
        val isInScope = (scope.reference == null || run.branch == scope.reference.name) &&
            (scope.commitSha == null || run.commitSha == scope.commitSha)
        return isInScope && when (around.value.filter) {
            RunFilter.ALL -> true
            RunFilter.FAILED -> run.pipelineStatus == CodePipelineStatus.FAILED
            RunFilter.RUNNING -> run.isLive
            RunFilter.MINE -> run.author?.let { viewers.of(accountId)?.isNamed(it) } == true
        }
    }

    /** A run that changed on its own screen, or one that was just started and the host may not list yet. */
    private suspend fun place(run: CodePipelineRun) {
        val belongs = belongs(run)
        pager.change { runs ->
            when {
                !belongs -> runs.filterNot { it.id == run.id }

                runs.any { it.id == run.id } -> runs.map { if (it.id == run.id) run else it }

                run.isNewerThan(runs.firstOrNull()) -> listOf(run) + runs

                // An old one that was opened from elsewhere: its page of the list is not read yet.
                else -> runs
            }
        }
    }

    private fun CodePipelineRun.isNewerThan(first: CodePipelineRun?): Boolean {
        val mine = startedAt ?: return isLive
        val theirs = first?.startedAt ?: return true
        return mine >= theirs
    }

    fun setFilter(filter: RunFilter) {
        if (filter == around.value.filter) return
        val kind = filter.name
            .lowercase()
            .analytics
        tap(AnalyticsButton.RUN_FILTER, details = mapOf(AnalyticsParameterKey.KIND to kind))
        around.update { it.copy(filter = filter) }
        val _ = pager.reload(clears = true)
    }

    fun loadMore() {
        if (pager.state.value.isLoadingMore) return
        tap(AnalyticsButton.LOAD_MORE)
        pager.more()
    }

    /** Each time the screen shows again. Nothing says so: the list only gets newer. */
    fun shown() = pager.renew()

    fun refresh() {
        if (around.value.isRefreshing) return
        around.update { it.copy(isRefreshing = true) }
        viewModelScope.launch {
            pager.reload().join()
            around.update { it.copy(isRefreshing = false) }
            track(
                AnalyticsAction.REFRESH,
                pager.state.value.problem
                    .outcome(),
            )
        }
    }

    fun retry() {
        tap(AnalyticsButton.TRY_AGAIN)
        val _ = pager.reload()
    }

    /** Opens the form, or says at once which permission is missing. */
    fun askToRun(open: () -> Unit) {
        tap(AnalyticsButton.RUN_WORKFLOW)
        ifAllowed(CodeHostWrite.PIPELINES, open)
    }

    /** @param run `null` when the host did not name it: it was started all the same. */
    fun started(run: CodePipelineRun?, workflow: String) {
        tell(UiText.of(Res.string.code_write_toast_queued, run?.labelText ?: UiText.Plain(workflow)))
        viewModelScope.launch {
            pager.reload().join()
            run?.let { store.changed(target, it) }
        }
    }
}
