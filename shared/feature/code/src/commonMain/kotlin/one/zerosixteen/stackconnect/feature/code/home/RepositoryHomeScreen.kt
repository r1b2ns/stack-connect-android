package one.zerosixteen.stackconnect.feature.code.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import one.zerosixteen.stackconnect.core.catalog.activity
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.ScreenKind
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackExternalLink
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlaceholderRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.markdown.MarkdownParser
import one.zerosixteen.stackconnect.core.designsystem.markdown.StackMarkdownBlocks
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodePipelineConclusion
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodePipelineState
import one.zerosixteen.stackconnect.core.model.CodePipelineStatus
import one.zerosixteen.stackconnect.core.model.CodeRef
import one.zerosixteen.stackconnect.core.model.CodeRefKind
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeRepositoryExtras
import one.zerosixteen.stackconnect.core.model.CodeRepositoryVisibility
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.model.pipelineStatus
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostCapability
import one.zerosixteen.stackconnect.core.providers.codehosts.capabilities
import one.zerosixteen.stackconnect.core.providers.codehosts.displayName
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.code_commits_empty
import one.zerosixteen.stackconnect.core.resources.code_files_code
import one.zerosixteen.stackconnect.core.resources.code_home_latest_run_on
import one.zerosixteen.stackconnect.core.resources.code_home_no_branch
import one.zerosixteen.stackconnect.core.resources.code_home_no_runs_on_tag
import one.zerosixteen.stackconnect.core.resources.code_home_recent_commits
import one.zerosixteen.stackconnect.core.resources.code_home_switch_branch
import one.zerosixteen.stackconnect.core.resources.code_home_view_run
import one.zerosixteen.stackconnect.core.resources.code_menu_branches
import one.zerosixteen.stackconnect.core.resources.code_menu_commits
import one.zerosixteen.stackconnect.core.resources.code_menu_contributors
import one.zerosixteen.stackconnect.core.resources.code_menu_open_count
import one.zerosixteen.stackconnect.core.resources.code_menu_releases
import one.zerosixteen.stackconnect.core.resources.code_menu_running_count
import one.zerosixteen.stackconnect.core.resources.code_menu_tags
import one.zerosixteen.stackconnect.core.resources.code_readme_read_full
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_menu
import one.zerosixteen.stackconnect.core.resources.code_write_confirm_failed_jobs_of
import one.zerosixteen.stackconnect.core.resources.code_write_confirm_failed_stages_of
import one.zerosixteen.stackconnect.core.resources.code_write_confirm_restart_failed_jobs_button
import one.zerosixteen.stackconnect.core.resources.code_write_confirm_restart_failed_stages_button
import one.zerosixteen.stackconnect.core.resources.code_write_confirm_restart_failed_stages_title
import one.zerosixteen.stackconnect.core.resources.code_write_confirm_restart_failed_title
import one.zerosixteen.stackconnect.core.resources.code_write_restart_failed
import one.zerosixteen.stackconnect.core.resources.hide_item_action_hide
import one.zerosixteen.stackconnect.core.resources.hide_item_action_show
import one.zerosixteen.stackconnect.core.resources.no_runs_on_this_branch_yet
import one.zerosixteen.stackconnect.core.resources.open_on_9e23
import one.zerosixteen.stackconnect.core.resources.pin_item_action_pin
import one.zerosixteen.stackconnect.core.resources.pin_item_action_unpin
import one.zerosixteen.stackconnect.core.resources.refresh
import one.zerosixteen.stackconnect.core.resources.see_all
import one.zerosixteen.stackconnect.feature.code.browsing.CiLabel
import one.zerosixteen.stackconnect.feature.code.browsing.CommitItem
import one.zerosixteen.stackconnect.feature.code.browsing.CommitRow
import one.zerosixteen.stackconnect.feature.code.browsing.RepositoryDocument
import one.zerosixteen.stackconnect.feature.code.browsing.previewCommits
import one.zerosixteen.stackconnect.feature.code.browsing.reference
import one.zerosixteen.stackconnect.feature.code.common.Part
import one.zerosixteen.stackconnect.feature.code.common.PartContent
import one.zerosixteen.stackconnect.feature.code.common.Problem
import one.zerosixteen.stackconnect.feature.code.common.ProblemRow
import one.zerosixteen.stackconnect.feature.code.common.ago
import one.zerosixteen.stackconnect.feature.code.common.issuesTitle
import one.zerosixteen.stackconnect.feature.code.common.pullRequestsTitle
import one.zerosixteen.stackconnect.feature.code.common.restartsStages
import one.zerosixteen.stackconnect.feature.code.common.runsTitle
import one.zerosixteen.stackconnect.feature.code.history.summary
import one.zerosixteen.stackconnect.feature.code.isTag
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

