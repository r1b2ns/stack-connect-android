package one.zerosixteen.stackconnect.feature.code.list

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.unit.dp
import one.zerosixteen.stackconnect.core.catalog.label
import one.zerosixteen.stackconnect.core.catalog.messages
import one.zerosixteen.stackconnect.core.catalog.tone
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.ScreenKind
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFilterChips
import one.zerosixteen.stackconnect.core.designsystem.component.StackIconButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackLargeTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlaceholderRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSkeletonRows
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackSwipeRow
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeRepositorySearchSort
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.providers.AccountIssue
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.account_settings
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.code_feed_bell
import one.zerosixteen.stackconnect.core.resources.code_feed_bell_unread
import one.zerosixteen.stackconnect.core.resources.code_repositories_empty_starred
import one.zerosixteen.stackconnect.core.resources.code_repositories_empty_watching
import one.zerosixteen.stackconnect.core.resources.code_repositories_favorites_footer_azure
import one.zerosixteen.stackconnect.core.resources.code_repositories_favorites_footer_github
import one.zerosixteen.stackconnect.core.resources.code_repositories_favorites_footer_gitlab
import one.zerosixteen.stackconnect.core.resources.code_repositories_footer_mine_azure
import one.zerosixteen.stackconnect.core.resources.code_repositories_footer_mine_github
import one.zerosixteen.stackconnect.core.resources.code_repositories_footer_mine_gitlab
import one.zerosixteen.stackconnect.core.resources.code_repositories_footer_starred_github
import one.zerosixteen.stackconnect.core.resources.code_repositories_footer_starred_gitlab
import one.zerosixteen.stackconnect.core.resources.code_repositories_footer_watching_github
import one.zerosixteen.stackconnect.core.resources.code_repositories_footer_watching_gitlab
import one.zerosixteen.stackconnect.core.resources.code_repositories_not_imported_title
import one.zerosixteen.stackconnect.core.resources.code_repositories_stop_importing_action
import one.zerosixteen.stackconnect.core.resources.code_repositories_stop_importing_confirm_message
import one.zerosixteen.stackconnect.core.resources.code_repositories_stop_importing_confirm_title
import one.zerosixteen.stackconnect.core.resources.every_repository_of_this_account_is
import one.zerosixteen.stackconnect.core.resources.hidden_repositories
import one.zerosixteen.stackconnect.core.resources.hide_item_action_hide
import one.zerosixteen.stackconnect.core.resources.no_repositories
import one.zerosixteen.stackconnect.core.resources.pin_item_action_pin
import one.zerosixteen.stackconnect.core.resources.pin_item_action_unpin
import one.zerosixteen.stackconnect.core.resources.pin_item_section_pinned
import one.zerosixteen.stackconnect.core.resources.refresh
import one.zerosixteen.stackconnect.core.resources.repositories_1e32
import one.zerosixteen.stackconnect.core.resources.syncing_repositories
import one.zerosixteen.stackconnect.core.resources.this_token_doesnt_reach_any_repository
import one.zerosixteen.stackconnect.core.resources.update_token
import one.zerosixteen.stackconnect.feature.code.browsing.RepositoryItem
import one.zerosixteen.stackconnect.feature.code.browsing.RepositoryRow
import one.zerosixteen.stackconnect.feature.code.browsing.previewRepositories
import one.zerosixteen.stackconnect.feature.code.common.Problem
import one.zerosixteen.stackconnect.feature.code.common.ProblemRow
import one.zerosixteen.stackconnect.feature.code.common.ProblemState
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

internal class RepositoryListActions(
    val onBack: () -> Unit = {},
    val onOpen: (String) -> Unit = {},
    val onOpenFeed: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onOpenHidden: () -> Unit = {},
    val onOpenNotImported: () -> Unit = {},
    val onUpdateToken: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onShowScope: (RepositoryScope) -> Unit = {},
    val onRowShown: (String) -> Unit = {},
    val onTogglePin: (RepositoryRow) -> Unit = {},
    val onHide: (String) -> Unit = {},
    val onStopImporting: (String) -> Unit = {},
    val onSearch: (String) -> Unit = {},
    val onSort: (CodeRepositorySearchSort) -> Unit = {},
    val onRetrySearch: () -> Unit = {},
    val onMoreResults: () -> Unit = {},
)

