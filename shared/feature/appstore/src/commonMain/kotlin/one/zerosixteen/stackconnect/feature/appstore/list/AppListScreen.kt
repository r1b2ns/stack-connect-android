package one.zerosixteen.stackconnect.feature.appstore.list

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.unit.dp
import one.zerosixteen.stackconnect.core.catalog.label
import one.zerosixteen.stackconnect.core.catalog.messages
import one.zerosixteen.stackconnect.core.catalog.tone
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackSearch
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.ScreenKind
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackIconButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackLargeTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackMenu
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSkeletonRows
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackSwipeRow
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackAppIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearchBar
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.model.kind
import one.zerosixteen.stackconnect.core.providers.AccountIssue
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.account_settings
import one.zerosixteen.stackconnect.core.resources.all_apps
import one.zerosixteen.stackconnect.core.resources.android_app_list_tip
import one.zerosixteen.stackconnect.core.resources.android_more_options
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.hidden_apps
import one.zerosixteen.stackconnect.core.resources.hide_item_action_hide
import one.zerosixteen.stackconnect.core.resources.in_review_2677
import one.zerosixteen.stackconnect.core.resources.no_apps
import one.zerosixteen.stackconnect.core.resources.no_apps_found_for_this_account
import one.zerosixteen.stackconnect.core.resources.phased_release_of_7_days
import one.zerosixteen.stackconnect.core.resources.pin_item_action_pin
import one.zerosixteen.stackconnect.core.resources.pin_item_action_unpin
import one.zerosixteen.stackconnect.core.resources.pin_item_section_pinned
import one.zerosixteen.stackconnect.core.resources.quick_actions
import one.zerosixteen.stackconnect.core.resources.re_import_file
import one.zerosixteen.stackconnect.core.resources.reconnect_account
import one.zerosixteen.stackconnect.core.resources.refresh
import one.zerosixteen.stackconnect.core.resources.search_by_name_or_bundle_id
import one.zerosixteen.stackconnect.core.resources.sign_in_again
import one.zerosixteen.stackconnect.core.resources.syncing_apps
import one.zerosixteen.stackconnect.core.resources.users
import one.zerosixteen.stackconnect.core.resources.waiting_for_review
import one.zerosixteen.stackconnect.feature.appstore.common.StateLine
import one.zerosixteen.stackconnect.feature.appstore.common.StateLines
import org.jetbrains.compose.resources.stringResource

internal class AppListActions(
    val onBack: () -> Unit = {},
    val onOpen: (String) -> Unit = {},
    val onTogglePin: (String) -> Unit = {},
    val onHide: (String) -> Unit = {},
    val onOpenHidden: () -> Unit = {},
    val onOpenUsers: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onReconnect: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onDismissTip: () -> Unit = {},
)

/** @param selectedId the app open in the pane beside the list. */
@Composable
internal fun AppListScreen(
    state: AppListState,
    actions: AppListActions,
    snackbar: StackSnackbarState,
    modifier: Modifier = Modifier,
    selectedId: String? = null,
) {
    StackScaffold(
        topBar = { behavior ->
            StackLargeTopAppBar(
                state.accountName,
                behavior,
                onBack = actions.onBack,
                actions = listOfNotNull(
                    StackAction(stringResource(Res.string.users), StackIcons.Group, onClick = actions.onOpenUsers)
                        .takeIf { state.canViewUsers },
                    StackAction(stringResource(Res.string.account_settings), StackIcons.Settings, onClick = actions.onOpenSettings),
                ),
                menu = listOf(
                    listOf(
                        StackAction(stringResource(Res.string.refresh), StackIcons.Refresh, onClick = actions.onRefresh),
                        StackAction(stringResource(Res.string.hidden_apps), StackIcons.VisibilityOff, onClick = actions.onOpenHidden),
                    ),
                ),
            )
        },
        modifier = modifier,
        kind = ScreenKind.TOP_LEVEL,
        snackbar = snackbar,
        syncLabel = stringResource(Res.string.syncing_apps).takeIf { state.isSyncing && !state.isLoading },
    ) { padding ->
        StackPullToRefresh(state.isSyncing, actions.onRefresh) {
            when {
                state.isLoading -> StackSkeletonRows(Modifier.padding(padding))
                state.apps.isEmpty() -> NoApps(state, actions, padding)
                else -> AppRows(state, actions, padding, selectedId)
            }
        }
    }
}

