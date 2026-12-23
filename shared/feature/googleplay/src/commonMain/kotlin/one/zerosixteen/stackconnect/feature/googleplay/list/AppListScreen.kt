package one.zerosixteen.stackconnect.feature.googleplay.list

import androidx.compose.foundation.layout.Arrangement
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
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.catalog.label
import one.zerosixteen.stackconnect.core.catalog.tone
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackSearch
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackIconButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackMenu
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoticeRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSkeletonRows
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLine
import one.zerosixteen.stackconnect.core.designsystem.component.StackSwipeRow
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackAppIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearch
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearchBar
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseLifecycleState
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseSummaryModel
import one.zerosixteen.stackconnect.core.providers.AccountIssue
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.add_app
import one.zerosixteen.stackconnect.core.resources.added_manually
import one.zerosixteen.stackconnect.core.resources.all_apps
import one.zerosixteen.stackconnect.core.resources.android_more_options
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.couldnt_reach_google_play_check_your
import one.zerosixteen.stackconnect.core.resources.hidden_apps
import one.zerosixteen.stackconnect.core.resources.hide_item_action_hide
import one.zerosixteen.stackconnect.core.resources.no_apps
import one.zerosixteen.stackconnect.core.resources.no_apps_found_for_this_account
import one.zerosixteen.stackconnect.core.resources.pin_item_action_pin
import one.zerosixteen.stackconnect.core.resources.pin_item_action_unpin
import one.zerosixteen.stackconnect.core.resources.pin_item_section_pinned
import one.zerosixteen.stackconnect.core.resources.release_status_paused_google_play_api
import one.zerosixteen.stackconnect.core.resources.remove
import one.zerosixteen.stackconnect.core.resources.search_by_name_or_package
import one.zerosixteen.stackconnect.feature.googleplay.common.FailureState
import one.zerosixteen.stackconnect.feature.googleplay.common.InlineFailure
import one.zerosixteen.stackconnect.feature.googleplay.common.IssueCard
import one.zerosixteen.stackconnect.feature.googleplay.common.PlayFailure
import org.jetbrains.compose.resources.stringResource

internal class AppListActions(
    val onOpen: (String) -> Unit = {},
    val onTogglePin: (AppRow) -> Unit = {},
    val onHide: (AppRow) -> Unit = {},
    val onRemove: (AppRow) -> Unit = {},
    val onOpenHidden: () -> Unit = {},
    val onAdd: () -> Unit = {},
    val onReconnect: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onTap: (AnalyticsButton) -> Unit = {},
)

/** The apps of the account, below the bar and the tabs of the screen. @param selected the app open beside the list. */
@Composable
internal fun AppListTab(state: AppListState, actions: AppListActions, padding: PaddingValues, selected: String? = null) =
    StackPullToRefresh(state.isSyncing && !state.isLoading, actions.onRefresh) {
        when {
            state.isLoading -> StackSkeletonRows(Modifier.padding(padding))

            state.apps.isNotEmpty() -> AppRows(state, actions, padding, selected)

            state.failure != null && !state.hasHidden -> FailureState(
                state.failure,
                actions.onRefresh,
                Modifier.padding(padding),
                actions.onTap,
            )

            else -> NoApps(state, actions, padding)
        }
    }

@Composable
private fun NoApps(state: AppListState, actions: AppListActions, padding: PaddingValues) = Column(Modifier.padding(padding)) {
    IssueCard(state.issues, actions.onReconnect)
    StackEmptyState(
        stringResource(Res.string.no_apps),
        message = stringResource(Res.string.no_apps_found_for_this_account),
        icon = StackIcons.AppsFilled,
        actionText = stringResource(Res.string.add_app),
        onAction = actions.onAdd,
        extra = if (state.hasHidden) {
            { StackButton(stringResource(Res.string.hidden_apps), actions.onOpenHidden, emphasis = ButtonEmphasis.TEXT) }
        } else {
            null
        },
    )
}

@Composable
private fun AppRows(state: AppListState, actions: AppListActions, padding: PaddingValues, selected: String?) {
    val pinned = state.pinned
    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = Spacing.xl)) {
        item(key = "search", contentType = "search") { AppSearch(state.apps, actions.onOpen) }
        if (state.issues.isNotEmpty()) item(key = "issue") { IssueCard(state.issues, actions.onReconnect) }
        state.failure?.let { failure ->
            item(key = "failure") {
                InlineFailure(
                    failure,
                    Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s),
                    actions.onRefresh,
                    actions.onTap,
                )
            }
        }
        if (pinned.isNotEmpty()) {
            item(key = "pinned", contentType = "header") { StackSectionHeader(stringResource(Res.string.pin_item_section_pinned)) }
            stackGroup(pinned, key = AppRow::packageName) { row, position -> AppItem(row, position, state.canRemove, actions, selected) }
            item(key = "all", contentType = "header") { StackSectionHeader(stringResource(Res.string.all_apps)) }
        }
        stackGroup(state.others, key = AppRow::packageName) { row, position -> AppItem(row, position, state.canRemove, actions, selected) }
        state.pausedUntil?.let { time ->
            item(key = "quota") {
                StackNoticeRow(
                    stringResource(Res.string.release_status_paused_google_play_api, time),
                    Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s),
                    StackIcons.Schedule,
                )
            }
        }
        if (state.hasHidden) {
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
}