/** @param selectedId the repository open in the pane beside the list. */
@Composable
internal fun RepositoryListScreen(
    state: RepositoryListState,
    search: HostSearchState,
    actions: RepositoryListActions,
    snackbar: StackSnackbarState,
    modifier: Modifier = Modifier,
    selectedId: String? = null,
) {
    var leaving by remember { mutableStateOf<RepositoryRow?>(null) }
    val feedLabel = stringResource(Res.string.code_feed_bell)
    val unread = stringResource(Res.string.code_feed_bell_unread, state.unread)
    StackScaffold(
        topBar = { behavior ->
            StackLargeTopAppBar(
                state.accountName,
                behavior,
                onBack = actions.onBack,
                actions = listOfNotNull(
                    StackAction(
                        if (state.unread > 0) "$feedLabel, $unread" else feedLabel,
                        StackIcons.NotificationsFilled,
                        badgeCount = state.unread,
                        onClick = actions.onOpenFeed,
                    ).takeIf { state.showsFeed },
                    StackAction(stringResource(Res.string.account_settings), StackIcons.Settings, onClick = actions.onOpenSettings),
                ),
                menu = listOf(listOf(StackAction(stringResource(Res.string.refresh), StackIcons.Refresh, onClick = actions.onRefresh))),
            )
        },
        modifier = modifier,
        kind = ScreenKind.TOP_LEVEL,
        snackbar = snackbar,
        syncLabel = stringResource(Res.string.syncing_repositories).takeIf { state.isSyncing && !state.isLoading },
    ) { padding ->
        StackPullToRefresh(state.isSyncing && !state.isLoading, actions.onRefresh) {
            when {
                state.isLoading -> StackSkeletonRows(Modifier.padding(padding))
                state.isEmpty && state.problem != null -> ListFailed(state, state.problem, actions, padding)
                state.isEmpty -> NoRepositories(state, actions, padding)
                else -> Repositories(state, search, actions, padding, selectedId, onStopImporting = { leaving = it })
            }
        }
    }
    leaving?.let { row ->
        StackConfirmDialog(
            title = stringResource(Res.string.code_repositories_stop_importing_confirm_title, row.name),
            message = stringResource(Res.string.code_repositories_stop_importing_confirm_message),
            confirmText = stringResource(Res.string.code_repositories_stop_importing_action),
            onConfirm = {
                leaving = null
                actions.onStopImporting(row.id)
            },
            onDismiss = { leaving = null },
            isDestructive = true,
        )
    }
}

@Composable
private fun ListFailed(state: RepositoryListState, problem: Problem, actions: RepositoryListActions, padding: PaddingValues) =
    ProblemState(problem, actions.onRefresh, actions.onUpdateToken, Modifier.padding(padding)) {
        if (state.hasHidden) {
            StackButton(stringResource(Res.string.hidden_repositories), actions.onOpenHidden, emphasis = ButtonEmphasis.TEXT)
        }
    }

@Composable
private fun NoRepositories(state: RepositoryListState, actions: RepositoryListActions, padding: PaddingValues) = StackEmptyState(
    stringResource(Res.string.no_repositories),
    Modifier.padding(padding),
    message = stringResource(
        if (state.hasHidden) Res.string.every_repository_of_this_account_is else Res.string.this_token_doesnt_reach_any_repository,
    ),
    icon = StackIcons.FolderFilled,
    actionText = stringResource(Res.string.hidden_repositories).takeIf { state.hasHidden },
    onAction = actions.onOpenHidden,
)

