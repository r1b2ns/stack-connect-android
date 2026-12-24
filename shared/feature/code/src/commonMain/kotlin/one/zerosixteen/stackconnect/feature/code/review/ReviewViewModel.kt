package one.zerosixteen.stackconnect.feature.code.review

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeReviewDraftComment
import one.zerosixteen.stackconnect.core.model.CodeReviewSubmission
import one.zerosixteen.stackconnect.core.model.CodeReviewSubmissionVerdict
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostErrors.Operation
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostWrite
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_code_review_comment_deleted
import one.zerosixteen.stackconnect.core.resources.android_code_review_partly_sent
import one.zerosixteen.stackconnect.core.resources.now_card_undo
import one.zerosixteen.stackconnect.core.sync.appstore.isAmbiguous
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.RepositoryViewModel
import one.zerosixteen.stackconnect.feature.code.common.lacksPermission
import one.zerosixteen.stackconnect.feature.code.history.summary
import one.zerosixteen.stackconnect.feature.code.pulls.PullDependencies
import one.zerosixteen.stackconnect.feature.code.pulls.commentIds
import one.zerosixteen.stackconnect.feature.code.pulls.sentComment
import kotlin.time.Duration.Companion.milliseconds

sealed interface ReviewPhase {
    data object Editing : ReviewPhase

    data object Sending : ReviewPhase

    data class Sent(val verdict: CodeReviewSubmissionVerdict, val commentCount: Int) : ReviewPhase
}

@Immutable
data class ReviewState(
    val host: CodeHostKind,
    val number: Int,
    val comments: List<CodeReviewDraftComment> = emptyList(),
    val verdict: CodeReviewSubmissionVerdict = CodeReviewSubmissionVerdict.COMMENT,
    val isOwn: Boolean = false,
    val phase: ReviewPhase = ReviewPhase.Editing,
    /** The user asked to send nothing. */
    val showsEmpty: Boolean = false,
    /** The branch has commits the user did not see. */
    val isHeadChanged: Boolean = false,
) {
    val verdicts: List<CodeReviewSubmissionVerdict>
        get() = if (host == CodeHostKind.AZURE_DEV_OPS) {
            listOf(
                CodeReviewSubmissionVerdict.COMMENT,
                CodeReviewSubmissionVerdict.APPROVE,
                CodeReviewSubmissionVerdict.APPROVE_WITH_SUGGESTIONS,
                CodeReviewSubmissionVerdict.WAIT_FOR_AUTHOR,
                CodeReviewSubmissionVerdict.REQUEST_CHANGES,
            )
        } else {
            listOf(CodeReviewSubmissionVerdict.COMMENT, CodeReviewSubmissionVerdict.APPROVE, CodeReviewSubmissionVerdict.REQUEST_CHANGES)
        }
}

