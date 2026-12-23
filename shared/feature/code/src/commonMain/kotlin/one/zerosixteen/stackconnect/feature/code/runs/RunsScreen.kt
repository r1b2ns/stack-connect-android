package one.zerosixteen.stackconnect.feature.code.runs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import one.zerosixteen.stackconnect.core.catalog.runState
import one.zerosixteen.stackconnect.core.catalog.text
import one.zerosixteen.stackconnect.core.catalog.triggerText
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFab
import one.zerosixteen.stackconnect.core.designsystem.component.StackFilterChips
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackRunIcon
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSkeletonRows
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTag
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
import one.zerosixteen.stackconnect.core.model.CodePipelineConclusion
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodePipelineState
import one.zerosixteen.stackconnect.core.model.CodePipelineTrigger
import one.zerosixteen.stackconnect.core.model.CodeRef
import one.zerosixteen.stackconnect.core.model.CodeRefKind
import one.zerosixteen.stackconnect.core.model.pipelineStatus
import one.zerosixteen.stackconnect.core.providers.codehosts.displayName
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.code_runs_empty
import one.zerosixteen.stackconnect.core.resources.code_runs_empty_filtered
import one.zerosixteen.stackconnect.core.resources.code_runs_filter_all
import one.zerosixteen.stackconnect.core.resources.code_runs_filter_failed
import one.zerosixteen.stackconnect.core.resources.code_runs_filter_mine
import one.zerosixteen.stackconnect.core.resources.code_runs_filter_running
import one.zerosixteen.stackconnect.core.resources.code_runs_load_more
import one.zerosixteen.stackconnect.core.resources.code_runs_scope_branch
import one.zerosixteen.stackconnect.core.resources.code_runs_scope_commit
import one.zerosixteen.stackconnect.core.resources.code_tags_tag
import one.zerosixteen.stackconnect.core.resources.code_write_run_button
import one.zerosixteen.stackconnect.core.resources.open_on_9e23
import one.zerosixteen.stackconnect.feature.code.browsing.reference
import one.zerosixteen.stackconnect.feature.code.common.PageEnd
import one.zerosixteen.stackconnect.feature.code.common.Paged
import one.zerosixteen.stackconnect.feature.code.common.PartContent
import one.zerosixteen.stackconnect.feature.code.common.ProblemRow
import one.zerosixteen.stackconnect.feature.code.common.ago
import one.zerosixteen.stackconnect.feature.code.common.shortSha
import one.zerosixteen.stackconnect.feature.code.common.withoutTop
import one.zerosixteen.stackconnect.feature.code.isTag
import one.zerosixteen.stackconnect.feature.code.list.host
import one.zerosixteen.stackconnect.feature.code.refs.BELOW_THE_BUTTON
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.core.scope.Scope
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes

@Immutable
internal class RunsActions(
    val onBack: () -> Unit,
    val onOpen: (CodePipelineRun) -> Unit,
    val onRun: () -> Unit,
    val onFilter: (RunFilter) -> Unit,
    val onOpenOnHost: (String) -> Unit,
    val onRefresh: () -> Unit,
    val onRetry: () -> Unit,
    val onMore: () -> Unit,
    val onUpdateToken: () -> Unit,
)

@Composable
internal fun RunsScreen(state: RunsState, actions: RunsActions, snackbar: StackSnackbarState, selected: String? = null) {
    val list = key(state.filter) { rememberLazyListState() }
    StackScaffold(
        topBar = { scroll ->
            val openLabel = stringResource(Res.string.open_on_9e23, state.host.displayName)
            StackTopAppBar(
                stringResource(state.host.runsTitle),
                onBack = actions.onBack,
                actions = listOfNotNull(state.webUrl?.let { StackAction(openLabel, StackIcons.OpenInNew) { actions.onOpenOnHost(it) } }),
                scrollBehavior = scroll,
            )
        },
        snackbar = snackbar,
        floatingActionButton = {
            if (state.branch != null) {
                StackFab(
                    stringResource(Res.string.code_write_run_button),
                    StackIcons.PlayArrowFilled,
                    actions.onRun,
                    isExtended = !list.canScrollBackward,
                )
            }
        },
    ) { padding ->
        Column(Modifier.padding(top = padding.calculateTopPadding())) {
            if (!state.scope.isWhole) Scope(state.scope)
            val titles = RunFilter.entries.associateWith { stringResource(it.title) }
            StackFilterChips(RunFilter.entries, state.filter, { titles.getValue(it) }, actions.onFilter)
            val below = padding.withoutTop()
            PartContent(state.list.asPart, actions.onRetry, actions.onUpdateToken, below, { StackSkeletonRows() }) { runs ->
                StackPullToRefresh(state.isRefreshing, actions.onRefresh) { Runs(state, runs, list, actions, selected, below) }
            }
        }
    }
}

