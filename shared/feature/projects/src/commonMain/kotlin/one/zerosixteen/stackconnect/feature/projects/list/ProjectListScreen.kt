package one.zerosixteen.stackconnect.feature.projects.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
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
import one.zerosixteen.stackconnect.core.appstoreui.ProjectLookTile
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackSearch
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonSize
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.ScreenKind
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCountLabel
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFab
import one.zerosixteen.stackconnect.core.designsystem.component.StackLargeTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackMenu
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackOverflowMenu
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlaceholderRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackSwipeRow
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearch
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearchBar
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.StackProjectColor
import one.zerosixteen.stackconnect.core.navigation.OnTabReselected
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_more_options
import one.zerosixteen.stackconnect.core.resources.android_projects_tip
import one.zerosixteen.stackconnect.core.resources.android_reorder_projects
import one.zerosixteen.stackconnect.core.resources.create_project
import one.zerosixteen.stackconnect.core.resources.delete
import one.zerosixteen.stackconnect.core.resources.group_the_apps_firebase_projects_and
import one.zerosixteen.stackconnect.core.resources.new_project
import one.zerosixteen.stackconnect.core.resources.no_projects_yet
import one.zerosixteen.stackconnect.core.resources.projects_04e2
import one.zerosixteen.stackconnect.core.resources.projects_groups_delete
import one.zerosixteen.stackconnect.core.resources.projects_groups_empty
import one.zerosixteen.stackconnect.core.resources.projects_groups_empty_add_project
import one.zerosixteen.stackconnect.core.resources.projects_groups_empty_move_existing
import one.zerosixteen.stackconnect.core.resources.projects_groups_move
import one.zerosixteen.stackconnect.core.resources.projects_groups_new
import one.zerosixteen.stackconnect.core.resources.projects_groups_no_group
import one.zerosixteen.stackconnect.core.resources.projects_groups_rename_ellipsis
import one.zerosixteen.stackconnect.core.resources.projects_groups_reorder
import one.zerosixteen.stackconnect.core.resources.projects_tip_row_actions_title
import one.zerosixteen.stackconnect.core.resources.search_projects
import one.zerosixteen.stackconnect.core.sync.data.ProjectItemKind
import one.zerosixteen.stackconnect.core.sync.data.ProjectLook
import one.zerosixteen.stackconnect.feature.projects.common.icon
import one.zerosixteen.stackconnect.feature.projects.common.itemCount
import one.zerosixteen.stackconnect.feature.projects.common.title
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource

internal class ProjectListActions(
    val onOpen: (String) -> Unit = {},
    val onWindow: (ProjectListWindow) -> Unit = {},
    val onCloseTip: () -> Unit = {},
)

/** @param selectedId the project open in the pane beside the list */
@Composable
internal fun ProjectListScreen(
    state: ProjectListState,
    actions: ProjectListActions,
    snackbar: StackSnackbarState,
    modifier: Modifier = Modifier,
    selectedId: String? = null,
) {
    val list = rememberLazyListState()
    OnTabReselected { list.animateScrollToItem(0) }
    StackScaffold(
        topBar = { StackLargeTopAppBar(stringResource(Res.string.projects_04e2), it, menu = listMenu(state, actions)) },
        modifier = modifier,
        kind = ScreenKind.TOP_LEVEL,
        snackbar = snackbar,
        floatingActionButton = {
            // An empty list has its own button for it.
            if (!state.isLoading && !state.isEmpty) {
                StackFab(
                    stringResource(Res.string.new_project),
                    StackIcons.Add,
                    { actions.onWindow(ProjectListWindow.Editor(groupId = null)) },
                    isExtended = !list.canScrollBackward || list.lastScrolledBackward,
                )
            }
        },
    ) { padding ->
        when {
            state.isLoading -> StackLoading(Modifier.padding(padding))

            state.isEmpty -> StackEmptyState(
                title = stringResource(Res.string.no_projects_yet),
                modifier = Modifier.padding(padding),
                message = stringResource(Res.string.group_the_apps_firebase_projects_and),
                icon = StackIcons.Layers,
                actionText = stringResource(Res.string.create_project),
                onAction = { actions.onWindow(ProjectListWindow.Editor(groupId = null)) },
            )

            else -> ProjectList(state, actions, selectedId, list, padding)
        }
    }
}