/** Where the rows of a repository lead. */
enum class HomeDestination {
    BRANCHES,
    FILES,
    COMMITS,
    ALL_COMMITS,
    PULL_REQUESTS,
    ISSUES,
    RUNS,
    RELEASES,
    TAGS,
    CONTRIBUTORS,
    README,
    SETTINGS,
}

internal class RepositoryHomeActions(
    val onOpen: (HomeDestination) -> Unit = {},
    val onOpenCommit: (String) -> Unit = {},
    val onOpenRun: (String) -> Unit = {},
    val onOpenParent: () -> Unit = {},
    val onOpenWebsite: (String) -> Unit = {},
    val onOpenOnHost: (String) -> Unit = {},
    val onTogglePin: () -> Unit = {},
    val onToggleHidden: () -> Unit = {},
    val onToggleStar: () -> Unit = {},
    val onToggleWatch: () -> Unit = {},
    val onFork: () -> Unit = {},
    val onAddToProject: () -> Unit = {},
    val onRestartFailed: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onUpdateToken: () -> Unit = {},
)

/** @param onBack `null` in a pane beside the list. */
@Composable
internal fun RepositoryHomeScreen(
    title: String,
    state: RepositoryHomeState,
    isWriting: Boolean,
    actions: RepositoryHomeActions,
    onBack: (() -> Unit)?,
    snackbar: StackSnackbarState,
) {
    var isRestarting by rememberSaveable { mutableStateOf(false) }
    StackScaffold(
        topBar = { behavior ->
            val pin = stringResource(if (state.isPinned) Res.string.pin_item_action_unpin else Res.string.pin_item_action_pin)
            StackTopAppBar(
                state.repository.value?.name ?: title,
                onBack = onBack,
                actions = listOf(
                    StackAction(pin, if (state.isPinned) StackIcons.KeepFilled else StackIcons.Keep, onClick = actions.onTogglePin),
                ),
                menu = listOf(
                    listOf(
                        StackAction(stringResource(Res.string.refresh), StackIcons.Refresh, onClick = actions.onRefresh),
                        StackAction(
                            stringResource(Res.string.code_repo_settings_menu),
                            StackIcons.Settings,
                        ) { actions.onOpen(HomeDestination.SETTINGS) },
                        StackAction(
                            stringResource(if (state.isHidden) Res.string.hide_item_action_show else Res.string.hide_item_action_hide),
                            if (state.isHidden) StackIcons.Visibility else StackIcons.VisibilityOff,
                            onClick = actions.onToggleHidden,
                        ),
                    ),
                ),
                scrollBehavior = behavior,
            )
        },
        kind = ScreenKind.TOP_LEVEL,
        snackbar = snackbar,
    ) { padding ->
        StackPullToRefresh(state.isRefreshing, actions.onRefresh) {
            PartContent(state.repository, actions.onRefresh, actions.onUpdateToken, padding) { repository ->
                HomeContent(repository, state, isWriting, actions, onRestart = { isRestarting = true }, padding)
            }
        }
    }
    val run = state.run.value?.run
    if (isRestarting && run != null) {
        RestartDialog(state.host, run.runName, onConfirm = {
            isRestarting = false
            actions.onRestartFailed()
        }, onDismiss = { isRestarting = false })
    }
}

