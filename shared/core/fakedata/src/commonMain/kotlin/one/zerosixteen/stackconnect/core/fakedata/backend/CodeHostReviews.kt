package one.zerosixteen.stackconnect.core.fakedata.backend

import io.github.r1b2ns.stackcore.CodeActivityEvent
import io.github.r1b2ns.stackcore.CodeActivityKind
import io.github.r1b2ns.stackcore.CodeComment
import io.github.r1b2ns.stackcore.CodeCommit
import io.github.r1b2ns.stackcore.CodeDiff
import io.github.r1b2ns.stackcore.CodeFileChange
import io.github.r1b2ns.stackcore.CodeFileChangePage
import io.github.r1b2ns.stackcore.CodeHostException
import io.github.r1b2ns.stackcore.CodeHostIssues
import io.github.r1b2ns.stackcore.CodeHostKind
import io.github.r1b2ns.stackcore.CodeHostPullRequests
import io.github.r1b2ns.stackcore.CodeHostRepository
import io.github.r1b2ns.stackcore.CodeHostUser
import io.github.r1b2ns.stackcore.CodeIssue
import io.github.r1b2ns.stackcore.CodeIssueComment
import io.github.r1b2ns.stackcore.CodeIssueDraft
import io.github.r1b2ns.stackcore.CodeIssueEdit
import io.github.r1b2ns.stackcore.CodeIssueFilter
import io.github.r1b2ns.stackcore.CodeIssuePage
import io.github.r1b2ns.stackcore.CodeIssueState
import io.github.r1b2ns.stackcore.CodeLabel
import io.github.r1b2ns.stackcore.CodeMergeBlock
import io.github.r1b2ns.stackcore.CodeMergeMethod
import io.github.r1b2ns.stackcore.CodeMergeOptions
import io.github.r1b2ns.stackcore.CodeMergeability
import io.github.r1b2ns.stackcore.CodePipelineRun
import io.github.r1b2ns.stackcore.CodePullRequest
import io.github.r1b2ns.stackcore.CodePullRequestClosure
import io.github.r1b2ns.stackcore.CodePullRequestCount
import io.github.r1b2ns.stackcore.CodePullRequestDetail
import io.github.r1b2ns.stackcore.CodePullRequestState
import io.github.r1b2ns.stackcore.CodeReviewComment
import io.github.r1b2ns.stackcore.CodeReviewLinePosition
import io.github.r1b2ns.stackcore.CodeReviewSubmission
import io.github.r1b2ns.stackcore.CodeReviewSubmissionVerdict
import io.github.r1b2ns.stackcore.CodeReviewSummary
import io.github.r1b2ns.stackcore.CodeReviewThread
import io.github.r1b2ns.stackcore.CodeReviewThreadKind
import io.github.r1b2ns.stackcore.CodeReviewVerdict
import io.github.r1b2ns.stackcore.CodeReviewer
import io.github.r1b2ns.stackcore.CodeTaskProgress
import io.github.r1b2ns.stackcore.CodeWorkItemFields
import io.github.r1b2ns.stackcore.NoHandle

