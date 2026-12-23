package one.zerosixteen.stackconnect.feature.code.feed

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import one.zerosixteen.stackconnect.core.catalog.runState
import one.zerosixteen.stackconnect.core.designsystem.code.StackLineCounts
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackRunIcon
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodePipelineStatus
import one.zerosixteen.stackconnect.core.model.CodePushDetail
import one.zerosixteen.stackconnect.core.model.CodePushReference
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_push_files_changed
import one.zerosixteen.stackconnect.core.resources.code_push_commits
import one.zerosixteen.stackconnect.core.resources.code_push_commits_footer
import one.zerosixteen.stackconnect.core.resources.code_push_compare
import one.zerosixteen.stackconnect.core.resources.code_push_head_commit_ci
import one.zerosixteen.stackconnect.core.resources.code_push_no_ci
import one.zerosixteen.stackconnect.core.resources.code_push_title
import one.zerosixteen.stackconnect.core.resources.code_push_view_run
import one.zerosixteen.stackconnect.core.resources.code_push_view_runs
import one.zerosixteen.stackconnect.core.resources.loading
import one.zerosixteen.stackconnect.feature.code.browsing.CommitItem
import one.zerosixteen.stackconnect.feature.code.browsing.CommitRow
import one.zerosixteen.stackconnect.feature.code.browsing.previewCommits
import one.zerosixteen.stackconnect.feature.code.browsing.reference
import one.zerosixteen.stackconnect.feature.code.common.Part
import one.zerosixteen.stackconnect.feature.code.common.PartContent
import one.zerosixteen.stackconnect.feature.code.common.ProblemRow
import one.zerosixteen.stackconnect.feature.code.common.ago
import one.zerosixteen.stackconnect.feature.code.history.CommitChecks
import one.zerosixteen.stackconnect.feature.code.history.summary
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

@Immutable
internal class PushActions(
    val onBack: () -> Unit,
    val onOpenCommit: (CommitRow) -> Unit,
    val onOpenChecks: (CommitChecks) -> Unit,
    val onCompare: (String) -> Unit,
    val onRefresh: () -> Unit,
    val onRetry: () -> Unit,
    val onUpdateToken: () -> Unit,
)

@Composable
internal fun PushScreen(state: PushState, actions: PushActions, snackbar: StackSnackbarState) = StackScaffold(
    topBar = { StackTopAppBar(stringResource(Res.string.code_push_title), onBack = actions.onBack, scrollBehavior = it) },
    snackbar = snackbar,
) { padding ->
    PartContent(state.detail, actions.onRetry, actions.onUpdateToken, padding) { detail ->
        StackPullToRefresh(state.isRefreshing, actions.onRefresh) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = Spacing.xl)) {
                item(key = "header") { PushHeader(state) }
                state.detail.problem?.let { problem ->
                    item(key = "problem") { ProblemRow(problem, Modifier.padding(horizontal = screenMargin())) }
                }
                item(key = "checks") { PushChecks(state.checks, actions.onOpenChecks) }
                item(key = "commits") { StackSectionHeader("${stringResource(Res.string.code_push_commits)} · ${state.count}") }
                stackGroup(state.commits, key = CommitRow::sha) { commit, position ->
                    CommitItem(commit, { actions.onOpenCommit(commit) }, position = position)
                }
                item(key = "commits footer") { StackSectionFooter(stringResource(Res.string.code_push_commits_footer)) }
                val range = state.range
                val url = detail.compareUrl
                if (range != null && url != null) {
                    item(key = "compare") { Compare(range, detail) { actions.onCompare(url) } }
                }
            }
        }
    }
}

@Composable
private fun PushHeader(state: PushState) = Column(
    Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s),
    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
) {
    val reference = state.reference
    Text(state.repositoryPath, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    val count = reference.commitCount
    Text(
        filled(stringResource(pushSentence(count)), reference.actor, reference.branch, count),
        Modifier.semantics { heading() },
        style = MaterialTheme.typography.titleLarge,
    )
    Text(
        listOfNotNull(reference.date?.ago(), state.range).joinToString(" · "),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun PushChecks(part: Part<PushState.Checks>, onOpen: (CommitChecks) -> Unit) {
    val checks = part.value?.checks
    StackListRow(
        stringResource(Res.string.code_push_head_commit_ci),
        subtitle = checks?.summary() ?: stringResource(if (part.isLoading) Res.string.loading else Res.string.code_push_no_ci),
        leading = {
            if (checks !=
                null
            ) {
                StackRunIcon(checks.status.runState, label = null)
            } else {
                StackIcon(StackIcons.PlayCircle, contentDescription = null)
            }
        },
        position = RowPosition(0, 1),
    )
    if (checks != null) {
        StackButton(
            stringResource(if (checks.runs.size > 1) Res.string.code_push_view_runs else Res.string.code_push_view_run),
            { onOpen(checks) },
            Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s),
            emphasis = ButtonEmphasis.OUTLINED,
        )
    }
}

@Composable
private fun Compare(range: String, detail: CodePushDetail, onOpen: () -> Unit) = StackRow(
    action = RowAction.Click(onClick = onOpen),
    position = RowPosition(0, 1),
    trailing = {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalAlignment = Alignment.CenterVertically) {
            val additions = detail.additions
            val deletions = detail.deletions
            if (additions != null && deletions != null) StackLineCounts(additions, deletions)
            StackIcon(StackIcons.OpenInNew, contentDescription = null)
        }
    },
    supporting = detail.changedFiles?.let { { Text(pluralStringResource(Res.plurals.android_push_files_changed, it, it)) } },
) { Text(stringResource(Res.string.code_push_compare, range)) }

@StackScreenPreview
@Composable
private fun PushPreview() = PreviewTheme {
    val reference = CodePushReference("main", "77ab301bcd", "8db10b9c2f", actor = "mateus-r", date = Clock.System.now(), commitCount = 3)
    val detail =
        CodePushDetail(reference, totalCommits = 3, changedFiles = 14, additions = 320, deletions = 88, compareUrl = "https://example.com")
    PushScreen(
        PushState(
            CodeHostKind.GITHUB,
            "northwind-labs/trailhead-ios",
            reference,
            Part(detail, isLoading = false),
            previewCommits,
            Part(PushState.Checks(CommitChecks(CodePipelineStatus.FAILED)), isLoading = false),
        ),
        PushActions({}, {}, {}, {}, {}, {}, {}),
        rememberStackSnackbarState(),
    )
}