@Composable
private fun NoApps(state: AppListState, actions: AppListActions, padding: PaddingValues) = Column(Modifier.padding(padding)) {
    IssueCard(state.issues, actions.onReconnect)
    StackEmptyState(
        stringResource(Res.string.no_apps),
        message = state.syncError?.takeIf { state.issue == null } ?: stringResource(Res.string.no_apps_found_for_this_account),
        icon = StackIcons.AppsFilled,
        actionText = stringResource(Res.string.hidden_apps),
        onAction = actions.onOpenHidden,
    )
}

@Composable
private fun AppRows(state: AppListState, actions: AppListActions, padding: PaddingValues, selectedId: String?) {
    val pinned = state.pinned
    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = Spacing.xl)) {
        item(key = "search", contentType = "search") {
            AppSearch(state.apps, stringResource(Res.string.search_by_name_or_bundle_id), actions.onOpen)
        }
        if (state.issues.isNotEmpty()) item(key = "issue") { IssueCard(state.issues, actions.onReconnect) }
        if (state.showsTip) {
            item(key = "tip") {
                StackMessageCard(
                    stringResource(Res.string.android_app_list_tip),
                    Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s),
                    title = stringResource(Res.string.quick_actions),
                    icon = StackIcons.TouchApp,
                    onDismiss = actions.onDismissTip,
                )
            }
        }
        if (pinned.isNotEmpty()) {
            item(key = "pinned", contentType = "header") { StackSectionHeader(stringResource(Res.string.pin_item_section_pinned)) }
            stackGroup(pinned, key = AppRow::id) { row, position -> AppItem(row, position, actions, selectedId, Modifier) }
            item(key = "all", contentType = "header") { StackSectionHeader(stringResource(Res.string.all_apps)) }
        }
        stackGroup(state.others, key = AppRow::id) { row, position -> AppItem(row, position, actions, selectedId, Modifier) }
        item(key = "hidden") {
            StackListRow(
                stringResource(Res.string.hidden_apps),
                Modifier.padding(top = Spacing.l),
                leading = { StackIcon(StackIcons.VisibilityOff, contentDescription = null) },
                onClick = actions.onOpenHidden,
                position = RowPosition(0, 1),
            )
        }
    }
}

@Composable
private fun IssueCard(issues: List<AccountIssue>, onReconnect: () -> Unit) {
    val issue = issues.firstOrNull() ?: return
    val action = when (issue) {
        AccountIssue.SIGN_IN_EXPIRED -> stringResource(Res.string.sign_in_again)
        AccountIssue.SHARE_EXPIRED -> stringResource(Res.string.re_import_file)
        AccountIssue.MISSING_CREDENTIALS -> stringResource(Res.string.reconnect_account)
        else -> null
    }
    StackMessageCard(
        issues.messages(),
        Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s),
        title = issue.label.text.asString(),
        tone = issue.label.tone,
        actions = action?.let { { StackButton(it, onReconnect, emphasis = ButtonEmphasis.TEXT) } },
    )
}