@Composable
private fun Repositories(
    state: RepositoryListState,
    search: HostSearchState,
    actions: RepositoryListActions,
    padding: PaddingValues,
    selectedId: String?,
    onStopImporting: (RepositoryRow) -> Unit,
) {
    val rows = state.rows.filterNot { row -> row.isPinned && state.pinned.any { it.id == row.id } }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = Spacing.xl)) {
        item(key = "search", contentType = "search") { RepositorySearch(state, search, actions) }
        if (state.issues.isNotEmpty()) item(key = "issue") { IssueCard(state.issues, actions.onUpdateToken) }
        if (state.issue == null) state.problem?.let { item(key = "problem") { ListProblem(it, actions) } }
        if (state.scopes.isNotEmpty()) {
            item(key = "scopes") {
                val texts = state.scopes.associateWith { scope ->
                    listOfNotNull(stringResource(scope.title), state.counts[scope]?.toString()).joinToString(" · ")
                }
                StackFilterChips(state.scopes, state.scope, { texts.getValue(it) }, actions.onShowScope)
            }
        }
        if (state.pinned.isNotEmpty()) {
            item(key = "pinned", contentType = "header") { StackSectionHeader(stringResource(Res.string.pin_item_section_pinned)) }
            stackGroup(state.pinned, key = {
                "pinned ${it.id}"
            }) { row, position -> ListedRepository(row, position, actions, selectedId, onStopImporting) }
            item(key = "pinned footer", contentType = "footer") { StackSectionFooter(stringResource(pinnedFooter(state.host))) }
        }
        item(key = "scope", contentType = "header") {
            StackSectionHeader(stringResource(if (state.scope == RepositoryScope.MINE) Res.string.repositories_1e32 else state.scope.title))
        }
        stackGroup(rows, key = RepositoryRow::id) { row, position -> ListedRepository(row, position, actions, selectedId, onStopImporting) }
        if (state.rows.isEmpty()) item(key = "nothing") { NothingInScope(state, actions) }
        if (state.scopeProblem != null && state.rows.isNotEmpty()) {
            item(key = "scope problem") { ProblemRow(state.scopeProblem, Modifier.padding(horizontal = screenMargin()), actions.onRefresh) }
        }
        item(key = "scope footer", contentType = "footer") {
            StackSectionFooter(listOfNotNull(stringResource(scopeFooter(state.scope, state.host)), state.location).joinToString("\n"))
        }
        item(key = "links") { Links(state, actions) }
    }
}

@Composable
private fun Links(state: RepositoryListState, actions: RepositoryListActions) = Column(Modifier.padding(top = Spacing.l)) {
    val count = if (state.importsSubset) 2 else 1
    StackListRow(
        stringResource(Res.string.hidden_repositories),
        leading = { StackIcon(StackIcons.VisibilityOff, contentDescription = null) },
        onClick = actions.onOpenHidden,
        position = RowPosition(0, count),
    )
    if (state.importsSubset) {
        StackListRow(
            stringResource(Res.string.code_repositories_not_imported_title),
            leading = { StackIcon(StackIcons.DownloadForOffline, contentDescription = null) },
            onClick = actions.onOpenNotImported,
            position = RowPosition(1, count),
        )
    }
}

@Composable
private fun ListProblem(problem: Problem, actions: RepositoryListActions) = Column(Modifier.padding(horizontal = screenMargin())) {
    ProblemRow(problem)
    if (problem.needsToken) {
        StackButton(stringResource(Res.string.update_token), actions.onUpdateToken, emphasis = ButtonEmphasis.TEXT)
    }
}

@Composable
private fun NothingInScope(state: RepositoryListState, actions: RepositoryListActions) = when {
    state.isScopeLoading -> {
        StackLoading(Modifier.height(LOADING_HEIGHT))
    }

    state.scopeProblem != null -> {
        ProblemRow(state.scopeProblem, Modifier.padding(horizontal = screenMargin()), actions.onRefresh)
    }

    else -> {
        StackPlaceholderRow(
            stringResource(
                when {
                    state.scope == RepositoryScope.WATCHING -> Res.string.code_repositories_empty_watching
                    state.scope == RepositoryScope.STARRED -> Res.string.code_repositories_empty_starred
                    state.hasHidden -> Res.string.every_repository_of_this_account_is
                    else -> Res.string.this_token_doesnt_reach_any_repository
                },
            ),
            Modifier.padding(horizontal = screenMargin()),
        )
    }
}

