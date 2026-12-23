package one.zerosixteen.stackconnect.feature.code.issues

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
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
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeIssue
import one.zerosixteen.stackconnect.core.model.CodeIssueCloseReason
import one.zerosixteen.stackconnect.core.model.CodeIssueComment
import one.zerosixteen.stackconnect.core.model.CodeIssueEdit
import one.zerosixteen.stackconnect.core.model.CodeIssueState
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeTaskListSegment
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostConnection
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostErrors.Operation
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostRules
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostWrite
import one.zerosixteen.stackconnect.core.providers.codehosts.isNamed
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_code_issue_closed
import one.zerosixteen.stackconnect.core.resources.android_code_issue_reopen
import one.zerosixteen.stackconnect.core.resources.android_code_issue_reopened
import one.zerosixteen.stackconnect.core.resources.code_issues_comment_sent
import one.zerosixteen.stackconnect.core.resources.code_issues_update_failed
import one.zerosixteen.stackconnect.core.resources.code_issues_work_item
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.Part
import one.zerosixteen.stackconnect.feature.code.common.Problem
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.RepositoryViewModel
import one.zerosixteen.stackconnect.feature.code.common.Viewers
import one.zerosixteen.stackconnect.feature.code.common.outcome
import one.zerosixteen.stackconnect.feature.code.common.toProblem

@Immutable
data class IssueState(
    val host: CodeHostKind,
    val number: Int,
    val path: String,
    val issue: Part<CodeIssue> = Part(),
    /** The description, with its tasks apart. */
    val body: List<CodeTaskListSegment> = emptyList(),
    val comments: Part<List<CodeIssueComment>> = Part(),
    val isRefreshing: Boolean = false,
)

class IssueDependencies(val store: IssueStore, val rules: CodeHostRules, val viewers: Viewers)

