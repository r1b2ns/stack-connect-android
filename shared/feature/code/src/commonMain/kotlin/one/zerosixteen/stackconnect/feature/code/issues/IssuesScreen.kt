package one.zerosixteen.stackconnect.feature.code.issues

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFab
import one.zerosixteen.stackconnect.core.designsystem.component.StackFilterChips
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSkeletonRows
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeIssue
import one.zerosixteen.stackconnect.core.model.CodeIssueFilter
import one.zerosixteen.stackconnect.core.model.CodeIssueState
import one.zerosixteen.stackconnect.core.model.CodeLabel
import one.zerosixteen.stackconnect.core.model.CodeTaskProgress
import one.zerosixteen.stackconnect.core.model.CodeWorkItemFields
import one.zerosixteen.stackconnect.core.providers.codehosts.displayName
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.code_issues_comments
import one.zerosixteen.stackconnect.core.resources.code_issues_empty
import one.zerosixteen.stackconnect.core.resources.code_issues_empty_azure
import one.zerosixteen.stackconnect.core.resources.code_issues_new
import one.zerosixteen.stackconnect.core.resources.code_issues_new_azure
import one.zerosixteen.stackconnect.core.resources.code_issues_tasks
import one.zerosixteen.stackconnect.core.resources.open_on_9e23
import one.zerosixteen.stackconnect.feature.code.common.PageEnd
import one.zerosixteen.stackconnect.feature.code.common.Paged
import one.zerosixteen.stackconnect.feature.code.common.PartContent
import one.zerosixteen.stackconnect.feature.code.common.ProblemRow
import one.zerosixteen.stackconnect.feature.code.common.ago
import one.zerosixteen.stackconnect.feature.code.common.issuesTitle
import one.zerosixteen.stackconnect.feature.code.common.withoutTop
import one.zerosixteen.stackconnect.feature.code.list.host
import one.zerosixteen.stackconnect.feature.code.refs.BELOW_THE_BUTTON
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

@Immutable
internal class IssuesActions(
    val onBack: () -> Unit,
    val onOpen: (CodeIssue) -> Unit,
    val onNew: () -> Unit,
    val onFilter: (CodeIssueFilter) -> Unit,
    val onOpenOnHost: (String) -> Unit,
    val onRefresh: () -> Unit,
    val onRetry: () -> Unit,
    val onMore: () -> Unit,
    val onUpdateToken: () -> Unit,
)

@Composable
internal fun IssuesScreen(state: IssuesState, actions: IssuesActions, snackbar: StackSnackbarState, selected: Int? = null) {
    val list = key(state.filter) { rememberLazyListState() }
    StackScaffold(
        topBar = { scroll ->
            val openLabel = stringResource(Res.string.open_on_9e23, state.host.displayName)
            StackTopAppBar(
                stringResource(state.host.issuesTitle),
                onBack = actions.onBack,
                actions = listOfNotNull(state.webUrl?.let { StackAction(openLabel, StackIcons.OpenInNew) { actions.onOpenOnHost(it) } }),
                scrollBehavior = scroll,
            )
        },
        snackbar = snackbar,
        floatingActionButton = {
            StackFab(
                stringResource(if (state.host.isAzure) Res.string.code_issues_new_azure else Res.string.code_issues_new),
                StackIcons.Add,
                actions.onNew,
                isExtended = !list.canScrollBackward,
            )
        },
    ) { padding ->
        Column(Modifier.padding(top = padding.calculateTopPadding())) {
            val titles = state.filters.associateWith { it.titleWith(state.lists[it]) }
            StackFilterChips(state.filters, state.filter, { titles[it].orEmpty() }, actions.onFilter)
            val below = padding.withoutTop()
            PartContent(state.list.asPart, actions.onRetry, actions.onUpdateToken, below, { StackSkeletonRows() }) { issues ->
                StackPullToRefresh(state.isRefreshing, actions.onRefresh) { Issues(state, issues, list, actions, selected, below) }
            }
        }
    }
}