private val RunFilter.title: StringResource
    get() = when (this) {
        RunFilter.ALL -> Res.string.code_runs_filter_all
        RunFilter.FAILED -> Res.string.code_runs_filter_failed
        RunFilter.RUNNING -> Res.string.code_runs_filter_running
        RunFilter.MINE -> Res.string.code_runs_filter_mine
    }

/** What the list is about. It cannot be taken off: these are not chips. */
@Composable
private fun Scope(scope: RunScope) = FlowRow(
    Modifier.padding(horizontal = screenMargin(), vertical = Spacing.xs),
    horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
) {
    scope.reference?.let { reference ->
        // Only the icon tells a tag from a branch.
        val spoken = stringResource(if (reference.isTag) Res.string.code_tags_tag else Res.string.code_runs_scope_branch, reference.name)
        StackTag(
            reference.name,
            Modifier.clearAndSetSemantics { contentDescription = spoken },
            icon = if (reference.isTag) StackIcons.Sell else StackIcons.GitBranch,
        )
    }
    scope.commitSha?.let { sha ->
        val spoken = stringResource(Res.string.code_runs_scope_commit, sha.shortSha)
        StackTag(
            sha.shortSha,
            Modifier.clearAndSetSemantics { contentDescription = spoken },
            icon = StackIcons.Commit,
            isMonospaced = true,
        )
    }
}

@Composable
private fun Runs(
    state: RunsState,
    runs: List<CodePipelineRun>,
    list: LazyListState,
    actions: RunsActions,
    selected: String?,
    padding: PaddingValues,
) = LazyColumn(Modifier.fillMaxSize(), list, contentPadding = padding.withExtra(bottom = BELOW_THE_BUTTON)) {
    state.list.problem?.let { problem ->
        item(key = "problem") { ProblemRow(problem, Modifier.padding(horizontal = screenMargin()), actions.onRetry) }
    }
    if (runs.isEmpty()) {
        item(key = "empty") {
            val isWhole = state.filter == RunFilter.ALL && state.scope.isWhole
            StackEmptyState(
                stringResource(if (isWhole) Res.string.code_runs_empty else Res.string.code_runs_empty_filtered),
                Modifier.fillParentMaxWidth(),
                icon = StackIcons.PlayArrowFilled,
                // Azure DevOps looks for a commit in its last runs only: the older ones are read when asked for.
                actionText = stringResource(Res.string.code_runs_load_more).takeIf { state.list.hasMore && !state.list.isLoadingMore },
                onAction = actions.onMore,
            )
        }
    }
    stackGroup(runs, key = CodePipelineRun::id) { run, position ->
        RunRow(run, state, { actions.onOpen(run) }, position, selected?.let { it == run.id })
    }
    if (runs.isNotEmpty() || state.list.isLoadingMore || state.list.moreProblem != null) {
        item(key = "end") { PageEnd(state.list, actions.onMore) }
    }
}

@Composable
private fun RunRow(run: CodePipelineRun, state: RunsState, onOpen: () -> Unit, position: RowPosition, isSelected: Boolean?) {
    val status = run.pipelineStatus
    val word = status.text.asString()
    StackRow(
        action = RowAction.Click(isSelected, onOpen),
        position = position,
        leading = { StackRunIcon(status.runState, label = null) },
        supporting = {
            val branch = run.branch?.takeIf { state.scope.reference == null }
            Text(listOfNotNull(word, branch, run.triggerText(state.host)?.asString(), run.startedAt?.ago()).joinToString(" · "))
        },
    ) { Text(run.label(), maxLines = 2, overflow = TextOverflow.Ellipsis) }
}

internal val previewRuns = listOf(
    CodePipelineRun(
        "811",
        "UI Tests",
        "main",
        "8db10b9c2f",
        CodePipelineState.COMPLETED,
        CodePipelineConclusion.FAILED,
        "failure",
        startedAt = Clock.System.now() - 12.minutes,
        finishedAt = Clock.System.now() - 8.minutes,
        title = "Offline maps",
        author = "avery-j",
        runNumber = "811",
        trigger = CodePipelineTrigger.PUSH,
        webUrl = "https://example.com",
    ),
    CodePipelineRun(
        "812",
        "Release",
        "release/3.2",
        state = CodePipelineState.RUNNING,
        rawStatus = "in_progress",
        startedAt = Clock.System.now(),
        author = "mateus-r",
        runNumber = "51",
        trigger = CodePipelineTrigger.MANUAL,
    ),
)

@StackScreenPreview
@Composable
private fun RunsPreview() = PreviewTheme {
    val main = CodeRef("main", CodeRefKind.BRANCH)
    RunsScreen(
        RunsState(CodeHostKind.GITHUB, RunScope(main, "8db10b9c2f"), list = Paged(previewRuns, isLoading = false), branch = main),
        RunsActions({}, {}, {}, {}, {}, {}, {}, {}, {}),
        rememberStackSnackbarState(),
    )
}