@Composable
private fun listMenu(state: ProjectListState, actions: ProjectListActions): List<List<StackAction>> {
    fun entry(title: String, icon: DrawableResource, window: ProjectListWindow) = StackAction(title, icon) { actions.onWindow(window) }
    val newGroup = entry(stringResource(Res.string.projects_groups_new), StackIcons.Folder, ProjectListWindow.NewGroup())
    val groups = entry(stringResource(Res.string.projects_groups_reorder), StackIcons.SwapVert, ProjectListWindow.ReorderGroups)
    val projects = entry(stringResource(Res.string.android_reorder_projects), StackIcons.SwapVert, ProjectListWindow.ReorderProjects)
    val reordering = listOfNotNull(projects.takeIf { state.rows.size > 1 }, groups.takeIf { state.groups.size > 1 })
    return if (state.isLoading) emptyList() else listOf(listOf(newGroup), reordering).filter { it.isNotEmpty() }
}

@Composable
private fun ProjectList(
    state: ProjectListState,
    actions: ProjectListActions,
    selectedId: String?,
    list: LazyListState,
    padding: PaddingValues,
) = LazyColumn(Modifier.fillMaxSize(), list, padding.withExtra(bottom = ROOM_FOR_BUTTON)) {
    item(key = "search", contentType = "search") { ProjectSearch(state.rows, actions) }
    if (state.showsTip) item(key = "tip", contentType = "tip") { Tip(actions.onCloseTip) }
    val hasGroups = state.groups.isNotEmpty()
    state.sections.forEach { section ->
        val id = section.id ?: NO_GROUP
        if (hasGroups) {
            item(key = "header.$id", contentType = "header") { SectionHeader(section, actions, Modifier.animateItem()) }
        } else {
            item(key = "space", contentType = "space") { Box(Modifier.padding(top = Spacing.l)) }
        }
        if (section.rows.isEmpty()) {
            item(key = "empty.$id", contentType = "empty") {
                EmptyGroup(section, canMoveOthers = state.rows.isNotEmpty(), actions, Modifier.animateItem())
            }
        }
        items(section.rows.size, key = { section.rows[it].id }, contentType = { "project" }) { index ->
            val row = section.rows[index]
            ProjectListRow(
                row,
                RowPosition(index, section.rows.size),
                actions,
                selectedId?.let { it == row.id },
                Modifier.animateItem(),
            )
        }
    }
}

private const val NO_GROUP = "none"

/** The last row can scroll out from under the floating button. */
private val ROOM_FOR_BUTTON = Spacing.xxxl * 2

@Composable
private fun Tip(onClose: () -> Unit) = StackMessageCard(
    stringResource(Res.string.android_projects_tip),
    Modifier.padding(horizontal = screenMargin()).padding(top = Spacing.l),
    title = stringResource(Res.string.projects_tip_row_actions_title),
    icon = StackIcons.TouchApp,
    onDismiss = onClose,
)

@Composable
private fun SectionHeader(section: ProjectListSection, actions: ProjectListActions, modifier: Modifier = Modifier) {
    if (section.id == null) {
        StackSectionHeader(stringResource(Res.string.projects_groups_no_group), modifier)
        return
    }
    val menu = listOf(
        listOf(
            StackAction(stringResource(Res.string.projects_groups_rename_ellipsis), StackIcons.Edit) {
                actions.onWindow(ProjectListWindow.RenameGroup(section.id))
            },
            StackAction(stringResource(Res.string.new_project), StackIcons.Add) {
                actions.onWindow(ProjectListWindow.Editor(section.id))
            },
        ),
        listOf(
            StackAction(stringResource(Res.string.projects_groups_delete), StackIcons.Delete, isDestructive = true) {
                actions.onWindow(ProjectListWindow.DeleteGroup(section.id))
            },
        ),
    )
    StackSectionHeader(section.name.orEmpty(), modifier) { StackOverflowMenu(menu) }
}

@Composable
private fun EmptyGroup(section: ProjectListSection, canMoveOthers: Boolean, actions: ProjectListActions, modifier: Modifier = Modifier) {
    val groupId = section.id ?: return
    var isMenuOpen by remember { mutableStateOf(false) }
    StackPlaceholderRow(stringResource(Res.string.projects_groups_empty), modifier.padding(horizontal = screenMargin())) {
        Box {
            StackButton(
                stringResource(Res.string.projects_groups_empty_add_project),
                { if (canMoveOthers) isMenuOpen = true else actions.onWindow(ProjectListWindow.Editor(groupId)) },
                emphasis = ButtonEmphasis.TONAL,
                icon = StackIcons.Add,
            )
            StackMenu(
                isMenuOpen,
                onDismiss = { isMenuOpen = false },
                listOf(
                    listOf(
                        StackAction(stringResource(Res.string.new_project), StackIcons.Add) {
                            actions.onWindow(ProjectListWindow.Editor(groupId))
                        },
                        StackAction(stringResource(Res.string.projects_groups_empty_move_existing), StackIcons.Folder) {
                            actions.onWindow(ProjectListWindow.MoveInto(groupId))
                        },
                    ),
                ),
            )
        }
    }
}