@Composable
private fun Issues(
    state: IssuesState,
    issues: List<CodeIssue>,
    list: LazyListState,
    actions: IssuesActions,
    selected: Int?,
    padding: PaddingValues,
) = LazyColumn(Modifier.fillMaxSize(), list, contentPadding = padding.withExtra(bottom = BELOW_THE_BUTTON)) {
    state.list.problem?.let { problem ->
        item(key = "problem") { ProblemRow(problem, Modifier.padding(horizontal = screenMargin()), actions.onRetry) }
    }
    if (issues.isEmpty() && !state.list.hasMore) {
        item(key = "empty") {
            StackEmptyState(
                stringResource(if (state.host.isAzure) Res.string.code_issues_empty_azure else Res.string.code_issues_empty),
                icon = StackIcons.Adjust,
            )
        }
    }
    stackGroup(issues, key = CodeIssue::number) { issue, position ->
        IssueRow(issue, { actions.onOpen(issue) }, position, selected?.let { it == issue.number })
    }
    item(key = "end") { PageEnd(state.list, actions.onMore) }
}

/** "Open · 4", or "Open · 30+" while there are pages to read. */
@Composable
private fun CodeIssueFilter.titleWith(list: Paged<CodeIssue>?): String {
    val count = list?.items?.size?.let { if (list.hasMore) "$it+" else it.toString() }
    return listOfNotNull(stringResource(title), count).joinToString(" · ")
}

@Composable
private fun IssueRow(issue: CodeIssue, onOpen: () -> Unit, position: RowPosition, isSelected: Boolean?) {
    val workItem = issue.workItem
    StackRow(
        action = RowAction.Click(isSelected, onOpen),
        position = position,
        leading = { if (workItem == null) IssueStateIcon(issue.state, issue.isNotPlanned) else WorkItemMark(workItem.itemType) },
        supporting = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(issue.meta())
                if (issue.labels.isNotEmpty()) IssueLabels(issue.labels)
            }
        },
    ) { Text(issue.title, maxLines = 2, overflow = TextOverflow.Ellipsis) }
}

@Composable
private fun CodeIssue.meta(): String {
    val workItem = workItem
    val person = if (workItem == null) author else assignees.firstOrNull() ?: author
    return listOfNotNull(
        reference(),
        workItem?.processState,
        person,
        (updatedAt ?: createdAt)?.ago(),
        if (workItem == null) activity() else null,
    ).joinToString(" · ")
}

/** How many tasks are done, else how many comments there are. */
@Composable
private fun CodeIssue.activity(): String? {
    val tasks = taskProgress
    val comments = commentCount ?: 0
    return when {
        tasks != null -> stringResource(Res.string.code_issues_tasks, tasks.completed.toString(), tasks.total.toString())
        comments > 0 -> pluralStringResource(Res.plurals.code_issues_comments, comments, comments)
        else -> null
    }
}

internal val previewIssues = listOf(
    CodeIssue(
        117,
        "Investigate showing trail closure notices in the app",
        CodeIssueState.OPEN,
        author = "avery-j",
        labels = listOf(CodeLabel("bug", "d73a4a"), CodeLabel("help wanted", "a2eeef"), CodeLabel("maps")),
        updatedAt = Clock.System.now(),
        taskProgress = CodeTaskProgress(2, 5),
    ),
    CodeIssue(
        4821,
        "Crash when opening an archived repository",
        CodeIssueState.OPEN,
        author = "Jordan Avery",
        workItem = CodeWorkItemFields("Bug", "Active", "Mobile\\Trailhead", "Mobile\\Sprint 24"),
    ),
)

@StackScreenPreview
@Composable
private fun IssuesPreview() = PreviewTheme {
    val filters = listOf(CodeIssueFilter.OPEN, CodeIssueFilter.ASSIGNED_TO_ME, CodeIssueFilter.MINE, CodeIssueFilter.CLOSED)
    IssuesScreen(
        IssuesState(
            CodeHostKind.GITHUB,
            filters,
            CodeIssueFilter.OPEN,
            mapOf(CodeIssueFilter.OPEN to Paged(previewIssues, isLoading = false)),
        ),
        IssuesActions({}, {}, {}, {}, {}, {}, {}, {}, {}),
        rememberStackSnackbarState(),
    )
}
