package one.zerosixteen.stackconnect.feature.code.issues

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCheckRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackComposer
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlaceholderRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTag
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.markdown.StackMarkdown
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeIssue
import one.zerosixteen.stackconnect.core.model.CodeIssueCloseReason
import one.zerosixteen.stackconnect.core.model.CodeIssueComment
import one.zerosixteen.stackconnect.core.model.CodeIssueReference
import one.zerosixteen.stackconnect.core.model.CodeIssueState
import one.zerosixteen.stackconnect.core.model.CodeReviewComment
import one.zerosixteen.stackconnect.core.model.CodeTaskListSegment
import one.zerosixteen.stackconnect.core.providers.codehosts.displayName
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.code_issues_area
import one.zerosixteen.stackconnect.core.resources.code_issues_assignee
import one.zerosixteen.stackconnect.core.resources.code_issues_close_completed
import one.zerosixteen.stackconnect.core.resources.code_issues_close_not_planned
import one.zerosixteen.stackconnect.core.resources.code_issues_close_work_item
import one.zerosixteen.stackconnect.core.resources.code_issues_comment_placeholder
import one.zerosixteen.stackconnect.core.resources.code_issues_comments_header
import one.zerosixteen.stackconnect.core.resources.code_issues_description
import one.zerosixteen.stackconnect.core.resources.code_issues_iteration
import one.zerosixteen.stackconnect.core.resources.code_issues_labels
import one.zerosixteen.stackconnect.core.resources.code_issues_no_comments
import one.zerosixteen.stackconnect.core.resources.code_issues_no_description
import one.zerosixteen.stackconnect.core.resources.code_issues_none
import one.zerosixteen.stackconnect.core.resources.code_issues_project
import one.zerosixteen.stackconnect.core.resources.code_issues_reopen
import one.zerosixteen.stackconnect.core.resources.code_issues_reopen_azure
import one.zerosixteen.stackconnect.core.resources.code_issues_send
import one.zerosixteen.stackconnect.core.resources.code_issues_someone
import one.zerosixteen.stackconnect.core.resources.code_issues_sub_issues
import one.zerosixteen.stackconnect.core.resources.code_issues_sub_issues_azure
import one.zerosixteen.stackconnect.core.resources.code_issues_tags
import one.zerosixteen.stackconnect.core.resources.code_issues_tasks_of
import one.zerosixteen.stackconnect.core.resources.code_issues_type
import one.zerosixteen.stackconnect.core.resources.code_issues_write_note
import one.zerosixteen.stackconnect.core.resources.open_on_9e23
import one.zerosixteen.stackconnect.feature.code.common.Part
import one.zerosixteen.stackconnect.feature.code.common.PartContent
import one.zerosixteen.stackconnect.feature.code.common.ProblemRow
import one.zerosixteen.stackconnect.feature.code.common.ago
import one.zerosixteen.stackconnect.feature.code.list.host
import one.zerosixteen.stackconnect.feature.code.pulls.CommentCard
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

@Immutable
internal class IssueActions(
    /** `null` in a pane beside the list. */
    val onBack: (() -> Unit)?,
    val onSetDone: (CodeTaskListSegment.Task, Boolean) -> Unit,
    val onSend: () -> Unit,
    val onClose: (CodeIssueCloseReason) -> Unit,
    val onReopen: () -> Unit,
    val onOpenIssue: (Int) -> Unit,
    val onOpenOnHost: (String) -> Unit,
    val onRefresh: () -> Unit,
    val onRetry: () -> Unit,
    val onUpdateToken: () -> Unit,
)

@Composable
internal fun IssueScreen(
    state: IssueState,
    comment: TextFieldState,
    isWriting: Boolean,
    actions: IssueActions,
    snackbar: StackSnackbarState,
) =
    StackScaffold(
        topBar = { scroll ->
            val openLabel = stringResource(Res.string.open_on_9e23, state.host.displayName)
            val issue = state.issue.value
            StackTopAppBar(
                issue?.reference() ?: "#${state.number}",
                onBack = actions.onBack,
                actions = listOfNotNull(issue?.webUrl?.let { StackAction(openLabel, StackIcons.OpenInNew) { actions.onOpenOnHost(it) } }),
                scrollBehavior = scroll,
            )
        },
        snackbar = snackbar,
    ) { padding ->
        PartContent(state.issue, actions.onRetry, actions.onUpdateToken, padding) { issue ->
            StackPullToRefresh(state.isRefreshing, actions.onRefresh) {
                LazyColumn(Modifier.fillMaxSize().imePadding(), contentPadding = padding.withExtra(bottom = Spacing.xl)) {
                    state.issue.problem?.let { problem ->
                        item(key = "problem") { ProblemRow(problem, Modifier.padding(horizontal = screenMargin()), actions.onRetry) }
                    }
                    item(key = "header") { IssueHeader(issue, state.path) }
                    item(key = "fields") { Fields(issue, state) }
                    body(issue, state, isWriting, actions)
                    subIssues(issue, state.host, actions.onOpenIssue)
                    comments(state, comment, isWriting, actions)
                    item(key = "state") { StateButtons(issue, state.host, isWriting, actions) }
                }
            }
        }
    }

