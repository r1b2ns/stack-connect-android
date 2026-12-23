package one.zerosixteen.stackconnect.feature.code.review

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.model.CodeFileChange
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodePullRequestDetail
import one.zerosixteen.stackconnect.core.model.CodePullRequestState
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.Paged
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.RepositoryViewModel
import one.zerosixteen.stackconnect.feature.code.common.outcome
import one.zerosixteen.stackconnect.feature.code.pulls.PullDependencies
import one.zerosixteen.stackconnect.feature.code.pulls.PullRequestData

@Immutable
data class PullFileRow(val file: CodeFileChange, val comments: Int = 0, val pending: Int = 0, val isViewed: Boolean = false)

@Immutable
data class PullFilesState(
    val host: CodeHostKind,
    val number: Int,
    val files: Paged<PullFileRow> = Paged(),
    val pendingCount: Int = 0,
    /** A review can be sent. */
    val isOpen: Boolean = false,
    /** Of all the pull request, also of the pages that were not read. */
    val total: Int? = null,
    val isRefreshing: Boolean = false,
) {
    val viewedCount: Int get() = files.items.orEmpty().count { it.isViewed }
}

/** What a pull request changes, and which files the user already looked at. */
class PullFilesViewModel(
    target: RepositoryRef,
    val number: Int,
    hosts: CodeHosts,
    private val dependencies: PullDependencies,
    tracker: AnalyticsTracker,
) : RepositoryViewModel(hosts, tracker, AnalyticsScreen.CODE_PULL_REQUEST_FILES, target) {
    private val pull = dependencies.store.of(target, number)
    private val refreshing = MutableStateFlow(false)
    val state: StateFlow<PullFilesState> = combine(
        combine(pull.files, pull.detail, pull.threads, ::Triple),
        dependencies.viewed(pull),
        dependencies.reviews.observeDraft(pull.key),
        refreshing,
    ) { (files, detail, threads), viewed, draft, isRefreshing ->
        val comments = threads.value.orEmpty().groupBy { it.position?.path }.mapValues { (_, threads) ->
            threads.sumOf { it.comments.size }
        }
        val pending = draft.comments.groupingBy { it.position.path }.eachCount()
        PullFilesState(
            host,
            number,
            files.map { PullFileRow(it, comments[it.path] ?: 0, pending[it.path] ?: 0, it.path in viewed) },
            draft.comments.size,
            detail.value?.isOpen == true,
            detail.value?.changedFilesCount,
            isRefreshing,
        )
    }.stateIn(viewModelScope, whileShown, PullFilesState(host, number))

    init {
        viewModelScope.launch { pull.openFiles() }
        viewModelScope.launch { if (pull.threads.value.value == null) pull.readThreads() }
    }

    fun setViewed(file: CodeFileChange, isViewed: Boolean) {
        tap(AnalyticsButton.FILE_VIEWED, details = mapOf(AnalyticsParameterKey.VIEWED to isViewed.analytics))
        viewModelScope.launch { val _ = dependencies.setViewed(pull, file.path, isViewed) }
    }

    fun loadMore() = pull.moreFiles()

    fun refresh() {
        if (refreshing.value) return
        refreshing.value = true
        viewModelScope.launch {
            val _ = pull.readDetail()
            pull.openFiles(isFresh = true)
            val _ = pull.readThreads()
            refreshing.value = false
            track(
                AnalyticsAction.REFRESH,
                pull.files.value.problem
                    .outcome(),
            )
        }
    }

    fun retry() {
        tap(AnalyticsButton.TRY_AGAIN)
        viewModelScope.launch { pull.openFiles(isFresh = true) }
    }
}

internal val CodePullRequestDetail.isOpen: Boolean get() = state == CodePullRequestState.OPEN || state == CodePullRequestState.DRAFT

private fun Paged<CodeFileChange>.map(row: (CodeFileChange) -> PullFileRow) =
    Paged(items?.map(row), isLoading, problem, isLoadingMore, moreProblem, hasMore)

/** The marks belong to the last commit: after a push the user looks again. */
internal fun PullDependencies.viewed(pull: PullRequestData): Flow<Set<String>> = channelFlow {
    pull.detail.map { it.value?.headSha }.distinctUntilChanged().collectLatest { head ->
        reviews.observeViewed(pull.key, head).collect { send(it) }
    }
}

internal suspend fun PullDependencies.setViewed(pull: PullRequestData, path: String, isViewed: Boolean) =
    reviews.setViewed(pull.key, pull.detail().getOrNull()?.headSha, path, isViewed)