@Suppress("TooManyFunctions")
internal class FakeCodePullRequests(private val store: FakeStore<CodeHostState>, private val access: FakeTokenAccess) :
    CodeHostPullRequests(NoHandle) {
    private fun <T> on(repository: CodeHostRepository, block: CodeRepositoryState.() -> T): T = store.reading(access) { repository(repository).block() }

    private fun CodeRepositoryState.openOnes() = pullRequests.filter { it.summary.closure == null }.map { it.summary }

    override suspend fun open(repository: CodeHostRepository): List<CodePullRequest> = on(repository) { openOnes() }

    override suspend fun openCount(repository: CodeHostRepository): CodePullRequestCount =
        on(repository) { CodePullRequestCount(openOnes().size.toUInt(), isLowerBound = false) }

    override suspend fun recentlyClosed(repository: CodeHostRepository): List<CodePullRequest> = on(repository) {
        pullRequests
            .map { it.summary }
            .filter { it.closure != null }
            .sortedByDescending { it.closedAtMs }
            .take(CODE_PAGE.toInt())
    }

    override suspend fun detail(repository: CodeHostRepository, number: Long, viewer: CodeHostUser?): CodePullRequestDetail =
        on(repository) {
            pullRequest(number).run {
                pendingMerge?.invoke()
                pendingMerge = null
                detail
            }
        }

    override suspend fun changedFiles(repository: CodeHostRepository, pullRequest: CodePullRequestDetail, cursor: String?): CodeFileChangePage =
        on(repository) { CodeFileChangePage(pullRequest(pullRequest.number).files.toList(), null) }

    override suspend fun fileDiff(repository: CodeHostRepository, pullRequest: CodePullRequestDetail, file: CodeFileChange): CodeDiff =
        on(repository) { fakeDiff(file) }

    override suspend fun reviewers(repository: CodeHostRepository, pullRequest: CodePullRequestDetail, viewer: CodeHostUser?): List<CodeReviewer> =
        on(repository) { pullRequest(pullRequest.number).reviewers.toList() }

    override suspend fun conversation(
        repository: CodeHostRepository,
        pullRequest: CodePullRequestDetail,
        viewer: CodeHostUser?,
    ): List<CodeReviewThread> = on(repository) { pullRequest(pullRequest.number).threads.toList() }

    override suspend fun checks(repository: CodeHostRepository, pullRequest: CodePullRequestDetail): List<CodePipelineRun> =
        on(repository) { pullRequest(pullRequest.number).runs.toList() }

    override suspend fun reviewSummaries(
        repository: CodeHostRepository,
        pullRequests: List<CodePullRequest>,
        viewer: CodeHostUser?,
    ): List<CodeReviewSummary> = on(repository) {
        pullRequests.map { summary ->
            val reviewers = pullRequest(summary.number).reviewers
            CodeReviewSummary(
                pullRequestNumber = summary.number,
                approvals = reviewers.count { it.verdict == CodeReviewVerdict.APPROVED }.toUInt(),
                changesRequested = reviewers.any { it.verdict == CodeReviewVerdict.CHANGES_REQUESTED },
                awaitsViewer = reviewers.any { it.isViewer && it.verdict == CodeReviewVerdict.PENDING },
                hasConflicts = if (record.host == CodeHostKind.GIT_HUB) null else false,
            )
        }
    }

    override suspend fun commentsSince(repository: CodeHostRepository, sinceMs: Long, pullRequests: List<CodePullRequest>): List<CodeComment> =
        on(repository) { comments.filter { it.createdAtMs >= sinceMs }.sortedByDescending { it.createdAtMs } }

    private fun <T> change(
        repository: CodeHostRepository,
        pullRequest: CodePullRequestDetail,
        block: CodeHostState.(CodeRepositoryState, CodePullState) -> T,
    ): T = store.writing(access) { repository(repository).let { block(it, it.pullRequest(pullRequest.number)) } }

    override suspend fun submitReview(repository: CodeHostRepository, pullRequest: CodePullRequestDetail, submission: CodeReviewSubmission) =
        change(repository, pullRequest) { state, pull ->
            if (pull.detail.isViewerAuthor && submission.verdict != CodeReviewSubmissionVerdict.COMMENT) throw CodeHostException.OwnPullRequest()
            val verdict = when (submission.verdict) {
                CodeReviewSubmissionVerdict.COMMENT -> CodeReviewVerdict.COMMENTED
                CodeReviewSubmissionVerdict.APPROVE -> CodeReviewVerdict.APPROVED
                CodeReviewSubmissionVerdict.REQUEST_CHANGES -> CodeReviewVerdict.CHANGES_REQUESTED
                CodeReviewSubmissionVerdict.APPROVE_WITH_SUGGESTIONS -> CodeReviewVerdict.APPROVED_WITH_SUGGESTIONS
                CodeReviewSubmissionVerdict.WAIT_FOR_AUTHOR -> CodeReviewVerdict.WAITING_FOR_AUTHOR
            }
            submission.comments.forEach { addThread(state, pull, CodeReviewThreadKind.LINE, it.position, it.body) }
            if (submission.summary.isNotBlank()) addThread(state, pull, CodeReviewThreadKind.REVIEW, null, submission.summary, verdict)
            pull.reviewers.removeAll { it.isViewer }
            pull.reviewers.add(0, CodeReviewer(user.login, user.login, user.displayName, verdict, isRequired = false, isViewer = true, isTeam = false))
            if (submission.verdict == CodeReviewSubmissionVerdict.APPROVE) {
                val blocks = pull.detail.mergeability.blocks
                    .filterNot { it is CodeMergeBlock.ApprovalsMissing }
                pull.detail = pull.detail.copy(mergeability = CodeMergeability(blocks, isUnknown = false))
            }
        }

    private fun CodeHostState.newComment(body: String, verdict: CodeReviewVerdict? = null) =
        CodeReviewComment("c${nextNumber()}", user.login, body, store.nowMs, verdict, isViewer = true)

    private fun CodeHostState.addThread(
        state: CodeRepositoryState,
        pull: CodePullState,
        kind: CodeReviewThreadKind,
        position: CodeReviewLinePosition?,
        body: String,
        verdict: CodeReviewVerdict? = null,
    ): CodeReviewThread {
        val comment = newComment(body, verdict)
        val canReply = kind == CodeReviewThreadKind.LINE || (kind == CodeReviewThreadKind.GENERAL && host != CodeHostKind.GIT_HUB)
        val isResolved = if (host == CodeHostKind.GIT_HUB) null else false
        val thread = CodeReviewThread(comment.id, kind, position, listOf(comment), isResolved, isOutdated = false, canReply = canReply)
        pull.threads += thread
        record(state, pull, comment, position)
        return thread
    }

    /** Now reads the comments of a repository in one list. */
    private fun record(state: CodeRepositoryState, pull: CodePullState, comment: CodeReviewComment, position: CodeReviewLinePosition?) {
        val at = comment.createdAtMs ?: store.nowMs
        state.comments +=
            CodeComment(comment.id, pull.detail.number, comment.author, comment.body, position?.path, position?.newLine, at, pull.detail.webUrl)
    }

    override suspend fun addLineComment(
        repository: CodeHostRepository,
        pullRequest: CodePullRequestDetail,
        position: CodeReviewLinePosition,
        body: String,
    ): CodeReviewThread = change(repository, pullRequest) { state, pull -> addThread(state, pull, CodeReviewThreadKind.LINE, position, body) }

    override suspend fun reply(
        repository: CodeHostRepository,
        pullRequest: CodePullRequestDetail,
        thread: CodeReviewThread,
        body: String,
    ): CodeReviewComment = change(repository, pullRequest) { state, pull ->
        val index = pull.threads.indexOfFirst { it.id == thread.id }
        if (index < 0) throw CodeHostException.NotFound()
        if (!pull.threads[index].canReply) return@change addThread(state, pull, CodeReviewThreadKind.GENERAL, null, body).comments.single()
        val comment = newComment(body)
        pull.threads[index] = pull.threads[index].let { it.copy(comments = it.comments + comment) }
        record(state, pull, comment, thread.position)
        comment
    }

    override suspend fun addComment(repository: CodeHostRepository, pullRequest: CodePullRequestDetail, body: String): CodeReviewComment =
        change(repository, pullRequest) { state, pull -> addThread(state, pull, CodeReviewThreadKind.GENERAL, null, body).comments.single() }

    /** In the demo GitLab answers that it still works on it, and rebasing on GitHub goes to the merge queue. */
    override suspend fun merge(repository: CodeHostRepository, pullRequest: CodePullRequestDetail, options: CodeMergeOptions) =
        change(repository, pullRequest) { state, pull ->
            val detail = pull.detail
            val blocks = detail.mergeability.blocks
            if (options.expectedHeadSha != null && options.expectedHeadSha != detail.headSha) throw CodeHostException.HeadChanged()
            val isStopped = CodeMergeBlock.NotOpen in blocks || CodeMergeBlock.Draft in blocks || CodeMergeBlock.Conflicts in blocks
            if (isStopped || (blocks.isNotEmpty() && !options.bypassRules)) throw CodeHostException.Rejected("Pull Request is not mergeable")
            if (host == CodeHostKind.GIT_LAB) {
                if (pull.pendingMerge == null) pull.pendingMerge = { finishMerge(state, pull, options) }
                throw CodeHostException.MergeStillProcessing()
            }
            if (host == CodeHostKind.GIT_HUB && options.method == CodeMergeMethod.REBASE) throw CodeHostException.MergeQueued()
            finishMerge(state, pull, options)
        }

    private fun CodeHostState.finishMerge(state: CodeRepositoryState, pull: CodePullState, options: CodeMergeOptions) {
        val repository = state.record
        val detail = pull.detail
        val now = store.nowMs
        pull.summary = pull.summary.copy(closure = CodePullRequestClosure.MERGED, closedAtMs = now)
        pull.detail =
            detail.copy(state = CodePullRequestState.MERGED, mergeability = CodeMergeability(listOf(CodeMergeBlock.NotOpen), isUnknown = false))
        val title = options.title?.ifBlank { null } ?: "${detail.title} (#${detail.number})"
        val commit = CodeCommit("${detail.headSha.orEmpty().take(8)}${now.toString(16)}".padEnd(40, '0'), title, user.login, now, repository.webUrl)
        state.commits[detail.targetBranch] = listOf(commit) + state.commits[detail.targetBranch].orEmpty()
        state.branches.replaceAll {
            if (it.name != detail.targetBranch) it else it.copy(commitSha = commit.sha, lastCommitTitle = title, lastCommitAtMs = now, lastCommitAuthor = user.login)
        }
        if (options.deleteSourceBranch) state.branches.removeAll { it.name == detail.sourceBranch && !it.isDefault }
        state.events +=
            CodeActivityEvent("m$now", CodeActivityKind.MERGE, user.login, detail.targetBranch, detail.title, detail.number, now, detail.webUrl, null)
    }

    override fun close() = Unit
}