@Composable
private fun IssueHeader(issue: CodeIssue, path: String) = Column(
    Modifier.padding(horizontal = screenMargin(), vertical = Spacing.m),
    verticalArrangement = Arrangement.spacedBy(Spacing.s),
) {
    Text(path, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(issue.title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s), itemVerticalAlignment = Alignment.CenterVertically) {
        IssueStateLabel(issue)
        issue.taskProgress?.let {
            StackTag(
                stringResource(Res.string.code_issues_tasks_of, it.completed.toString(), it.total.toString()),
                icon = StackIcons.CheckBox,
            )
        }
    }
}

@Composable
private fun Fields(issue: CodeIssue, state: IssueState) {
    val none = stringResource(Res.string.code_issues_none)
    val workItem = issue.workItem
    val assignee = stringResource(Res.string.code_issues_assignee) to issue.assignees.joinToString().ifEmpty { none }
    val project =
        stringResource(Res.string.code_issues_project) to state.path
            .split('/')
            .dropLast(1)
            .lastOrNull()
            .orEmpty()
            .ifEmpty { none }
    val fields = if (workItem == null) {
        listOf(assignee, project)
    } else {
        listOf(
            stringResource(Res.string.code_issues_type) to workItem.itemType,
            assignee,
            stringResource(Res.string.code_issues_area) to workItem.areaPath.orEmpty().ifEmpty { none },
            stringResource(Res.string.code_issues_iteration) to workItem.iterationPath.orEmpty().ifEmpty { none },
            project,
        )
    }
    val count = fields.size + 1
    Column {
        StackRow(position = RowPosition(0, count), supporting = {
            if (issue.labels.isEmpty()) Text(none) else IssueLabels(issue.labels)
        }) { Text(stringResource(if (state.host.isAzure) Res.string.code_issues_tags else Res.string.code_issues_labels)) }
        fields.forEachIndexed { index, (name, value) -> StackListRow(name, value = value, position = RowPosition(index + 1, count)) }
    }
}

