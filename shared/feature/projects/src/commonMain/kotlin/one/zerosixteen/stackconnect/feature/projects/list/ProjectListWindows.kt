package one.zerosixteen.stackconnect.feature.projects.list

import androidx.compose.runtime.Composable
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackNameDialog
import one.zerosixteen.stackconnect.core.model.StackProject
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.projects_groups_delete
import one.zerosixteen.stackconnect.core.resources.projects_groups_delete_message
import one.zerosixteen.stackconnect.core.resources.projects_groups_delete_title
import one.zerosixteen.stackconnect.core.resources.projects_groups_name_placeholder
import one.zerosixteen.stackconnect.core.resources.projects_groups_new
import one.zerosixteen.stackconnect.core.resources.projects_groups_rename_title
import one.zerosixteen.stackconnect.feature.projects.detail.DeleteProjectDialog
import one.zerosixteen.stackconnect.feature.projects.editor.EditorMode
import one.zerosixteen.stackconnect.feature.projects.editor.ProjectEditor
import org.jetbrains.compose.resources.stringResource

/** What is open over the list. */
@Composable
internal fun ProjectListWindows(
    window: ProjectListWindow,
    state: ProjectListState,
    viewModel: ProjectListViewModel,
    onOpen: (String) -> Unit,
) {
    val close = viewModel::close
    when (window) {
        is ProjectListWindow.Editor -> {
            ProjectEditor(EditorMode.New(window.groupId), "list.${window.session}", close) { id ->
                close()
                onOpen(id)
            }
        }

        is ProjectListWindow.NewGroup, is ProjectListWindow.RenameGroup, is ProjectListWindow.DeleteGroup -> {
            GroupWindows(window, state, viewModel)
        }

        is ProjectListWindow.DeleteProject -> {
            state.rows.firstOrNull { it.id == window.id }?.let {
                DeleteProjectDialog(it.name, { viewModel.delete(it.id) }, close)
            }
        }

        is ProjectListWindow.MoveProject -> {
            state.rows.firstOrNull { it.id == window.id }?.let { project ->
                TrackedScreen(AnalyticsScreen.PROJECT_MOVE_TO_GROUP) {
                    MoveToGroupSheet(
                        project,
                        state.groups,
                        { viewModel.move(project.id, it) },
                        { viewModel.open(ProjectListWindow.NewGroup(project.id)) },
                        close,
                    )
                }
            }
        }

        is ProjectListWindow.MoveInto -> {
            state.groups.firstOrNull { it.id == window.groupId }?.let { group ->
                TrackedScreen(AnalyticsScreen.PROJECT_MOVE_INTO_GROUP) {
                    MoveIntoGroupDialog(
                        group,
                        state.rows,
                        state.groups.associate { it.id to it.name },
                        { viewModel.move(it, window.groupId) },
                        close,
                    )
                }
            }
        }

        ProjectListWindow.ReorderGroups -> {
            ReorderGroupsDialog(state.groups, viewModel::arrangeGroups, close)
        }

        ProjectListWindow.ReorderProjects -> {
            ReorderProjectsDialog(state.sections, viewModel::arrange, close)
        }
    }
}

@Composable
private fun GroupWindows(window: ProjectListWindow, state: ProjectListState, viewModel: ProjectListViewModel) {
    val close = viewModel::close
    val label = stringResource(Res.string.projects_groups_name_placeholder)
    when (window) {
        is ProjectListWindow.NewGroup -> StackNameDialog(
            stringResource(Res.string.projects_groups_new),
            label,
            initialName = "",
            onSave = { viewModel.addGroup(it, window.movingId) },
            onDismiss = close,
            limit = StackProject.MAX_NAME_LENGTH,
        )

        is ProjectListWindow.RenameGroup -> state.groups.firstOrNull { it.id == window.id }?.let { group ->
            StackNameDialog(
                stringResource(Res.string.projects_groups_rename_title),
                label,
                initialName = group.name.orEmpty(),
                onSave = { viewModel.renameGroup(window.id, it) },
                onDismiss = close,
                limit = StackProject.MAX_NAME_LENGTH,
            )
        }

        is ProjectListWindow.DeleteGroup -> state.groups.firstOrNull { it.id == window.id }?.let { group ->
            StackConfirmDialog(
                title = stringResource(Res.string.projects_groups_delete_title, group.name.orEmpty()),
                message = stringResource(Res.string.projects_groups_delete_message),
                confirmText = stringResource(Res.string.projects_groups_delete),
                onConfirm = { viewModel.deleteGroup(window.id) },
                onDismiss = close,
                isDestructive = true,
            )
        }

        else -> Unit
    }
}