internal class FakeCodeIssues(private val store: FakeStore<CodeHostState>, private val access: FakeTokenAccess) : CodeHostIssues(NoHandle) {
    override suspend fun list(repository: CodeHostRepository, filter: CodeIssueFilter, viewer: CodeHostUser?, cursor: String?): CodeIssuePage =
        store.reading(access) {
            val found = repository(repository).issues.filter { it.matches(filter, viewer) }.sortedByDescending { it.updatedAtMs }
            val (items, next) = found.page(CODE_PAGE, cursor)
            CodeIssuePage(items, next)
        }

    private fun CodeIssue.matches(filter: CodeIssueFilter, viewer: CodeHostUser?): Boolean {
        val isOpen = state == CodeIssueState.OPEN
        return when (filter) {
            CodeIssueFilter.OPEN -> isOpen
            CodeIssueFilter.ASSIGNED_TO_ME -> isOpen && viewer?.login in assignees
            CodeIssueFilter.MINE -> isOpen && author == viewer?.login
            CodeIssueFilter.CLOSED, CodeIssueFilter.RESOLVED -> !isOpen
            CodeIssueFilter.ACTIVE -> workItem?.processState == "Active"
            CodeIssueFilter.NEW -> workItem?.processState == "New"
        }
    }

    private fun CodeRepositoryState.index(number: Long): Int = issues.indexOfFirst { it.number == number }.also { if (it < 0) throw CodeHostException.NotFound() }

