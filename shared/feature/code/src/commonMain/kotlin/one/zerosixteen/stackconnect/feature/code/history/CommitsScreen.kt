package one.zerosixteen.stackconnect.feature.code.history

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.code_commits_branch_pipelines
import one.zerosixteen.stackconnect.core.resources.code_commits_branch_runs
import one.zerosixteen.stackconnect.core.resources.code_commits_empty
import one.zerosixteen.stackconnect.core.resources.code_commits_tag_pipelines
import one.zerosixteen.stackconnect.core.resources.code_commits_tag_runs
import one.zerosixteen.stackconnect.core.resources.code_menu_commits
import one.zerosixteen.stackconnect.feature.code.browsing.CommitItem
import one.zerosixteen.stackconnect.feature.code.browsing.CommitRow
import one.zerosixteen.stackconnect.feature.code.browsing.previewCommits
import one.zerosixteen.stackconnect.feature.code.browsing.reference
import one.zerosixteen.stackconnect.feature.code.codeRef
import one.zerosixteen.stackconnect.feature.code.common.PageEnd
import one.zerosixteen.stackconnect.feature.code.common.Paged
import one.zerosixteen.stackconnect.feature.code.common.PartContent
import one.zerosixteen.stackconnect.feature.code.common.ProblemRow
import one.zerosixteen.stackconnect.feature.code.common.day
import one.zerosixteen.stackconnect.feature.code.common.withoutTop
import one.zerosixteen.stackconnect.feature.code.isTag
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.days

@Immutable
internal class CommitsActions(
    val onBack: () -> Unit,
    val onOpen: (CommitRow) -> Unit,
    val onOpenRuns: () -> Unit,
    val onRefresh: () -> Unit,
    val onRetry: () -> Unit,
    val onMore: () -> Unit,
    val onUpdateToken: () -> Unit,
)

@Composable
internal fun CommitsScreen(state: CommitsState, actions: CommitsActions, snackbar: StackSnackbarState, selectedSha: String? = null) =
    StackScaffold(
        topBar = {
            StackTopAppBar(
                stringResource(Res.string.code_menu_commits),
                subtitle = state.reference.name,
                onBack = actions.onBack,
                scrollBehavior = it,
            )
        },
        snackbar = snackbar,
    ) { padding ->
        PartContent(state.commits.asPart, actions.onRetry, actions.onUpdateToken, padding) { commits ->
            StackPullToRefresh(state.isRefreshing, actions.onRefresh) {
                if (commits.isEmpty()) {
                    StackEmptyState(
                        stringResource(Res.string.code_commits_empty),
                        Modifier.padding(padding).verticalScroll(rememberScrollState()),
                        icon = StackIcons.Commit,
                    )
                } else {
                    Commits(state, actions, selectedSha, padding)
                }
            }
        }
    }

@Composable
private fun Commits(state: CommitsState, actions: CommitsActions, selectedSha: String?, padding: PaddingValues) =
    LazyColumn(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()), contentPadding = padding.withoutTop()) {
        state.commits.problem?.let { problem ->
            item(key = "problem") { ProblemRow(problem, Modifier.padding(horizontal = screenMargin())) }
        }
        item(key = "runs") {
            StackListRow(
                stringResource(runsTitle(state.host, state.reference.isTag)),
                leading = { StackIcon(StackIcons.PlayCircle, contentDescription = null) },
                onClick = actions.onOpenRuns,
                position = RowPosition(0, 1),
            )
        }
        for (day in state.days) {
            if (day.day != null) {
                stickyHeader(key = "day ${day.id}", contentType = "day") {
                    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface) { StackSectionHeader(dayTitle(day.day)) }
                }
            }
            stackGroup(day.commits, key = CommitRow::sha) { commit, position ->
                CommitItem(
                    commit,
                    onOpen = { actions.onOpen(commit) },
                    position = position,
                    showsTime = true,
                    isSelected = selectedSha?.let { it == commit.sha },
                )
            }
        }
        item(key = "end") { PageEnd(state.commits, actions.onMore) }
    }

private fun runsTitle(host: CodeHostKind, isTag: Boolean): StringResource = when {
    host == CodeHostKind.GITHUB -> if (isTag) Res.string.code_commits_tag_runs else Res.string.code_commits_branch_runs
    isTag -> Res.string.code_commits_tag_pipelines
    else -> Res.string.code_commits_branch_pipelines
}

private val noActions = CommitsActions({}, {}, {}, {}, {}, {}, {})

@StackScreenPreview
@Composable
private fun CommitsPreview() = PreviewTheme {
    val commits = Paged(previewCommits, isLoading = false)
    CommitsScreen(
        CommitsState(CodeHostKind.GITHUB, codeRef("main", isTag = false), commits, previewCommits.byDay()),
        noActions,
        rememberStackSnackbarState(),
    )
}

@StackScreenPreview
@Composable
private fun NoCommitsPreview() = PreviewTheme {
    CommitsScreen(
        CommitsState(CodeHostKind.GITLAB, codeRef("main", isTag = false), Paged(emptyList(), isLoading = false)),
        noActions,
        rememberStackSnackbarState(),
    )
}
