package one.zerosixteen.stackconnect.feature.code.history

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.map
import one.zerosixteen.stackconnect.core.model.CodeCommitDetail
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodePipelineStatus
import one.zerosixteen.stackconnect.core.model.CodePullRequestDetail
import one.zerosixteen.stackconnect.core.model.CodeRunFilter
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.model.pipelineStatus
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostRules
import one.zerosixteen.stackconnect.feature.code.browsing.CommitRow
import one.zerosixteen.stackconnect.feature.code.browsing.with
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.Part
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.RepositoryViewModel

@Immutable
data class CommitState(
    val host: CodeHostKind,
    val sha: String,
    /** What the list knew, until the commit is read. */
    val row: CommitRow? = null,
    val detail: Part<CodeCommitDetail> = Part(),
    /** `null` hides the card: nothing ran, or it is not known. */
    val checks: CommitChecks? = null,
    val isRefreshing: Boolean = false,
) {
    val branch: String? get() = checks?.runs?.firstNotNullOfOrNull { it.branch }
    val webUrl: String? get() = detail.value?.commit?.webUrl ?: row?.webUrl
}

/** What ran for a commit. [runs] has the last one of each workflow; without any only the status is known. */
@Immutable
data class CommitChecks(val status: CodePipelineStatus, val runs: List<CodePipelineRun> = emptyList())

/** Reads what ran for a commit, at best: what is not known is not shown. */
class CommitCheckReader(private val hosts: CodeHosts, private val rules: CodeHostRules) {
    suspend fun read(target: RepositoryRef, sha: String): CommitChecks? {
        val runs = hosts
            .ask(target) { pipelines.runs(it, CodeRunFilter(commitSha = sha)) }
            .getOrNull()
            ?.items
            .orEmpty()
        return of(target, sha, runs)
    }

    /** Azure DevOps runs the checks of a pull request on a merge of it, not on its last commit. */
    suspend fun read(target: RepositoryRef, pull: CodePullRequestDetail): CommitChecks? {
        val runs = hosts.ask(target) { pullRequests.checks(it, pull) }.getOrNull().orEmpty()
        return if (runs.isEmpty() && pull.headSha == null) null else of(target, pull.headSha.orEmpty(), runs)
    }

    private suspend fun of(target: RepositoryRef, sha: String, runs: List<CodePipelineRun>): CommitChecks? {
        val latest = runs.sortedByDescending { it.startedAt }.distinctBy { it.workflowId ?: it.name ?: it.id }
        return if (latest.isEmpty()) {
            hosts
                .ask(target) { pipelines.commitStatuses(it, listOf(sha)) }
                .getOrNull()
                ?.get(sha)
                ?.let { CommitChecks(it) }
        } else {
            rules.combinedStatus(latest.map { it.pipelineStatus })?.let { CommitChecks(it, latest) }
        }
    }
}

/** One commit: its message, what ran for it and the files it changed. */
class CommitViewModel(
    target: RepositoryRef,
    private val sha: String,
    hosts: CodeHosts,
    private val store: HistoryStore,
    private val checks: CommitCheckReader,
    tracker: AnalyticsTracker,
) : RepositoryViewModel(hosts, tracker, AnalyticsScreen.CODE_COMMIT_DETAIL, target) {
    private val current = MutableStateFlow(CommitState(host, sha, store.row(target, sha)))
    val state: StateFlow<CommitState> = current.asStateFlow()

    init {
        viewModelScope.launch { load(isFresh = false) }
    }

    private suspend fun load(isFresh: Boolean) = coroutineScope {
        current.update { it.copy(detail = it.detail.loading()) }
        launch {
            val detail = store.detail(target, sha, isFresh)
            current.update { it.copy(detail = it.detail.with(detail, host)) }
        }
        launch { loadChecks() }
    }

    private suspend fun loadChecks() {
        val checks = checks.read(target, sha)
        current.update { it.copy(checks = checks) }
    }

    fun refresh() {
        if (current.value.isRefreshing) return
        current.update { it.copy(isRefreshing = true) }
        viewModelScope.launch {
            load(isFresh = true)
            current.update { it.copy(isRefreshing = false) }
            val problem = current.value.detail.problem
            track(AnalyticsAction.REFRESH, if (problem == null) Outcome.Success(Unit) else Outcome.Failure(AppError.Unknown()))
        }
    }

    fun retry() {
        tap(AnalyticsButton.TRY_AGAIN)
        viewModelScope.launch { load(isFresh = true) }
    }
}