/** One column, or two in a wide pane: what the repository is on the left, what happened in it on the right. */
@Composable
private fun HomeContent(
    repository: CodeRepository,
    state: RepositoryHomeState,
    isWriting: Boolean,
    actions: RepositoryHomeActions,
    onRestart: () -> Unit,
    padding: PaddingValues,
) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val about: LazyListScope.() -> Unit = {
        item(key = "header") { HomeHeader(repository, state, actions) }
        item(key = "places") { Places(state, actions) }
        item(key = "run") { LatestRunCard(state, isWriting, actions, onRestart) }
        item(key = "menu") { HomeMenu(state, actions) }
    }
    val activity: LazyListScope.() -> Unit = {
        item(key = "commits header", contentType = "header") {
            StackSectionHeader(stringResource(Res.string.code_home_recent_commits)) {
                StackButton(
                    stringResource(Res.string.see_all),
                    { actions.onOpen(HomeDestination.ALL_COMMITS) },
                    emphasis = ButtonEmphasis.TEXT,
                )
            }
        }
        recentCommits(state.commits, actions)
        state.readme?.let { readme ->
            item(key = "readme header", contentType = "header") { StackSectionHeader(readme.path) }
            item(key = "readme") { ReadmePreview(readme, onOpen = { actions.onOpen(HomeDestination.README) }) }
        }
        repository.webUrl?.let { url ->
            item(key = "host") {
                StackExternalLink(
                    stringResource(Res.string.open_on_9e23, state.host.displayName),
                    { actions.onOpenOnHost(url) },
                    Modifier.padding(horizontal = screenMargin(), vertical = Spacing.l),
                )
            }
        }
    }
    val inset = padding.withExtra(bottom = Spacing.xl)
    if (maxWidth >= TWO_COLUMNS) {
        Row {
            LazyColumn(Modifier.weight(1f).fillMaxHeight(), contentPadding = inset, content = about)
            LazyColumn(Modifier.weight(1f).fillMaxHeight(), contentPadding = inset, content = activity)
        }
    } else {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = inset) {
            about()
            activity()
        }
    }
}

private fun LazyListScope.recentCommits(commits: Part<List<CommitRow>>, actions: RepositoryHomeActions) {
    val rows = commits.value.orEmpty()
    commits.problem?.let {
        item(
            key = "commits problem",
        ) { ProblemRow(it, Modifier.padding(horizontal = screenMargin()), actions.onRefresh) }
    }
    stackGroup(rows, key = { "commit ${it.sha}" }) { commit, position ->
        CommitItem(commit, onOpen = { actions.onOpenCommit(commit.sha) }, position = position)
    }
    if (rows.isEmpty() && commits.problem == null) {
        item(key = "no commits") {
            if (commits.isLoading) {
                StackLoading(Modifier.fillMaxWidth().height(BLOCK_HEIGHT))
            } else {
                StackPlaceholderRow(stringResource(Res.string.code_commits_empty), Modifier.padding(horizontal = screenMargin()))
            }
        }
    }
}

/** The branch or tag that is browsed, its files and its history. */
@Composable
private fun Places(state: RepositoryHomeState, actions: RepositoryHomeActions) = Column(Modifier.padding(top = Spacing.l)) {
    val reference = state.reference
    StackListRow(
        reference?.name ?: stringResource(Res.string.code_home_no_branch),
        leading = {
            StackIcon(if (reference?.kind == CodeRefKind.TAG) StackIcons.Sell else StackIcons.GitBranch, contentDescription = null)
        },
        value = if (reference == null) null else stringResource(Res.string.code_home_switch_branch),
        onClick = { actions.onOpen(HomeDestination.BRANCHES) },
        enabled = reference != null,
        position = RowPosition(0, 3),
    )
    MenuRow(StackIcons.Code, stringResource(Res.string.code_files_code), null, RowPosition(1, 3), reference != null) {
        actions.onOpen(HomeDestination.FILES)
    }
    MenuRow(StackIcons.History, stringResource(Res.string.code_menu_commits), null, RowPosition(2, 3), reference != null) {
        actions.onOpen(HomeDestination.COMMITS)
    }
}

