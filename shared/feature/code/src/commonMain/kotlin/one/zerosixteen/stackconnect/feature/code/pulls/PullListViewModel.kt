package one.zerosixteen.stackconnect.feature.code.pulls

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.coroutineScope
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
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeHostUser
import one.zerosixteen.stackconnect.core.model.CodePipelineStatus
import one.zerosixteen.stackconnect.core.model.CodePullRequest
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeReviewSummary
import one.zerosixteen.stackconnect.core.providers.codehosts.awaitsReviewFrom
import one.zerosixteen.stackconnect.core.providers.codehosts.isNamed
import one.zerosixteen.stackconnect.core.sync.data.CodePullRequestKey
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.Part
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.RepositoryViewModel
import one.zerosixteen.stackconnect.feature.code.common.Viewers
import one.zerosixteen.stackconnect.feature.code.common.outcome
import one.zerosixteen.stackconnect.feature.code.common.page

enum class PullFilter(val key: String) { ALL("all"), TO_REVIEW("to_review"), MINE("mine"), CLOSED("closed") }

@Immutable
data class PullRow(
    val pull: CodePullRequest,
    /** `null` when it is not known. */
    val review: CodeReviewSummary? = null,
    val awaitsViewer: Boolean = false,
    /** Its last commit was looked up: without a [status] nothing ran for it. */
    val isStatusKnown: Boolean = false,
    val status: CodePipelineStatus? = null,
)

@Immutable
data class PullListState(
    val host: CodeHostKind,
    val open: Part<List<PullRow>> = Part(),
    /** `null` until it was read, or when it could not be. */
    val closed: List<PullRow>? = null,
    val viewer: CodeHostUser? = null,
    /** The host told who was asked to review. */
    val knowsReviewers: Boolean = false,
    val chosenFilter: PullFilter = PullFilter.ALL,
    val webUrl: String? = null,
    val isRefreshing: Boolean = false,
) {
    val filters: List<PullFilter>
        get() = listOfNotNull(
            PullFilter.ALL,
            PullFilter.TO_REVIEW.takeIf { viewer != null && knowsReviewers },
            PullFilter.MINE.takeIf { viewer != null },
            PullFilter.CLOSED.takeIf { closed != null },
        )
    val filter: PullFilter get() = chosenFilter.takeIf { it in filters } ?: PullFilter.ALL
    val toReviewCount: Int get() = open.value.orEmpty().count { it.awaitsViewer }
    val rows: List<PullRow>
        get() = open.value.orEmpty().let { rows ->
            when (filter) {
                PullFilter.ALL -> rows
                PullFilter.TO_REVIEW -> rows.filter { it.awaitsViewer }
                PullFilter.MINE -> rows.filter { row -> row.pull.author?.let { viewer?.isNamed(it) } == true }
                PullFilter.CLOSED -> closed.orEmpty()
            }
        }
}

/** The pull requests of a repository. Only the open ones are waited for: the rest comes when it can. */
class PullListViewModel(
    target: RepositoryRef,
    hosts: CodeHosts,
    private val store: PullRequestStore,
    private val viewers: Viewers,
    tracker: AnalyticsTracker,
) : RepositoryViewModel(hosts, tracker, AnalyticsScreen.CODE_PULL_REQUESTS, target) {
    private data class Read(
        val open: Part<List<CodePullRequest>> = Part(),
        val closed: List<CodePullRequest>? = null,
        val reviews: Map<Int, CodeReviewSummary> = emptyMap(),
        val lookedUp: Set<String> = emptySet(),
        val statuses: Map<String, CodePipelineStatus> = emptyMap(),
        val viewer: CodeHostUser? = null,
        val filter: PullFilter = PullFilter.ALL,
        val webUrl: String? = null,
        val isRefreshing: Boolean = false,
    )

    private val read = MutableStateFlow(Read())
    val state: StateFlow<PullListState> = combine(read, store.merges) { read, merges -> read.toState(merges) }
        .stateIn(viewModelScope, whileShown, PullListState(host))

    init {
        viewModelScope.launch { load() }
    }

    private fun Read.toState(merges: Map<CodePullRequestKey, CodePullRequest>): PullListState {
        val merged = merges
            .filterKeys {
                it.accountId == target.accountId && it.repositoryId == target.id
            }.values
            .sortedByDescending { it.closedAt }
        val gone = merged.map { it.number }.toSet()
        return PullListState(
            host,
            Part(open.value?.filter { it.number !in gone }?.map { row(it) }, open.isLoading, open.problem),
            closed?.let { old -> (merged + old.filter { it.number !in gone }).map { PullRow(it) } },
            viewer,
            reviews.isNotEmpty() || open.value.orEmpty().any { !it.requestedReviewers.isNullOrEmpty() },
            filter,
            webUrl,
            isRefreshing,
        )
    }

    private fun Read.row(pull: CodePullRequest): PullRow {
        val review = reviews[pull.number]
        val sha = pull.headSha
        return PullRow(
            pull,
            review,
            // Once the reviews are read they know more than the request: the person may have voted already.
            awaitsViewer = review?.awaitsViewer ?: viewer?.let(pull::awaitsReviewFrom) ?: false,
            isStatusKnown = sha != null && sha in lookedUp,
            status = sha?.let(statuses::get),
        )
    }

    private suspend fun load() {
        read.update { it.copy(open = it.open.loading()) }
        val open = ask { repository ->
            read.update { it.copy(webUrl = repository.pullsUrl) }
            pullRequests.open(repository)
        }
        open.getOrNull()?.let { store.remember(target, it) }
        read.update { it.copy(open = it.open.with(open, host)) }
        val pulls = open.getOrNull() ?: return
        coroutineScope {
            launch {
                val closed = ask { pullRequests.recentlyClosed(it) }.getOrNull() ?: return@launch
                store.remember(target, closed)
                read.update { it.copy(closed = closed) }
            }
            launch {
                val viewer = viewers.of(accountId)
                read.update { it.copy(viewer = viewer) }
                val reviews = ask { pullRequests.reviewSummaries(it, pulls, viewer) }.getOrNull() ?: return@launch
                read.update { it.copy(reviews = reviews.associateBy(CodeReviewSummary::pullRequestNumber)) }
            }
            launch {
                val commits = pulls.mapNotNull(CodePullRequest::headSha).distinct().take(MAX_STATUSES)
                if (commits.isEmpty()) return@launch
                val statuses = ask { pipelines.commitStatuses(it, commits) }.getOrNull() ?: return@launch
                read.update { it.copy(lookedUp = commits.toSet(), statuses = statuses) }
            }
        }
    }

    fun setFilter(filter: PullFilter) {
        tap(AnalyticsButton.PULL_REQUEST_FILTER, details = mapOf(AnalyticsParameterKey.KIND to filter.key.analytics))
        read.update { it.copy(filter = filter) }
    }

    fun refresh() {
        if (read.value.isRefreshing) return
        read.update { it.copy(isRefreshing = true) }
        viewModelScope.launch {
            load()
            read.update { it.copy(isRefreshing = false) }
            track(
                AnalyticsAction.REFRESH,
                read.value.open.problem
                    .outcome(),
            )
        }
    }

    fun retry() {
        tap(AnalyticsButton.TRY_AGAIN)
        viewModelScope.launch { load() }
    }

    private companion object {
        const val MAX_STATUSES = 10
    }
}

private val CodeRepository.pullsUrl: String?
    get() = page(gitHub = "pulls", gitLab = "merge_requests", azure = "pullrequests")