    override suspend fun detail(repository: CodeHostRepository, number: Long): CodeIssue =
        store.reading(access) { repository(repository).run { issues[index(number)] } }

    override suspend fun comments(repository: CodeHostRepository, number: Long): List<CodeIssueComment> =
        store.reading(access) { repository(repository).run { issueComments[issues[index(number)].number].orEmpty() } }

    override suspend fun create(repository: CodeHostRepository, draft: CodeIssueDraft): CodeIssue = store.writing(access) {
        val state = repository(repository)
        if (draft.title.isBlank()) throw CodeHostException.InvalidArgument("The title is empty")
        val number = nextNumber()
        val issue = CodeIssue(
            number = number,
            title = draft.title,
            state = CodeIssueState.OPEN,
            closeReason = null,
            author = user.login,
            labels = state.labelsNamed(draft.labels),
            assignees = draft.assignees,
            createdAtMs = store.nowMs,
            updatedAtMs = store.nowMs,
            closedAtMs = null,
            commentCount = 0u,
            body = draft.body,
            taskProgress = progress(draft.body),
            subIssues = emptyList(),
            subIssueProgress = null,
            webUrl = "${repository.webUrl}/issues/$number",
            workItem = if (host == CodeHostKind.AZURE_DEV_OPS) CodeWorkItemFields(draft.workItemType ?: "Bug", "New", "Mobile", null) else null,
        )
        state.issues.add(0, issue)
        issue
    }