/** Sends the comments that wait, a summary and a verdict, together. What was not sent stays on the device. */
class ReviewViewModel(
    target: RepositoryRef,
    val number: Int,
    hosts: CodeHosts,
    private val dependencies: PullDependencies,
    tracker: AnalyticsTracker,
) : RepositoryViewModel(hosts, tracker, AnalyticsScreen.CODE_PULL_REQUEST_REVIEW, target) {
    private data class Form(
        val verdict: CodeReviewSubmissionVerdict,
        val phase: ReviewPhase = ReviewPhase.Editing,
        val showsEmpty: Boolean = false,
        val isHeadChanged: Boolean = false,
    )

    private val pull = dependencies.store.of(target, number)
    private val form = MutableStateFlow(Form(pull.verdict))
    val summary = TextFieldState()
    val state: StateFlow<ReviewState> = combine(form, pull.detail, dependencies.reviews.observeDraft(pull.key)) { form, detail, draft ->
        val isOwn = detail.value?.isViewerAuthor == true
        ReviewState(
            host,
            number,
            draft.comments,
            if (isOwn) CodeReviewSubmissionVerdict.COMMENT else form.verdict,
            isOwn,
            form.phase,
            form.showsEmpty,
            form.isHeadChanged,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, ReviewState(host, number))

    init {
        viewModelScope.launch {
            val saved = dependencies.reviews
                .observeDraft(pull.key)
                .first()
                .summary
            if (summary.text.isEmpty() && saved.isNotEmpty()) summary.setTextAndPlaceCursorAtEnd(saved)
            snapshotFlow { summary.text.toString() }.drop(1).collectLatest {
                delay(SAVE_AFTER)
                saveSummary()
            }
        }
        if (pull.detail.value.value == null) viewModelScope.launch { val _ = pull.readDetail() }
    }

    private suspend fun saveSummary() {
        if (form.value.phase == ReviewPhase.Editing) {
            val _ = dependencies.reviews.setSummary(pull.key, summary.text.toString())
        }
    }

    /** The last words, typed just before the screen closed, are kept too. */
    fun close(onClosed: () -> Unit) {
        if (form.value.phase == ReviewPhase.Sending) return
        viewModelScope.launch {
            withContext(NonCancellable) { saveSummary() }
            onClosed()
        }
    }

    fun setVerdict(verdict: CodeReviewSubmissionVerdict) {
        tap(AnalyticsButton.REVIEW_VERDICT, details = mapOf(AnalyticsParameterKey.VERDICT to verdict.key.analytics))
        pull.verdict = verdict
        form.update { it.copy(verdict = verdict, showsEmpty = false) }
    }

    fun delete(comment: CodeReviewDraftComment) {
        tap(AnalyticsButton.DELETE_PENDING_COMMENT)
        viewModelScope.launch {
            val _ = dependencies.reviews.removeComment(pull.key, comment.id)
            offer(UiText.of(Res.string.android_code_review_comment_deleted), UiText.of(Res.string.now_card_undo)) {
                viewModelScope.launch { val _ = dependencies.reviews.addComment(pull.key, comment.position, comment.body) }
            }
        }
    }

    fun submit() {
        if (form.value.phase != ReviewPhase.Editing) return
        val state = state.value
        val detail = pull.detail.value.value ?: return
        val text = summary.text.toString().trim()
        val submission = CodeReviewSubmission(state.verdict, text, state.comments)
        if (submission.saysNothing) {
            form.update { it.copy(showsEmpty = true) }
            return
        }
        if (isWriting.value) return
        val details = mapOf(
            AnalyticsParameterKey.KIND to host.raw.analytics,
            AnalyticsParameterKey.VERDICT to state.verdict.key.analytics,
            AnalyticsParameterKey.COUNT to state.comments.size.analytics,
        )
        tap(AnalyticsButton.SUBMIT_REVIEW, details = mapOf(AnalyticsParameterKey.VERDICT to state.verdict.key.analytics))
        form.update { it.copy(phase = ReviewPhase.Sending, showsEmpty = false) }
        val known = pull.threads.value.value
            .orEmpty()
            .commentIds
        write(
            CodeHostWrite.REVIEWS,
            AnalyticsAction.SUBMIT_REVIEW,
            Operation.REVIEW,
            details,
            onFailure = { form.update { it.copy(phase = ReviewPhase.Editing) } },
            recover = {
                if (keepUnsent(submission, known) &&
                    state.verdict == CodeReviewSubmissionVerdict.COMMENT
                ) {
                    Outcome.Success(Unit)
                } else {
                    null
                }
            },
            handles = { error -> error.isHeadChanged.also { changed -> if (changed) form.update { it.copy(isHeadChanged = true) } } },
            change = { pullRequests.submitReview(it, detail, submission).also { answer -> keepUnsentAfter(answer, submission, known) } },
        ) {
            val _ = dependencies.reviews.clearDraft(pull.key)
            pull.verdict = CodeReviewSubmissionVerdict.COMMENT
            pull.reviewSent()
            form.update { it.copy(phase = ReviewPhase.Sent(state.verdict, submission.comments.size)) }
        }
    }

    /** GitHub takes all of it or nothing. The others get one request for each comment. */
    private suspend fun keepUnsentAfter(answer: Outcome<Unit>, submission: CodeReviewSubmission, known: Set<String>) {
        if (answer !is Outcome.Failure || host == CodeHostKind.GITHUB) return
        // Without an answer `recover` looks; without the permission nothing was sent.
        val isLookedAtElsewhere = answer.error.isAmbiguous || answer.error.lacksPermission
        if (!isLookedAtElsewhere) {
            val _ = keepUnsent(submission, known)
        }
    }

    /**
     * After a failure halfway: takes out of the review what the host already has, so that sending it again does not say it
     * twice. Whether nothing is left.
     */
    private suspend fun keepUnsent(submission: CodeReviewSubmission, known: Set<String>): Boolean {
        val threads = pull.readThreads().getOrNull() ?: return false
        val taken = known.toMutableSet()
        val sent = submission.comments.filter { comment ->
            threads
                .filter { it.position?.path == comment.position.path }
                .sentComment(
                    comment.body,
                    taken,
                )?.also { taken += it.comment.id } !=
                null
        }
        sent.forEach { val _ = dependencies.reviews.removeComment(pull.key, it.id) }
        val isSummarySent = submission.summary.isEmpty() || threads.sentComment(submission.summary, taken) != null
        if (isSummarySent && submission.summary.isNotEmpty()) {
            summary.setTextAndPlaceCursorAtEnd("")
            val _ = dependencies.reviews.setSummary(pull.key, "")
        }
        if (sent.isNotEmpty() && sent.size < submission.comments.size) {
            tell(UiText.of(Res.plurals.android_code_review_partly_sent, sent.size, sent.size))
        }
        return sent.size == submission.comments.size && isSummarySent
    }

    fun reload() {
        form.update { it.copy(isHeadChanged = false) }
        viewModelScope.launch {
            val _ = pull.readDetail()
            pull.openFiles()
        }
    }

    fun dismissHeadChanged() = form.update { it.copy(isHeadChanged = false) }

    private companion object {
        val SAVE_AFTER = 500.milliseconds
    }
}

private val CodeReviewSubmission.saysNothing: Boolean
    get() = verdict == CodeReviewSubmissionVerdict.COMMENT && summary.isEmpty() && comments.isEmpty()

internal val AppError.isHeadChanged: Boolean
    get() = this is AppError.Refused && reason == AppError.Refused.Reason.HEAD_CHANGED

internal val CodeReviewSubmissionVerdict.key: String
    get() = when (this) {
        CodeReviewSubmissionVerdict.COMMENT -> "comment"
        CodeReviewSubmissionVerdict.APPROVE -> "approve"
        CodeReviewSubmissionVerdict.REQUEST_CHANGES -> "request_changes"
        CodeReviewSubmissionVerdict.APPROVE_WITH_SUGGESTIONS -> "approve_with_suggestions"
        CodeReviewSubmissionVerdict.WAIT_FOR_AUTHOR -> "wait_for_author"
    }