@Composable
private fun AppItem(row: AppRow, position: RowPosition, actions: AppListActions, selectedId: String?, modifier: Modifier) {
    var isMenuOpen by remember { mutableStateOf(false) }
    val pin = StackAction(
        stringResource(if (row.isPinned) Res.string.pin_item_action_unpin else Res.string.pin_item_action_pin),
        if (row.isPinned) StackIcons.KeepOff else StackIcons.Keep,
    ) { actions.onTogglePin(row.id) }
    val hide = StackAction(stringResource(Res.string.hide_item_action_hide), StackIcons.VisibilityOff) { actions.onHide(row.id) }
    StackSwipeRow(modifier, endAction = hide) {
        Box {
            StackRow(
                action = RowAction.Click(selectedId?.let { it == row.id }) { actions.onOpen(row.id) },
                position = position,
                leading = { StackAppIcon(row.iconUrl, size = ICON) },
                trailing = {
                    StackIconButton(
                        if (row.isPinned) StackIcons.KeepFilled else StackIcons.Keep,
                        pin.label,
                        pin.onClick,
                        tint = if (row.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                supporting = { AppStates(row) },
                onLongClick = { isMenuOpen = true },
                onLongClickLabel = stringResource(Res.string.android_more_options),
                name = row.name,
            ) { Text(row.name) }
            Box(Modifier.align(Alignment.BottomStart).padding(start = screenMargin() + Spacing.l)) {
                StackMenu(isMenuOpen, onDismiss = { isMenuOpen = false }, listOf(listOf(pin, hide)))
            }
        }
    }
}

@Composable
internal fun AppStates(row: AppRow) = if (row.lines.isEmpty()) Text(row.identifier) else StateLines(row.lines)

/** Finds by name or identifier. Case does not count, accents do. */
@Composable
internal fun AppSearch(apps: List<AppRow>, hint: String, onOpen: (String) -> Unit) {
    val query = rememberTextFieldState()
    StackSearchBar(query, hint, Modifier.padding(bottom = Spacing.s)) { close ->
        val text = query.text.trim().toString()
        val found = apps.filter { it.name.contains(text, ignoreCase = true) || it.identifier.contains(text, ignoreCase = true) }
        TrackSearch(text, found.size)
        if (found.isEmpty()) {
            StackNoResults(text)
        } else {
            LazyColumn {
                items(found, key = AppRow::id) { row ->
                    StackRow(
                        action = RowAction.Click {
                            close()
                            onOpen(row.id)
                        },
                        leading = { StackAppIcon(row.iconUrl, size = ICON) },
                        supporting = { AppStates(row) },
                    ) { Text(row.name) }
                }
            }
        }
    }
}

internal val ICON = 44.dp

// Previews

internal val previewApps = listOf(
    AppRow(
        "1",
        "Trailhead",
        "com.northwind.trailhead",
        lines = listOf(StateLine(UiText.of(Res.string.phased_release_of_7_days, 3), StatusTone.SUCCESS, "4.2.0", AppPlatform.IOS)),
        isPinned = true,
    ),
    AppRow(
        "2",
        "Ledger Pocket",
        "com.northwind.ledger",
        lines = listOf(
            StateLine(UiText.of(Res.string.in_review_2677), StatusTone.WARNING, "2.8.0", AppPlatform.IOS),
            StateLine(UiText.of(Res.string.waiting_for_review), StatusTone.WARNING, "2.8.0", AppPlatform.MAC_OS),
        ),
    ),
    AppRow("3", "Lumen", "com.northwind.lumen"),
)

@Composable
private fun PreviewList(state: AppListState) = PreviewTheme { AppListScreen(state, AppListActions(), rememberStackSnackbarState()) }

private val previewList = AppListState("Northwind Labs", isLoading = false, canViewUsers = true, showsTip = true, apps = previewApps)

@StackScreenPreview
@Composable
private fun AppListPreview() = PreviewList(previewList)

@StackScreenPreview
@Composable
private fun AppListIssuePreview() = PreviewList(
    previewList.copy(issues = listOf(AccountIssue.SIGN_IN_EXPIRED), showsTip = false, isSyncing = true),
)

@StackScreenPreview
@Composable
private fun NoAppsPreview() = PreviewList(AppListState("Northwind Labs", isLoading = false))

@StackScreenPreview
@Composable
private fun LoadingAppsPreview() = PreviewList(AppListState("Northwind Labs"))
