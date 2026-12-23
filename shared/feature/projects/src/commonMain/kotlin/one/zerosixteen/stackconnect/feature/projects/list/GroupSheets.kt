package one.zerosixteen.stackconnect.feature.projects.list

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import one.zerosixteen.stackconnect.core.appstoreui.FilterField
import one.zerosixteen.stackconnect.core.appstoreui.ProjectLookTile
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackBottomSheet
import one.zerosixteen.stackconnect.core.designsystem.component.StackCheckRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackRadioRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearch
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.projects_groups_create
import one.zerosixteen.stackconnect.core.resources.projects_groups_empty_message
import one.zerosixteen.stackconnect.core.resources.projects_groups_empty_title
import one.zerosixteen.stackconnect.core.resources.projects_groups_move
import one.zerosixteen.stackconnect.core.resources.projects_groups_move_into_footer
import one.zerosixteen.stackconnect.core.resources.projects_groups_move_into_title
import one.zerosixteen.stackconnect.core.resources.projects_groups_move_to
import one.zerosixteen.stackconnect.core.resources.projects_groups_new
import one.zerosixteen.stackconnect.core.resources.projects_groups_no_group
import one.zerosixteen.stackconnect.core.resources.projects_groups_search
import one.zerosixteen.stackconnect.core.resources.search_projects
import org.jetbrains.compose.resources.stringResource

/** Where one project goes. A tap moves it. */
@Composable
internal fun MoveToGroupSheet(
    project: ProjectRow,
    groups: List<ProjectListSection>,
    onMove: (groupId: String?) -> Unit,
    onNewGroup: () -> Unit,
    onClose: () -> Unit,
) = StackBottomSheet(onClose, title = stringResource(Res.string.projects_groups_move_to)) {
    StackSectionHeader(project.name)
    if (groups.isEmpty()) {
        StackEmptyState(
            title = stringResource(Res.string.projects_groups_empty_title),
            message = stringResource(Res.string.projects_groups_empty_message),
            icon = StackIcons.Folder,
            actionText = stringResource(Res.string.projects_groups_create),
            onAction = onNewGroup,
        )
        return@StackBottomSheet
    }
    val query = rememberTextFieldState()
    if (groups.size > MANY) {
        FilterField(query, stringResource(Res.string.projects_groups_search), Modifier.padding(horizontal = screenMargin()))
    }
    val text = query.text.toString()
    val found = StackSearch.filter(groups, text) { listOf(it.name) }
    Column(Modifier.selectableGroup()) {
        if (!StackSearch.isActive(text)) {
            StackRadioRow(stringResource(Res.string.projects_groups_no_group), project.groupId == null, { onMove(null) })
        }
        found.forEach { StackRadioRow(it.name.orEmpty(), project.groupId == it.id, { onMove(it.id) }) }
    }
    StackListRow(
        stringResource(Res.string.projects_groups_new),
        leading = { StackIcon(StackIcons.Add, contentDescription = null) },
        onClick = onNewGroup,
    )
}

/** From here on a list has a field to filter it. */
private const val MANY = 7

/** Puts several projects in one group. */
@Composable
internal fun MoveIntoGroupDialog(
    group: ProjectListSection,
    projects: List<ProjectRow>,
    groupNames: Map<String?, String?>,
    onMove: (Set<String>) -> Unit,
    onClose: () -> Unit,
) {
    var picked by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val query = rememberTextFieldState()
    val noGroup = stringResource(Res.string.projects_groups_no_group)
    StackFormDialog(
        title = stringResource(Res.string.projects_groups_move_into_title, group.name.orEmpty()),
        onClose = onClose,
        confirmText = stringResource(Res.string.projects_groups_move),
        onConfirm = { if (picked.isEmpty()) onClose() else onMove(picked.toSet()) },
        hasChanges = picked.isNotEmpty(),
    ) { padding ->
        val found = StackSearch.filter(projects.filter { it.groupId != group.id }, query.text.toString()) {
            listOf(it.name, groupNames[it.groupId] ?: noGroup)
        }
        LazyColumn(contentPadding = padding) {
            item(key = "search") {
                FilterField(
                    query,
                    stringResource(Res.string.search_projects),
                    Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s),
                )
            }
            if (found.isEmpty()) item(key = "nothing") { StackNoResults(query.text.toString()) }
            stackGroup(found, key = ProjectRow::id) { row, position ->
                StackCheckRow(
                    row.name,
                    row.id in picked,
                    { isOn -> picked = if (isOn) picked + row.id else picked - row.id },
                    subtitle = groupNames[row.groupId] ?: noGroup,
                    leading = { ProjectLookTile(row.look) },
                    position = position,
                )
            }
            item(key = "note") { StackSectionFooter(stringResource(Res.string.projects_groups_move_into_footer)) }
        }
    }
}

@StackPreview
@Composable
private fun MoveToGroupPreview() = PreviewTheme {
    MoveToGroupSheet(previewProjects[0], previewSections.dropLast(1), {}, {}, {})
}

@StackScreenPreview
@Composable
private fun MoveIntoGroupPreview() = PreviewTheme {
    MoveIntoGroupDialog(previewSections[1], previewProjects, mapOf("g" to "Mobile"), {}, {})
}
