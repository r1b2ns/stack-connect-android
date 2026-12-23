package one.zerosixteen.stackconnect.feature.code.pulls

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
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
import one.zerosixteen.stackconnect.core.model.CodePullRequest
import one.zerosixteen.stackconnect.core.model.CodePullRequestClosure
import one.zerosixteen.stackconnect.core.model.CodePullRequestDetail
import one.zerosixteen.stackconnect.core.model.CodePullRequestState
import one.zerosixteen.stackconnect.core.model.CodeReviewComment
import one.zerosixteen.stackconnect.core.model.CodeReviewThread
import one.zerosixteen.stackconnect.core.model.CodeReviewThreadKind
import one.zerosixteen.stackconnect.core.model.CodeReviewer
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostErrors.Operation
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostWrite
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.code_review_toast_sent
import one.zerosixteen.stackconnect.core.sync.data.CodeReviewRepository
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.Part
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.RepositoryViewModel
import one.zerosixteen.stackconnect.feature.code.common.Viewers
import one.zerosixteen.stackconnect.feature.code.common.outcome
import one.zerosixteen.stackconnect.feature.code.history.CommitCheckReader
import one.zerosixteen.stackconnect.feature.code.history.CommitChecks
import kotlin.time.Instant

@Immutable
data class PullDetailState(
    val host: CodeHostKind,
    val number: Int,
    /** What the list knew, until it is read. */
    val row: CodePullRequest? = null,
    val detail: Part<CodePullRequestDetail> = Part(),
    /** `null` hides the section. */
    val reviewers: List<CodeReviewer>? = null,
    /** `null` hides the card: nothing ran, or it is not known. */
    val checks: CommitChecks? = null,
    val conversation: Part<List<ConversationItem>> = Part(),
    /** Comments written here and not sent yet. */
    val pendingCount: Int = 0,
    val isRefreshing: Boolean = false,
) {
    val title: String? get() = detail.value?.title ?: row?.title
    val webUrl: String? get() = detail.value?.webUrl ?: row?.webUrl
    val state: CodePullRequestState?
        get() = detail.value?.state ?: when {
            row == null -> null
            row.closure == CodePullRequestClosure.MERGED -> CodePullRequestState.MERGED
            row.closure == CodePullRequestClosure.CLOSED -> CodePullRequestState.CLOSED
            row.isDraft -> CodePullRequestState.DRAFT
            else -> CodePullRequestState.OPEN
        }

    /** Reviewing and merging: only an open one takes them, and only once it was read. */
    val isOpen: Boolean get() = detail.value?.state.let { it == CodePullRequestState.OPEN || it == CodePullRequestState.DRAFT }
}

class PullDependencies(val store: PullRequestStore, val viewers: Viewers, val reviews: CodeReviewRepository, val checks: CommitCheckReader)

/** One pull request: what it is, what its checks and reviewers say, and its conversation. */
class PullDetailViewModel(
    target: RepositoryRef,
    val number: Int,
    hosts: CodeHosts,
    private val dependencies: PullDependencies,
    tracker: AnalyticsTracker,
) : RepositoryViewModel(hosts, tracker, AnalyticsScreen.CODE_PULL_REQUEST_DETAIL, target) {
    private data class Around(
        val reviewers: List<CodeReviewer>? = null,
        val checks: CommitChecks? = null,
        val lastVisit: Instant? = null,
        val isRefreshing: Boolean = false,
    )

    private val pull = dependencies.store.of(target, number)
    private val around = MutableStateFlow(Around())
    val comment = TextFieldState()
    val state: StateFlow<PullDetailState> = combine(
        pull.detail,
        pull.threads,
        around,
        dependencies.reviews.observeDraft(pull.key),
    ) { detail, threads, around, draft ->
        PullDetailState(
            host,
            number,
            pull.row,
            detail,
            around.reviewers,
            around.checks,
            Part(threads.value?.toConversation(around.lastVisit), threads.isLoading, threads.problem),
            draft.comments.size,
            around.isRefreshing,
        )
    }.stateIn(viewModelScope, whileShown, PullDetailState(host, number, pull.row))
    private var isVisitRecorded = false

    init {
        viewModelScope.launch {
            val visit = dependencies.reviews.lastVisit(pull.key).getOrNull()
            around.update { it.copy(lastVisit = visit) }
            load()
        }
    }

    private suspend fun load() {
        val detail = pull.readDetail().getOrNull()
        if (detail == null) {
            // Without it the conversation cannot be asked for either: the screen shows one failure.
            return
        }
        coroutineScope {
            launch { pull.readThreads() }
            launch {
                val reviewers = ask { pullRequests.reviewers(it, detail, dependencies.viewers.of(accountId)) }.getOrNull()
                around.update { it.copy(reviewers = reviewers) }
            }
            launch {
                val checks = dependencies.checks.read(target, detail)
                around.update { it.copy(checks = checks) }
            }
        }
    }

    /** From now on what is there is not new anymore, the next time. */
    fun conversationShown() {
        if (isVisitRecorded || pull.threads.value.value == null) return
        isVisitRecorded = true
        viewModelScope.launch { val _ = dependencies.reviews.recordVisit(pull.key) }
    }

    fun refresh() {
        if (around.value.isRefreshing) return
        around.update { it.copy(isRefreshing = true) }
        viewModelScope.launch {
            load()
            around.update { it.copy(isRefreshing = false) }
            track(
                AnalyticsAction.REFRESH,
                pull.detail.value.problem
                    .outcome(),
            )
        }
    }

    fun retry() {
        tap(AnalyticsButton.TRY_AGAIN)
        viewModelScope.launch { load() }
    }

    fun retryConversation() {
        tap(AnalyticsButton.TRY_AGAIN)
        viewModelScope.launch { pull.readThreads() }
    }

    /** The text stays until the host has it. */
    fun sendComment() {
        val body = comment.text.toString().trim()
        val detail = pull.detail.value.value ?: return
        if (body.isEmpty() || isWriting.value) return
        tap(AnalyticsButton.SEND_GENERAL_COMMENT)
        val known = pull.threads.value.value
            .orEmpty()
            .commentIds
        write<CodeReviewComment?>(
            CodeHostWrite.REVIEWS,
            AnalyticsAction.POST_GENERAL_COMMENT,
            Operation.REVIEW,
            details = mapOf(AnalyticsParameterKey.KIND to host.raw.analytics),
            recover = {
                pull
                    .readThreads()
                    .getOrNull()
                    ?.sentComment(body, known)
                    ?.let { Outcome.Success(null) }
            },
            change = { pullRequests.addComment(it, detail, body) },
        ) { sent ->
            comment.clearText()
            tell(Res.string.code_review_toast_sent)
            // `null`: the conversation was just read with the comment in it.
            sent?.let {
                pull.add(
                    CodeReviewThread(
                        it.id,
                        CodeReviewThreadKind.GENERAL,
                        comments = listOf(it),
                        canReply =
                            host != CodeHostKind.GITHUB,
                    ),
                )
            }
            if (host != CodeHostKind.GITHUB) viewModelScope.launch { pull.readThreads() }
        }
    }
}
