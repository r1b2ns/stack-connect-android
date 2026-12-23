package one.zerosixteen.stackconnect.feature.code.feed

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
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
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodePushDetail
import one.zerosixteen.stackconnect.core.model.CodePushReference
import one.zerosixteen.stackconnect.core.model.CodeRef
import one.zerosixteen.stackconnect.core.model.CodeRefKind
import one.zerosixteen.stackconnect.feature.code.browsing.CommitRow
import one.zerosixteen.stackconnect.feature.code.browsing.reference
import one.zerosixteen.stackconnect.feature.code.browsing.toRow
import one.zerosixteen.stackconnect.feature.code.browsing.with
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.Part
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.RepositoryViewModel
import one.zerosixteen.stackconnect.feature.code.common.shortSha
import one.zerosixteen.stackconnect.feature.code.history.CommitCheckReader
import one.zerosixteen.stackconnect.feature.code.history.CommitChecks
import one.zerosixteen.stackconnect.feature.code.history.HistoryStore

@Immutable
data class PushState(
    val host: CodeHostKind,
    val repositoryPath: String,
    val reference: CodePushReference,
    val detail: Part<CodePushDetail> = Part(),
    val commits: List<CommitRow> = emptyList(),
    /** Its value is `null` when nothing ran for the latest commit. */
    val checks: Part<Checks> = Part(),
    val isRefreshing: Boolean = false,
) {
    @Immutable
    data class Checks(val checks: CommitChecks?)

    /** The commits the event counted: the host may give fewer. */
    val count: Int get() = maxOf(reference.commitCount ?: 0, detail.value?.totalCommits ?: 0, commits.size)

    /** `8db10b9…8992e31`; a new branch has no start. */
    val range: String?
        get() {
            val before = reference.beforeSha ?: return null
            val head = reference.headSha ?: commits.firstOrNull()?.sha ?: return null
            return "${before.shortSha}…${head.shortSha}"
        }
}

/** What one git push brought. */
class PushViewModel(
    target: RepositoryRef,
    private val reference: CodePushReference,
    hosts: CodeHosts,
    private val store: HistoryStore,
    private val checks: CommitCheckReader,
    tracker: AnalyticsTracker,
) : RepositoryViewModel(hosts, tracker, AnalyticsScreen.CODE_PUSH, target) {
    private val current = MutableStateFlow(PushState(host, target.path, reference))
    val state: StateFlow<PushState> = current.asStateFlow()

    init {
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        current.update { it.copy(detail = it.detail.loading(), checks = it.checks.loading()) }
        val detail = ask { history.pushDetail(it, reference) }
        val rows = detail
            .getOrNull()
            ?.commits
            .orEmpty()
            .map { it.toRow() }
        store.remember(target, rows)
        current.update { it.copy(detail = it.detail.with(detail, host), commits = rows.ifEmpty { it.commits }) }
        val head = reference.headSha ?: rows.firstOrNull()?.sha
        coroutineScope {
            launch {
                val checks = head?.let { checks.read(target, it) }
                current.update { it.copy(checks = Part(PushState.Checks(checks), isLoading = false)) }
            }
            if (rows.isNotEmpty()) {
                launch {
                    val branch = CodeRef(reference.branch, CodeRefKind.BRANCH)
                    val statuses = ask { pipelines.commitStatuses(it, rows.map(CommitRow::sha), branch) }.getOrNull()
                    current.update { it.copy(commits = rows.with(statuses)) }
                }
            }
        }
    }

    fun refresh() {
        if (current.value.isRefreshing) return
        current.update { it.copy(isRefreshing = true) }
        viewModelScope.launch {
            load()
            current.update { it.copy(isRefreshing = false) }
            val problem = current.value.detail.problem
            track(AnalyticsAction.REFRESH, if (problem == null) Outcome.Success(Unit) else Outcome.Failure(AppError.Unknown()))
        }
    }

    fun retry() {
        tap(AnalyticsButton.TRY_AGAIN)
        viewModelScope.launch { load() }
    }
}