/** An issue with its tasks, its comments and what closes it. */
class IssueViewModel(
    target: RepositoryRef,
    val number: Int,
    hosts: CodeHosts,
    dependencies: IssueDependencies,
    tracker: AnalyticsTracker,
) : RepositoryViewModel(hosts, tracker, AnalyticsScreen.CODE_ISSUE_DETAIL, target) {
    private data class Around(
        val isLoading: Boolean = true,
        val problem: Problem? = null,
        val comments: Part<List<CodeIssueComment>> = Part(),
        val isRefreshing: Boolean = false,
        /** The body with a task that is being saved. */
        val draftBody: String? = null,
    )

    private val store = dependencies.store
    private val rules = dependencies.rules
    private val viewers = dependencies.viewers
    private val key = IssueKey(target, number)
    private val around = MutableStateFlow(Around())
    private val body = combine(store.issues, around) { issues, around -> around.draftBody ?: issues[key]?.body.orEmpty() }
        .distinctUntilChanged()
        .map { rules.taskSegments(it) }
    private val kind = mapOf(AnalyticsParameterKey.KIND to host.raw.analytics)
    val comment = TextFieldState()
    val state: StateFlow<IssueState> = combine(store.issues, around, body) { issues, around, body ->
        IssueState(
            host,
            number,
            target.path,
            Part(issues[key], around.isLoading, around.problem),
            body,
            around.comments,
            around.isRefreshing,
        )
    }.stateIn(viewModelScope, whileShown, IssueState(host, number, target.path, Part(store.issues.value[key])))

    init {
        viewModelScope.launch { load() }
    }

    private suspend fun load() = coroutineScope {
        around.update { it.copy(isLoading = true, problem = null, comments = it.comments.loading()) }
        launch {
            val issue = ask { issues.detail(it, number) }
            issue.getOrNull()?.let { store.read(target, it) }
            around.update { it.copy(isLoading = false, problem = issue.errorOrNull()?.toProblem(host)) }
        }
        launch { val _ = loadComments() }
    }

    private suspend fun loadComments(): List<CodeIssueComment>? {
        val comments = ask { issues.comments(it, number) }
        around.update { it.copy(comments = it.comments.with(comments, host)) }
        return comments.getOrNull()
    }

    fun refresh() {
        if (around.value.isRefreshing) return
        around.update { it.copy(isRefreshing = true) }
        viewModelScope.launch {
            load()
            around.update { it.copy(isRefreshing = false) }
            track(AnalyticsAction.REFRESH, around.value.problem.outcome(), kind)
        }
    }

    fun retry() {
        tap(AnalyticsButton.TRY_AGAIN)
        viewModelScope.launch { load() }
    }

    /**
     * Checks a task or takes the check back. The body is one text on the host: it is read again first, so that what someone
     * else wrote meanwhile stays.
     */
    fun setDone(task: CodeTaskListSegment.Task, isDone: Boolean) {
        val shown = store.issues.value[key]?.body ?: return
        if (isWriting.value || host.isAzure || task.isDone == isDone) return
        write(
            CodeHostWrite.ISSUES,
            AnalyticsAction.TOGGLE_ISSUE_TASK,
            Operation.REVIEW,
            kind + (AnalyticsParameterKey.ENABLED to isDone.analytics),
            onFailure = { around.update { it.copy(draftBody = null) } },
            failureTitle = Res.string.code_issues_update_failed,
            recover = { recovered { issue -> issue.taskAt(task.index)?.isDone == isDone } },
            change = { repository ->
                val draft = rules.togglingTask(shown, task.index)
                around.update { it.copy(draftBody = draft) }
                when (val fresh = issues.detail(repository, number)) {
                    is Outcome.Success -> toggled(repository, fresh.value, task, isDone)
                    is Outcome.Failure -> fresh
                }
            },
        ) { issue ->
            changed(issue)
            around.update { it.copy(draftBody = null) }
        }
    }

    private suspend fun CodeHostConnection.toggled(
        repository: CodeRepository,
        fresh: CodeIssue,
        task: CodeTaskListSegment.Task,
        isDone: Boolean,
    ): Outcome<CodeIssue> {
        val same = fresh.taskAt(task.index)
        return when {
            same == null || same.text != task.text -> {
                store.read(target, fresh)
                Outcome.Failure(AppError.Refused(AppError.Refused.Reason.CHANGED_ELSEWHERE))
            }

            same.isDone == isDone -> {
                Outcome.Success(fresh)
            }

            else -> {
                issues.edit(repository, number, CodeIssueEdit(body = rules.togglingTask(fresh.body.orEmpty(), task.index)))
            }
        }
    }

    private suspend fun CodeIssue.taskAt(index: Int): CodeTaskListSegment.Task? =
        rules.taskSegments(body.orEmpty()).filterIsInstance<CodeTaskListSegment.Task>().firstOrNull { it.index == index }

    /** The answer to a change may leave out the sub-issues, which did not change. */
    private fun changed(issue: CodeIssue) {
        val before = store.issues.value[key]
        store.changed(
            target,
            issue.copy(
                subIssues = issue.subIssues.ifEmpty { before?.subIssues.orEmpty() },
                subIssueProgress = issue.subIssueProgress ?: before?.subIssueProgress,
            ),
        )
    }

    private suspend fun recovered(isMade: suspend (CodeIssue) -> Boolean): Outcome<CodeIssue>? =
        ask { issues.detail(it, number) }.getOrNull()?.takeIf { isMade(it) }?.let { Outcome.Success(it) }

    fun close(reason: CodeIssueCloseReason) = setState(CodeIssueState.CLOSED, reason)

    fun reopen() = setState(CodeIssueState.OPEN, null)

    /** At once: the snackbar takes it back. */
    private fun setState(state: CodeIssueState, reason: CodeIssueCloseReason?) {
        val why = reason?.let { if (it == CodeIssueCloseReason.NOT_PLANNED) "not_planned" else "completed" }
        write(
            CodeHostWrite.ISSUES,
            if (state == CodeIssueState.CLOSED) AnalyticsAction.CLOSE_ISSUE else AnalyticsAction.REOPEN_ISSUE,
            Operation.REVIEW,
            if (why == null) kind else kind + (AnalyticsParameterKey.CLOSE_REASON to why.analytics),
            failureTitle = Res.string.code_issues_update_failed,
            recover = { recovered { it.state == state } },
            change = { issues.edit(it, number, CodeIssueEdit(state = state, closeReason = reason.takeIf { host == CodeHostKind.GITHUB })) },
        ) { issue ->
            changed(issue)
            val name =
                issue.workItem?.let { UiText.of(Res.string.code_issues_work_item, it.itemType, number.toString()) }
                    ?: UiText.Plain("#$number")
            if (state == CodeIssueState.CLOSED) {
                offer(UiText.of(Res.string.android_code_issue_closed, name), UiText.of(Res.string.android_code_issue_reopen), ::reopen)
            } else {
                tell(UiText.of(Res.string.android_code_issue_reopened, name))
            }
        }
    }

    fun sendComment() {
        val body = comment.text.toString().trim()
        if (body.isEmpty() || isWriting.value) return
        val known = around.value.comments.value
            .orEmpty()
            .map { it.id }
            .toSet()
        write<CodeIssueComment?>(
            CodeHostWrite.ISSUES,
            AnalyticsAction.COMMENT_ISSUE,
            Operation.REVIEW,
            kind,
            failureTitle = Res.string.code_issues_update_failed,
            recover = {
                val viewer = viewers.of(accountId)
                loadComments()
                    ?.firstOrNull { it.id !in known && it.body.trim() == body && it.author?.let { name -> viewer?.isNamed(name) } == true }
                    ?.let { Outcome.Success(null) }
            },
            change = { issues.addComment(it, number, body) },
        ) { sent ->
            comment.clearText()
            sent?.let { new -> around.update { it.copy(comments = it.comments.copy(value = it.comments.value.orEmpty() + new)) } }
            tell(Res.string.code_issues_comment_sent)
        }
    }
}