@Composable
private fun MenuRow(
    icon: DrawableResource,
    title: String,
    value: String?,
    position: RowPosition,
    isEnabled: Boolean = true,
    onClick: () -> Unit,
) =
    StackListRow(
        title,
        value = value,
        leading = { StackIcon(icon, contentDescription = null) },
        onClick = onClick,
        enabled = isEnabled,
        position = position,
    )

@Composable
private fun LatestRunCard(state: RepositoryHomeState, isWriting: Boolean, actions: RepositoryHomeActions, onRestart: () -> Unit) {
    val reference = state.reference ?: return
    val run = state.run.value?.run
    StackCard(
        Modifier.padding(horizontal = screenMargin()).padding(top = Spacing.l),
        title = stringResource(Res.string.code_home_latest_run_on, reference.name),
    ) {
        when {
            run != null -> {
                Text(run.runName, style = MaterialTheme.typography.bodyLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.m), itemVerticalAlignment = Alignment.CenterVertically) {
                    CiLabel(run.pipelineStatus)
                    (run.finishedAt ?: run.startedAt)?.let {
                        Text(it.ago(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                FlowRow(Modifier.padding(top = Spacing.s), horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    if (run.pipelineStatus == CodePipelineStatus.FAILED) {
                        StackButton(stringResource(Res.string.code_write_restart_failed), onRestart, isBusy = isWriting)
                    }
                    StackButton(
                        stringResource(Res.string.code_home_view_run),
                        { actions.onOpenRun(run.id) },
                        emphasis = ButtonEmphasis.OUTLINED,
                    )
                }
            }

            state.run.isLoading -> {
                StackLoading(Modifier.fillMaxWidth().height(BLOCK_HEIGHT))
            }

            state.run.problem == null -> {
                val isTag = reference.kind == CodeRefKind.TAG
                Text(
                    stringResource(if (isTag) Res.string.code_home_no_runs_on_tag else Res.string.no_runs_on_this_branch_yet),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        state.run.problem?.let { ProblemRow(it, onRetry = actions.onRefresh) }
    }
}

@Composable
private fun HomeMenu(state: RepositoryHomeState, actions: RepositoryHomeActions) = Column(Modifier.padding(top = Spacing.l)) {
    val counts = state.counts
    val rows = listOfNotNull(
        MenuEntry(StackIcons.GitPullRequest, state.host.pullRequestsTitle, HomeDestination.PULL_REQUESTS, counts.pullRequests.open()),
        MenuEntry(StackIcons.Adjust, state.host.issuesTitle, HomeDestination.ISSUES, counts.issues.open()),
        MenuEntry(
            StackIcons.PlayCircle,
            state.host.runsTitle,
            HomeDestination.RUNS,
            if (counts.running > 0) pluralStringResource(Res.plurals.code_menu_running_count, counts.running, counts.running) else null,
        ),
        MenuEntry(StackIcons.Package2, Res.string.code_menu_releases, HomeDestination.RELEASES, counts.latestRelease)
            .takeIf { CodeHostCapability.RELEASES in state.host.capabilities },
        MenuEntry(StackIcons.GitBranch, Res.string.code_menu_branches, HomeDestination.BRANCHES),
        MenuEntry(StackIcons.Sell, Res.string.code_menu_tags, HomeDestination.TAGS),
        MenuEntry(StackIcons.Group, Res.string.code_menu_contributors, HomeDestination.CONTRIBUTORS, counts.contributors?.toString())
            .takeIf { CodeHostCapability.CONTRIBUTORS in state.host.capabilities },
    )
    rows.forEachIndexed { index, row ->
        MenuRow(row.icon, stringResource(row.title), row.value, RowPosition(index, rows.size)) { actions.onOpen(row.destination) }
    }
}

private class MenuEntry(val icon: DrawableResource, val title: StringResource, val destination: HomeDestination, val value: String? = null)

@Composable
private fun String?.open(): String? = this?.let { stringResource(Res.string.code_menu_open_count, it) }

/** The start of the README. It fades where it is cut. */
@Composable
private fun ReadmePreview(readme: RepositoryDocument, onOpen: () -> Unit) = Column(Modifier.padding(horizontal = screenMargin())) {
    val background = MaterialTheme.colorScheme.surface
    Box(Modifier.fillMaxWidth().heightIn(max = README_HEIGHT).clipToBounds()) {
        StackMarkdownBlocks(readme.blocks.take(README_BLOCKS), Modifier.wrapContentHeight(Alignment.Top, unbounded = true))
        Box(
            Modifier
                .matchParentSize()
                .background(Brush.verticalGradient(README_FADE_START to Color.Transparent, 1f to background)),
        )
    }
    StackButton(stringResource(Res.string.code_readme_read_full), onOpen, emphasis = ButtonEmphasis.TEXT)
}

@Composable
private fun RestartDialog(host: CodeHostKind, run: String, onConfirm: () -> Unit, onDismiss: () -> Unit) = if (host.restartsStages) {
    StackConfirmDialog(
        stringResource(Res.string.code_write_confirm_restart_failed_stages_title),
        stringResource(Res.string.code_write_confirm_failed_stages_of, run),
        stringResource(Res.string.code_write_confirm_restart_failed_stages_button),
        onConfirm,
        onDismiss,
    )
} else {
    StackConfirmDialog(
        stringResource(Res.string.code_write_confirm_restart_failed_title),
        stringResource(Res.string.code_write_confirm_failed_jobs_of, run),
        stringResource(Res.string.code_write_confirm_restart_failed_jobs_button),
        onConfirm,
        onDismiss,
    )
}

private val TWO_COLUMNS = 840.dp
private val BLOCK_HEIGHT = 72.dp
private val README_HEIGHT = 340.dp
private const val README_FADE_START = 0.7f
private const val README_BLOCKS = 6

// Previews

private val previewRepository = CodeRepository(
    CodeHostKind.GITHUB,
    "1",
    "northwind-labs/trailhead-ios",
    "trailhead-ios",
    "main",
    "https://github.com/northwind-labs/trailhead-ios",
    CodeRepositoryVisibility.PRIVATE,
    summary = "Offline hiking maps and GPS.",
)

private val previewHome = RepositoryHomeState(
    CodeHostKind.GITHUB,
    Part(previewRepository, isLoading = false),
    extras = CodeRepositoryExtras(
        128,
        14,
        5,
        "MIT",
        "https://trailhead.example",
        isStarred = true,
        isWatching = true,
        forkedFrom = "trail-guild/trailhead",
    ),
    reference = CodeRef("main", CodeRefKind.BRANCH),
    run = Part(
        RepositoryHomeState.LatestRun(
            CodePipelineRun(
                "1",
                "UI Tests",
                state = CodePipelineState.COMPLETED,
                conclusion = CodePipelineConclusion.FAILED,
                rawStatus = "completed",
                runNumber = "51",
                finishedAt = Clock.System.now(),
            ),
        ),
        isLoading = false,
    ),
    commits = Part(previewCommits, isLoading = false),
    readme = RepositoryDocument("README.md", MarkdownParser.parse("# Trailhead\n\nMaps that work **offline**.\n\n- Tiles\n- Routes")),
    counts = HomeCounts("7", "30+", 2, "v2.6.0", 5),
)

@Composable
private fun PreviewHome(state: RepositoryHomeState) =
    PreviewTheme {
        RepositoryHomeScreen(
            "trailhead-ios",
            state,
            isWriting = false,
            RepositoryHomeActions(),
            {},
            rememberStackSnackbarState(),
        )
    }

@StackScreenPreview
@Composable
private fun RepositoryHomePreview() = PreviewHome(previewHome)

@StackScreenPreview
@Composable
private fun RepositoryHomeAzurePreview() = PreviewHome(
    previewHome.copy(
        host = CodeHostKind.AZURE_DEV_OPS,
        extras = null,
        run = Part(value = null, isLoading = false, problem = Problem(UiText.Plain("No connection."))),
        commits = Part(emptyList(), isLoading = false),
        readme = null,
    ),
)

@StackScreenPreview
@Composable
private fun RepositoryGonePreview() =
    PreviewHome(
        RepositoryHomeState(CodeHostKind.GITHUB, Part(isLoading = false, problem = Problem(UiText.Plain("This repository is gone.")))),
    )