    private fun CodeRepositoryState.labelsNamed(names: List<String>) = names.map { name -> labels.firstOrNull { it.name == name } ?: CodeLabel(name, null) }

    private fun progress(body: String): CodeTaskProgress? {
        val tasks = Regex("""^\s*[-*] \[([ xX])] """, RegexOption.MULTILINE).findAll(body).map { it.groupValues[1] }.toList()
        return if (tasks.isEmpty()) null else CodeTaskProgress(tasks.count { it.isNotBlank() }.toUInt(), tasks.size.toUInt())
    }

    override suspend fun edit(repository: CodeHostRepository, number: Long, edit: CodeIssueEdit): CodeIssue = store.writing(access) {
        val state = repository(repository)
        val index = state.index(number)
        val issue = state.issues[index]
        val changed = issue
            .copy(
                title = edit.title ?: issue.title,
                body = edit.body ?: issue.body,
                taskProgress = edit.body?.let(::progress) ?: issue.taskProgress.takeIf { edit.body == null },
                labels = edit.labels?.let { state.labelsNamed(it) } ?: issue.labels,
                assignees = edit.assignees ?: issue.assignees,
                updatedAtMs = store.nowMs,
            ).withState(edit)
        state.issues[index] = changed
        changed
    }

    private fun CodeIssue.withState(edit: CodeIssueEdit): CodeIssue = when (edit.state) {
        null -> this

        CodeIssueState.OPEN -> copy(
            state = CodeIssueState.OPEN,
            closeReason = null,
            closedAtMs = null,
            workItem = workItem?.copy(processState = "Active"),
        )

        CodeIssueState.CLOSED -> copy(
            state = CodeIssueState.CLOSED,
            closeReason = edit.closeReason ?: closeReason,
            closedAtMs = closedAtMs ?: store.nowMs,
            workItem = workItem?.copy(processState = "Closed"),
        )
    }

    override suspend fun addComment(repository: CodeHostRepository, number: Long, body: String): CodeIssueComment = store.writing(access) {
        val state = repository(repository)
        val index = state.index(number)
        val comment = CodeIssueComment("ic${nextNumber()}", user.login, body, store.nowMs, null)
        val all = state.issueComments[number].orEmpty() + comment
        state.issueComments[number] = all
        state.issues[index] = state.issues[index].copy(commentCount = all.size.toUInt(), updatedAtMs = store.nowMs)
        comment
    }

    override suspend fun labels(repository: CodeHostRepository): List<CodeLabel> = store.reading(access) { repository(repository).labels.toList() }

    override fun close() = Unit
}