private fun LazyListScope.body(issue: CodeIssue, state: IssueState, isWriting: Boolean, actions: IssueActions) {
    item(key = "body title") { StackSectionHeader(stringResource(Res.string.code_issues_description)) }
    item(key = "author") {
        Text(
            listOfNotNull(issue.author ?: stringResource(Res.string.code_issues_someone), issue.createdAt?.ago()).joinToString(" · "),
            Modifier.padding(horizontal = screenMargin()).padding(bottom = Spacing.s),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (issue.body.isNullOrBlank()) {
        item(key = "no body") {
            if (state.issue.isLoading) {
                StackLoading(Modifier.fillMaxWidth().padding(Spacing.l))
            } else {
                StackPlaceholderRow(stringResource(Res.string.code_issues_no_description), Modifier.padding(horizontal = screenMargin()))
            }
        }
        return
    }
    itemsIndexed(state.body, key = { index, _ -> "body $index" }) { _, segment ->
        when (segment) {
            is CodeTaskListSegment.Markdown -> {
                SelectionContainer(Modifier.padding(horizontal = screenMargin())) { StackMarkdown(segment.text) }
            }

            is CodeTaskListSegment.Task -> {
                // Azure DevOps has its text in another format: the app cannot write it back as it was.
                StackCheckRow(
                    segment.text,
                    segment.isDone,
                    { actions.onSetDone(segment, it) },
                    // The row has a side padding of its own. The rest of the margin puts the box under the text above.
                    Modifier.padding(horizontal = screenMargin() - Spacing.l).padding(start = Spacing.l * segment.depth),
                    enabled = !isWriting && !state.host.isAzure,
                )
            }
        }
    }
}

private fun LazyListScope.subIssues(issue: CodeIssue, host: CodeHostKind, onOpen: (Int) -> Unit) {
    if (issue.subIssues.isEmpty()) return
    item(key = "sub title") {
        val title = stringResource(if (host.isAzure) Res.string.code_issues_sub_issues_azure else Res.string.code_issues_sub_issues)
        val done = issue.subIssueProgress?.completed ?: issue.subIssues.count { it.state == CodeIssueState.CLOSED }
        StackSectionHeader("$title · $done/${issue.subIssueProgress?.total ?: issue.subIssues.size}")
    }
    stackGroup(issue.subIssues, key = { "sub ${it.number}" }) { child, position ->
        StackListRow(
            child.title,
            subtitle = "#${child.number}",
            leading = { IssueStateIcon(child.state) },
            onClick = { onOpen(child.number) },
            position = position,
        )
    }
}

private fun LazyListScope.comments(state: IssueState, comment: TextFieldState, isWriting: Boolean, actions: IssueActions) {
    item(key = "comments title") { StackSectionHeader(stringResource(Res.string.code_issues_comments_header)) }
    val comments = state.comments.value
    items(comments.orEmpty(), key = { "comment ${it.id}" }) { item ->
        CommentCard(
            CodeReviewComment(item.id, item.author, item.body, item.createdAt),
            state.host,
            Modifier.padding(horizontal = screenMargin()).padding(bottom = Spacing.s),
        )
    }
    state.comments.problem?.let { problem ->
        item(key = "comments problem") { ProblemRow(problem, Modifier.padding(horizontal = screenMargin()), actions.onRetry) }
    }
    if (comments == null && state.comments.isLoading) {
        item(key = "comments loading") { StackLoading(Modifier.fillMaxWidth().padding(Spacing.l)) }
    }
    if (comments?.isEmpty() == true) {
        item(key = "no comments") {
            StackPlaceholderRow(stringResource(Res.string.code_issues_no_comments), Modifier.padding(horizontal = screenMargin()))
        }
    }
    item(key = "composer") {
        StackComposer(
            comment,
            stringResource(Res.string.code_issues_comment_placeholder),
            stringResource(Res.string.code_issues_send),
            actions.onSend,
            Modifier.padding(horizontal = screenMargin() - Spacing.l, vertical = Spacing.s),
            isSending = isWriting,
        )
    }
}

@Composable
private fun StateButtons(issue: CodeIssue, host: CodeHostKind, isWriting: Boolean, actions: IssueActions) = Column(
    Modifier.padding(vertical = Spacing.m),
) {
    FlowRow(Modifier.padding(horizontal = screenMargin()), horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        if (issue.state == CodeIssueState.CLOSED) {
            StackButton(
                stringResource(if (host.isAzure) Res.string.code_issues_reopen_azure else Res.string.code_issues_reopen),
                actions.onReopen,
                emphasis = ButtonEmphasis.TONAL,
                enabled = !isWriting,
            )
            return@FlowRow
        }
        StackButton(
            stringResource(if (host.isAzure) Res.string.code_issues_close_work_item else Res.string.code_issues_close_completed),
            { actions.onClose(CodeIssueCloseReason.COMPLETED) },
            emphasis = ButtonEmphasis.TONAL,
            enabled = !isWriting,
        )
        if (host == CodeHostKind.GITHUB) {
            StackButton(
                stringResource(Res.string.code_issues_close_not_planned),
                { actions.onClose(CodeIssueCloseReason.NOT_PLANNED) },
                emphasis = ButtonEmphasis.OUTLINED,
                enabled = !isWriting,
            )
        }
    }
    StackSectionFooter(stringResource(Res.string.code_issues_write_note))
}

private val previewState = IssueState(
    CodeHostKind.GITHUB,
    117,
    "northwind-labs/trailhead-ios",
    Part(
        previewIssues.first().copy(
            body = "Look at the closures.",
            subIssues = listOf(CodeIssueReference(118, "Spike: park service API", CodeIssueState.CLOSED)),
        ),
        isLoading = false,
    ),
    listOf(
        CodeTaskListSegment.Markdown("## Summary\n\nLook at the closures."),
        CodeTaskListSegment.Task(0, "Check whether the public API exposes them", isDone = true, depth = 0),
        CodeTaskListSegment.Task(1, "Ask for a key", depth = 1),
    ),
    Part(listOf(CodeIssueComment("1", "mateus-r", "I can take the first two.", Clock.System.now())), isLoading = false),
)

@StackScreenPreview
@Composable
private fun IssuePreview() = PreviewTheme {
    IssueScreen(
        previewState,
        TextFieldState(),
        false,
        IssueActions({
        }, { _, _ -> }, {}, {}, {}, {}, {}, {}, {}, {}),
        rememberStackSnackbarState(),
    )
}
