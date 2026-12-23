package one.zerosixteen.stackconnect.feature.code.review

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.designsystem.code.DiffRow
import one.zerosixteen.stackconnect.core.model.CodeDiff
import one.zerosixteen.stackconnect.core.model.CodeDiffLine
import one.zerosixteen.stackconnect.core.model.CodeDiffLineKind
import one.zerosixteen.stackconnect.core.model.CodeFileChange
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeReviewDraftComment
import one.zerosixteen.stackconnect.core.model.CodeReviewLinePosition
import one.zerosixteen.stackconnect.core.model.CodeReviewThread
import one.zerosixteen.stackconnect.core.providers.codehosts.matches
import one.zerosixteen.stackconnect.core.providers.codehosts.reviewPosition
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_code_review_comment_deleted
import one.zerosixteen.stackconnect.core.resources.now_card_undo
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.diff.DiffContent
import one.zerosixteen.stackconnect.feature.code.diff.FileDiffState
import one.zerosixteen.stackconnect.feature.code.diff.FileStepperViewModel
import one.zerosixteen.stackconnect.feature.code.pulls.PullDependencies

/** What hangs from a line of the diff. */
@Immutable
data class LineNotes(val threads: List<CodeReviewThread> = emptyList(), val pending: List<CodeReviewDraftComment> = emptyList())

@Immutable
data class PullFileState(
    val diff: FileDiffState,
    val number: Int,
    /** By the row of the diff. */
    val notes: Map<Int, LineNotes> = emptyMap(),
    /** On lines the diff does not have: the code changed since. */
    val outside: LineNotes = LineNotes(),
    val isViewed: Boolean = false,
    val canComment: Boolean = false,
    val pendingCount: Int = 0,
)

/** The changes of one file of a pull request with the comments on them. */
class PullFileViewModel(
    target: RepositoryRef,
    val number: Int,
    path: String,
    hosts: CodeHosts,
    private val dependencies: PullDependencies,
    tracker: AnalyticsTracker,
) : FileStepperViewModel(hosts, tracker, AnalyticsScreen.CODE_PULL_REQUEST_FILE_DIFF, target, path) {
    private val pull = dependencies.store.of(target, number)
    val state: StateFlow<PullFileState> = combine(
        files.state,
        pull.detail,
        pull.threads,
        dependencies.reviews.observeDraft(pull.key),
        dependencies.viewed(pull),
    ) { diff, detail, threads, draft, viewed ->
        val path = diff.file?.path
        val (notes, outside) = notes(
            diff,
            threads.value.orEmpty().filter { it.position?.path == path && path != null },
            draft.comments.filter {
                it.position.path ==
                    path
            },
        )
        PullFileState(diff, number, notes, outside, path in viewed, detail.value?.isOpen == true, draft.comments.size)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, whileShown, PullFileState(files.state.value, number))

    init {
        // The pages show as they come, and so does what a refresh of the list brings.
        viewModelScope.launch { pull.files.collect { page -> page.items?.let { files.setFiles(it, filesUrl()) } } }
        open()
    }

    override fun open() {
        files.loading()
        viewModelScope.launch {
            pull.openAllFiles()
            if (pull.files.value.items == null) {
                pull.files.value.problem
                    ?.let(files::fail)
            }
        }
        viewModelScope.launch { if (pull.threads.value.value == null) pull.readThreads() }
    }

    private fun filesUrl(): String? = pull.detail.value.value?.webUrl?.trimEnd('/')?.let {
        when (host) {
            CodeHostKind.GITHUB -> "$it/files"
            CodeHostKind.GITLAB -> "$it/diffs"
            CodeHostKind.AZURE_DEV_OPS -> "$it?_a=files"
            CodeHostKind.UNKNOWN -> null
        }
    }

    override suspend fun compare(file: CodeFileChange): Outcome<CodeDiff> = when (val detail = pull.detail()) {
        is Outcome.Success -> ask { pullRequests.fileDiff(it, detail.value, file) }
        is Outcome.Failure -> detail
    }

    fun setViewed(isViewed: Boolean) {
        val file = files.state.value.file ?: return
        tap(AnalyticsButton.FILE_VIEWED, details = mapOf(AnalyticsParameterKey.VIEWED to isViewed.analytics))
        viewModelScope.launch { val _ = dependencies.setViewed(pull, file.path, isViewed) }
    }

    fun deletePending(comment: CodeReviewDraftComment) {
        tap(AnalyticsButton.DELETE_PENDING_COMMENT)
        viewModelScope.launch {
            val _ = dependencies.reviews.removeComment(pull.key, comment.id)
            offer(UiText.of(Res.string.android_code_review_comment_deleted), UiText.of(Res.string.now_card_undo)) {
                viewModelScope.launch { val _ = dependencies.reviews.addComment(pull.key, comment.position, comment.body) }
            }
        }
    }
}

/** The new comment on a row: `null` for the header of a hunk. */
internal fun DiffRow.position(file: CodeFileChange): CodeReviewLinePosition? = line?.reviewPosition(file)

private val DiffRow.line: CodeDiffLine?
    get() = when (kind) {
        DiffRow.Kind.HUNK -> null
        DiffRow.Kind.CONTEXT -> CodeDiffLine(CodeDiffLineKind.CONTEXT, oldNumber, newNumber, text)
        DiffRow.Kind.ADDED -> CodeDiffLine(CodeDiffLineKind.ADDED, oldNumber, newNumber, text)
        DiffRow.Kind.REMOVED -> CodeDiffLine(CodeDiffLineKind.REMOVED, oldNumber, newNumber, text)
    }

/** Puts each comment under its line. What finds none goes to the second place. */
internal fun notes(
    diff: FileDiffState,
    threads: List<CodeReviewThread>,
    pending: List<CodeReviewDraftComment>,
): Pair<Map<Int, LineNotes>, LineNotes> {
    val path = diff.file?.path
    val rows = (diff.content as? DiffContent.Lines)?.rows?.all.orEmpty()
    if (path == null || (threads.isEmpty() && pending.isEmpty())) return emptyMap<Int, LineNotes>() to LineNotes()

    fun row(position: CodeReviewLinePosition?): Int? =
        position?.let { at -> rows.firstOrNull { row -> row.line?.let { at.matches(it, path) } == true }?.id }

    val threadsByRow = threads.groupBy { thread -> if (thread.isOutdated) null else row(thread.position) }
    val pendingByRow = pending.groupBy { row(it.position) }
    val notes = (threadsByRow.keys + pendingByRow.keys).filterNotNull().associateWith {
        LineNotes(threadsByRow[it].orEmpty(), pendingByRow[it].orEmpty())
    }
    return notes to LineNotes(threadsByRow[null].orEmpty(), pendingByRow[null].orEmpty())
}