@Composable
private fun AppItem(row: AppRow, position: RowPosition, canRemove: Boolean, actions: AppListActions, selected: String?) {
    var isMenuOpen by remember { mutableStateOf(false) }
    val pin = StackAction(
        stringResource(if (row.isPinned) Res.string.pin_item_action_unpin else Res.string.pin_item_action_pin),
        if (row.isPinned) StackIcons.KeepOff else StackIcons.Keep,
    ) { actions.onTogglePin(row) }
    val menu = listOf(
        listOf(pin, StackAction(stringResource(Res.string.hide_item_action_hide), StackIcons.VisibilityOff) { actions.onHide(row) }),
        listOf(
            StackAction(stringResource(Res.string.remove), StackIcons.Delete, isDestructive = true) { actions.onRemove(row) },
        ).takeIf { row.isManual && canRemove }.orEmpty(),
    ).filter { it.isNotEmpty() }
    StackSwipeRow(endAction = pin) {
        Box {
            StackRow(
                action = RowAction.Click(selected?.let { it == row.packageName }) { actions.onOpen(row.packageName) },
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
                supporting = { AppLines(row) },
                onLongClick = { isMenuOpen = true },
                onLongClickLabel = stringResource(Res.string.android_more_options),
                name = row.name,
            ) { Text(row.name) }
            Box(Modifier.align(Alignment.BottomStart).padding(start = screenMargin() + Spacing.l)) {
                StackMenu(isMenuOpen, onDismiss = { isMenuOpen = false }, menu)
            }
        }
    }
}

@Composable
private fun AppLines(row: AppRow) = Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
    if (row.lines.isEmpty() && row.hasName) Text(row.packageName)
    row.lines.forEach { line ->
        StackStatusLine("${line.track.asString()} · ${line.label.text.asString()}", line.label.tone, detail = line.version)
    }
    if (row.isManual) Text(stringResource(Res.string.added_manually))
}

@Composable
private fun AppSearch(apps: List<AppRow>, onOpen: (String) -> Unit) {
    val query = rememberTextFieldState()
    StackSearchBar(query, stringResource(Res.string.search_by_name_or_package), Modifier.padding(vertical = Spacing.s)) { close ->
        val text = query.text.trim().toString()
        val found = StackSearch.filter(apps, text) { listOf(it.name, it.packageName) }
        TrackSearch(text, found.size)
        if (found.isEmpty()) {
            StackNoResults(text)
        } else {
            LazyColumn {
                items(found, key = AppRow::packageName) { row ->
                    StackRow(
                        action = RowAction.Click {
                            close()
                            onOpen(row.packageName)
                        },
                        leading = { StackAppIcon(row.iconUrl, size = ICON) },
                        supporting = { AppLines(row) },
                    ) { Text(row.name) }
                }
            }
        }
    }
}

private val ICON = 44.dp

// Previews

internal val previewApps = listOf(
    AppRow(
        "com.northwind.trailhead",
        "Trailhead",
        lines = trackLines(
            listOf(
                GooglePlayReleaseSummaryModel("production", "4.2.0 (4210)", GooglePlayReleaseLifecycleState.Published, listOf("4210")),
                GooglePlayReleaseSummaryModel("beta", "4.3.0-beta2 (4302)", GooglePlayReleaseLifecycleState.InReview, listOf("4302")),
            ),
        ),
        isPinned = true,
    ),
    AppRow("com.northwind.ledger", "Ledger Pocket"),
    AppRow("com.northwind.internal", "com.northwind.internal", isManual = true),
)

private val previewList = AppListState("Northwind Play", isLoading = false, canRemove = true, apps = previewApps)

@Composable
private fun PreviewList(state: AppListState) = PreviewTheme { AppListTab(state, AppListActions(), PaddingValues()) }

@StackScreenPreview
@Composable
private fun AppListPreview() = PreviewList(previewList)

@StackScreenPreview
@Composable
private fun PausedAppListPreview() = PreviewList(
    previewList.copy(
        issues = listOf(AccountIssue.SIGN_IN_EXPIRED),
        pausedUntil = "14:35",
        hasHidden = true,
        failure = PlayFailure(UiText.of(Res.string.couldnt_reach_google_play_check_your)),
    ),
)

@StackScreenPreview
@Composable
private fun NoAppsPreview() = PreviewList(AppListState(isLoading = false, hasHidden = true))

@StackScreenPreview
@Composable
private fun LoadingAppsPreview() = PreviewList(AppListState())