@Composable
private fun IssueCard(issues: List<AccountIssue>, onUpdateToken: () -> Unit) = StackMessageCard(
    issues.messages(),
    Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s),
    title = issues
        .first()
        .label.text
        .asString(),
    tone = issues.first().label.tone,
    actions = if (issues.first().isDisconnected) {
        { StackButton(stringResource(Res.string.update_token), onUpdateToken, emphasis = ButtonEmphasis.TEXT) }
    } else {
        null
    },
)

@Composable
private fun ListedRepository(
    row: RepositoryRow,
    position: RowPosition,
    actions: RepositoryListActions,
    selectedId: String?,
    onStopImporting: (RepositoryRow) -> Unit,
) {
    LaunchedEffect(row.id) { actions.onRowShown(row.id) }
    val pin = StackAction(
        stringResource(if (row.isPinned) Res.string.pin_item_action_unpin else Res.string.pin_item_action_pin),
        if (row.isPinned) StackIcons.KeepOff else StackIcons.Keep,
    ) { actions.onTogglePin(row) }
    val hide = StackAction(stringResource(Res.string.hide_item_action_hide), StackIcons.VisibilityOff) { actions.onHide(row.id) }
    val leave = StackAction(stringResource(Res.string.code_repositories_stop_importing_action), StackIcons.Remove, isDestructive = true) {
        onStopImporting(row)
    }
    StackSwipeRow(endAction = hide.takeIf { row.isImported }) {
        RepositoryItem(
            row,
            onOpen = { actions.onOpen(row.id) },
            position = position,
            isSelected = selectedId?.let { it == row.id },
            actions = if (row.isImported) listOf(listOf(pin, hide), listOf(leave)) else listOf(listOf(pin)),
            trailing = {
                StackIconButton(
                    if (row.isPinned) StackIcons.KeepFilled else StackIcons.Keep,
                    pin.label,
                    pin.onClick,
                    tint = if (row.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
        )
    }
}

private fun pinnedFooter(host: CodeHostKind) = when (host) {
    CodeHostKind.GITHUB -> Res.string.code_repositories_favorites_footer_github
    CodeHostKind.GITLAB -> Res.string.code_repositories_favorites_footer_gitlab
    else -> Res.string.code_repositories_favorites_footer_azure
}

private fun scopeFooter(scope: RepositoryScope, host: CodeHostKind): StringResource {
    val isGitLab = host == CodeHostKind.GITLAB
    return when (scope) {
        RepositoryScope.MINE -> {
            when (host) {
                CodeHostKind.GITLAB -> Res.string.code_repositories_footer_mine_gitlab
                CodeHostKind.AZURE_DEV_OPS -> Res.string.code_repositories_footer_mine_azure
                else -> Res.string.code_repositories_footer_mine_github
            }
        }

        RepositoryScope.WATCHING -> {
            if (isGitLab) Res.string.code_repositories_footer_watching_gitlab else Res.string.code_repositories_footer_watching_github
        }

        RepositoryScope.STARRED -> {
            if (isGitLab) Res.string.code_repositories_footer_starred_gitlab else Res.string.code_repositories_footer_starred_github
        }
    }
}

private val LOADING_HEIGHT = 120.dp

// Previews

private val previewState = RepositoryListState(
    "Northwind Labs",
    CodeHostKind.GITHUB,
    scopes = RepositoryScope.entries,
    counts = mapOf(RepositoryScope.MINE to 3, RepositoryScope.STARRED to 5),
    isLoading = false,
    pinned = previewRepositories.take(1),
    rows = previewRepositories,
    importsSubset = true,
    showsFeed = true,
    unread = 4,
)

@Composable
private fun PreviewList(state: RepositoryListState) =
    PreviewTheme { RepositoryListScreen(state, HostSearchState(), RepositoryListActions(), rememberStackSnackbarState()) }

@StackScreenPreview
@Composable
private fun RepositoryListPreview() = PreviewList(previewState)

@StackScreenPreview
@Composable
private fun RepositoryListFailedPreview() =
    PreviewList(
        RepositoryListState("Northwind Labs", isLoading = false, problem = Problem(UiText.Plain("No connection."), needsToken = true)),
    )

@StackScreenPreview
@Composable
private fun NoRepositoriesPreview() = PreviewList(RepositoryListState("Northwind Labs", CodeHostKind.AZURE_DEV_OPS, isLoading = false))