@Composable
private fun ProjectListRow(
    row: ProjectRow,
    position: RowPosition,
    actions: ProjectListActions,
    isSelected: Boolean?,
    modifier: Modifier = Modifier,
) {
    var isMenuOpen by remember { mutableStateOf(false) }
    val move = StackAction(stringResource(Res.string.projects_groups_move), StackIcons.Folder) {
        actions.onWindow(ProjectListWindow.MoveProject(row.id))
    }
    val delete = StackAction(stringResource(Res.string.delete), StackIcons.Delete, isDestructive = true) {
        actions.onWindow(ProjectListWindow.DeleteProject(row.id))
    }
    Box(modifier) {
        StackSwipeRow(startAction = move, endAction = delete) {
            ProjectRowContent(
                row,
                position,
                RowAction.Click(isSelected) { actions.onOpen(row.id) },
                onLongClick = { isMenuOpen = true },
            )
        }
        // Under the text of the row, not at the edge of the window.
        Box(Modifier.align(Alignment.BottomStart).padding(start = screenMargin() + Spacing.l)) {
            StackMenu(isMenuOpen, onDismiss = { isMenuOpen = false }, listOf(listOf(move), listOf(delete)))
        }
    }
}

@Composable
private fun ProjectRowContent(row: ProjectRow, position: RowPosition?, action: RowAction, onLongClick: (() -> Unit)? = null) = StackRow(
    action = action,
    position = position,
    leading = { ProjectLookTile(row.look) },
    supporting = {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(itemCount(row.count))
            if (row.counts.isNotEmpty()) ItemCounts(row.counts)
        }
    },
    onLongClick = onLongClick,
    onLongClickLabel = stringResource(Res.string.android_more_options),
) { Text(row.name) }

@Composable
private fun ItemCounts(counts: Map<ProjectItemKind, Int>) =
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        counts.forEach { (kind, count) ->
            StackCountLabel(count, kind.title) {
                StackIcon(kind.icon, contentDescription = null, size = Sizes.iconInText, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

@Composable
private fun ProjectSearch(rows: List<ProjectRow>, actions: ProjectListActions) {
    val query = rememberTextFieldState()
    StackSearchBar(query, stringResource(Res.string.search_projects)) { close ->
        val text = query.text.toString()
        val found = StackSearch.filter(rows, text) { listOf(it.name) }
        TrackSearch(text, found.size)
        if (found.isEmpty()) {
            StackNoResults(text)
        } else {
            LazyColumn {
                stackGroup(found, key = ProjectRow::id) { row, _ ->
                    ProjectRowContent(
                        row,
                        position = null,
                        RowAction.Click {
                            close()
                            actions.onOpen(row.id)
                        },
                    )
                }
            }
        }
    }
}

// Previews

internal val previewProjects = listOf(
    ProjectRow(
        "1",
        "Trailhead",
        ProjectLook(StackProjectColor.GREEN, ProjectLook.Content.Initials("T")),
        ProjectItemKind.entries.associateWith { 1 },
        groupId = "g",
    ),
    ProjectRow(
        "2",
        "Ledger",
        ProjectLook(StackProjectColor.PURPLE, ProjectLook.Content.Symbol("chart.bar.fill")),
        mapOf(ProjectItemKind.APP_STORE to 1),
        groupId = null,
    ),
    ProjectRow("3", "Side project", ProjectLook.Default, emptyMap(), groupId = null),
)

internal val previewSections = listOf(
    ProjectListSection("g", "Mobile", previewProjects.take(1)),
    ProjectListSection("e", "Clients", emptyList()),
    ProjectListSection(null, null, previewProjects.drop(1)),
)

@Composable
private fun PreviewList(state: ProjectListState) =
    PreviewTheme { ProjectListScreen(state, ProjectListActions(), rememberStackSnackbarState()) }

@StackScreenPreview
@Composable
private fun GroupedProjectsPreview() = PreviewList(ProjectListState(isLoading = false, previewSections, showsTip = true))

@StackScreenPreview
@Composable
private fun ProjectsPreview() = PreviewList(ProjectListState(isLoading = false, listOf(ProjectListSection(null, null, previewProjects))))

@StackScreenPreview
@Composable
private fun NoProjectsPreview() = PreviewList(ProjectListState(isLoading = false))
