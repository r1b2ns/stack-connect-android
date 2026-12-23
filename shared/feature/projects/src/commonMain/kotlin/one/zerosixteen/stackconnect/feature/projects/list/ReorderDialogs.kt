package one.zerosixteen.stackconnect.feature.projects.list

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Modifier
import one.zerosixteen.stackconnect.core.appstoreui.ProjectLookTile
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackReorderHandle
import one.zerosixteen.stackconnect.core.designsystem.component.StackReorderState
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackReorderState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.stackReorderItem
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_move_item
import one.zerosixteen.stackconnect.core.resources.android_reorder_projects
import one.zerosixteen.stackconnect.core.resources.now_widget_move_down
import one.zerosixteen.stackconnect.core.resources.now_widget_move_up
import one.zerosixteen.stackconnect.core.resources.projects_groups_no_group
import one.zerosixteen.stackconnect.core.resources.projects_groups_reorder
import one.zerosixteen.stackconnect.core.resources.save
import one.zerosixteen.stackconnect.core.sync.data.ProjectPlace
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource

/** A line of the list being ordered. [groupId] is of the group a header stands for. */
internal sealed interface ReorderLine {
    val key: String

    data class Header(val groupId: String?, val title: String?) : ReorderLine {
        override val key get() = "header.$groupId"
    }

    data class Project(val row: ProjectRow) : ReorderLine {
        override val key get() = row.id
    }
}

/** The projects under the header of their group, "No group" last also when it is empty: a project can be dropped there. */
internal fun reorderLines(sections: List<ProjectListSection>): List<ReorderLine> {
    val groups = sections.filter { it.id != null }
    val others = ProjectListSection(null, null, sections.filter { it.id == null }.flatMap { it.rows })
    if (groups.isEmpty()) return others.rows.map(ReorderLine::Project)
    return (groups + others).flatMap { section ->
        listOf(ReorderLine.Header(section.id, section.name)) + section.rows.map(ReorderLine::Project)
    }
}

/** A project belongs to the last header above it. */
internal fun places(lines: List<ReorderLine>): List<ProjectPlace> {
    var groupId: String? = null
    return lines.mapNotNull { line ->
        when (line) {
            is ReorderLine.Header -> {
                groupId = line.groupId
                null
            }

            is ReorderLine.Project -> {
                ProjectPlace(line.row.id, groupId)
            }
        }
    }
}

/** Nothing goes above the first header. */
internal fun List<ReorderLine>.canMoveTo(index: Int): Boolean = index in indices && !(index == 0 && first() is ReorderLine.Header)

/** The order of the projects. One dragged past a header goes to that group. */
@Composable
internal fun ReorderProjectsDialog(sections: List<ProjectListSection>, onSave: (List<ProjectPlace>) -> Unit, onClose: () -> Unit) {
    val original = remember { reorderLines(sections) }
    val lines = remember { original.toMutableStateList() }
    StackFormDialog(
        title = stringResource(Res.string.android_reorder_projects),
        onClose = onClose,
        confirmText = stringResource(Res.string.save),
        onConfirm = { onSave(places(lines)) },
        hasChanges = lines.toList() != original,
    ) { padding ->
        val list = rememberLazyListState()
        val reorder = rememberStackReorderState(
            list,
            canMove = { from, to -> lines.canMoveTo(lines.indexOfFirst { it.key == to }) && from != to },
            onMove = { from, to -> lines.move(lines.indexOfFirst { it.key == from }, lines.indexOfFirst { it.key == to }) },
            onDrop = {},
        )
        LazyColumn(state = list, contentPadding = padding) {
            stackGroup(lines, key = ReorderLine::key) { line, _ ->
                when (line) {
                    is ReorderLine.Header -> StackSectionHeader(line.title ?: stringResource(Res.string.projects_groups_no_group))

                    is ReorderLine.Project -> StackListRow(
                        line.row.name,
                        Modifier.stackReorderItem(reorder, line.key),
                        leading = { ProjectLookTile(line.row.look) },
                        trailing = { Handle(reorder, line.key, line.row.name, lines.indexOf(line), lines) },
                    )
                }
            }
        }
    }
}

/** The order of the groups. */
@Composable
internal fun ReorderGroupsDialog(groups: List<ProjectListSection>, onSave: (List<String>) -> Unit, onClose: () -> Unit) {
    val original = remember { groups.map { ReorderLine.Header(it.id, it.name) } }
    val lines = remember { original.toMutableStateList<ReorderLine>() }
    StackFormDialog(
        title = stringResource(Res.string.projects_groups_reorder),
        onClose = onClose,
        confirmText = stringResource(Res.string.save),
        onConfirm = { onSave(lines.mapNotNull { (it as? ReorderLine.Header)?.groupId }) },
        hasChanges = lines.toList() != original,
    ) { padding ->
        val list = rememberLazyListState()
        val reorder = rememberStackReorderState(
            list,
            canMove = { from, to -> from != to },
            onMove = { from, to -> lines.move(lines.indexOfFirst { it.key == from }, lines.indexOfFirst { it.key == to }) },
            onDrop = {},
        )
        LazyColumn(state = list, contentPadding = padding) {
            stackGroup(lines, key = ReorderLine::key) { line, _ ->
                val name = (line as? ReorderLine.Header)?.title.orEmpty()
                StackListRow(
                    name,
                    Modifier.stackReorderItem(reorder, line.key),
                    leading = { StackIcon(StackIcons.Folder, contentDescription = null) },
                    trailing = { Handle(reorder, line.key, name, lines.indexOf(line), lines, isFirstFixed = false) },
                )
            }
        }
    }
}

@Composable
private fun Handle(
    reorder: StackReorderState,
    key: String,
    name: String,
    index: Int,
    lines: SnapshotStateList<ReorderLine>,
    isFirstFixed: Boolean = true,
) {
    fun step(label: String, icon: DrawableResource, target: Int) = StackAction(
        label,
        icon,
        isEnabled = if (isFirstFixed) lines.canMoveTo(target) else target in lines.indices,
    ) { lines.move(index, target) }
    StackReorderHandle(
        reorder,
        key,
        stringResource(Res.string.android_move_item, name),
        listOf(
            step(stringResource(Res.string.now_widget_move_up), StackIcons.ArrowUpward, index - 1),
            step(stringResource(Res.string.now_widget_move_down), StackIcons.ArrowDownward, index + 1),
        ),
    )
}

private fun <T> MutableList<T>.move(from: Int, to: Int) {
    if (from in indices && to in indices) add(to, removeAt(from))
}

@StackScreenPreview
@Composable
private fun ReorderProjectsPreview() = PreviewTheme { ReorderProjectsDialog(previewSections, {}, {}) }

@StackScreenPreview
@Composable
private fun ReorderGroupsPreview() = PreviewTheme { ReorderGroupsDialog(previewSections.dropLast(1), {}, {}) }
