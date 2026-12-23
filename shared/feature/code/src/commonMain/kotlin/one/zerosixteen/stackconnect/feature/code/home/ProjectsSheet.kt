package one.zerosixteen.stackconnect.feature.code.home

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.map
import one.zerosixteen.stackconnect.core.designsystem.component.StackBottomSheet
import one.zerosixteen.stackconnect.core.designsystem.component.StackCheckRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlaceholderRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.model.StackProjectItem
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.providers.errorCategory
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.code_projects_empty
import one.zerosixteen.stackconnect.core.resources.code_projects_error
import one.zerosixteen.stackconnect.core.resources.code_projects_footer
import one.zerosixteen.stackconnect.core.resources.code_projects_title
import one.zerosixteen.stackconnect.core.resources.new_project
import one.zerosixteen.stackconnect.core.sync.data.ProjectRepository
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.CodeViewModel
import one.zerosixteen.stackconnect.feature.code.common.Problem
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import org.jetbrains.compose.resources.stringResource

@Immutable
data class ProjectChoice(val id: String, val name: String, val isLinked: Boolean)

/** Puts a repository in the projects of the user. A tap saves at once. */
class RepositoryProjectsViewModel(
    target: RepositoryRef,
    private val hosts: CodeHosts,
    private val projects: ProjectRepository,
    tracker: AnalyticsTracker,
) : CodeViewModel(tracker, AnalyticsScreen.CODE_REPOSITORY_PROJECTS, target.accountId) {
    private val repository = hosts.current(target)

    /** `null` until they are read. */
    val choices: StateFlow<List<ProjectChoice>?> = projects
        .observe()
        .map { all -> all.map { project -> ProjectChoice(project.id, project.name, project.items.any { it.isRepository(repository) }) } }
        .stateIn(viewModelScope, whileShown, null)

    fun setLinked(projectId: String, isLinked: Boolean) {
        tap(AnalyticsButton.REPOSITORY_PROJECT_ROW)
        viewModelScope.launch {
            withContext(NonCancellable) {
                // A stored link may be written another way: it is the one to take out.
                val stored = projects
                    .observe()
                    .first()
                    .firstOrNull { it.id == projectId }
                    ?.items
                    ?.firstOrNull { it.isRepository(repository) }
                val item = stored ?: StackProjectItem.Repository(repository.accountId, repository.host, repository.path)
                val outcome = projects.setLinked(projectId, item, isLinked)
                trackToggle(AnalyticsAction.LINK_REPOSITORY_PROJECT, isLinked, outcome)
                if (outcome is Outcome.Failure) show(Problem(UiText.of(Res.string.code_projects_error), outcome.error.errorCategory))
            }
        }
    }
}

@Composable
internal fun ProjectsSheet(
    choices: List<ProjectChoice>?,
    onSetLinked: (String, Boolean) -> Unit,
    onNewProject: () -> Unit,
    onClose: () -> Unit,
) = StackBottomSheet(onClose, title = stringResource(Res.string.code_projects_title)) {
    if (choices?.isEmpty() == true) {
        StackPlaceholderRow(stringResource(Res.string.code_projects_empty), Modifier.padding(horizontal = Spacing.l))
    }
    choices?.forEach { choice -> StackCheckRow(choice.name, choice.isLinked, { onSetLinked(choice.id, it) }) }
    StackListRow(
        stringResource(Res.string.new_project),
        leading = { StackIcon(StackIcons.Add, contentDescription = null) },
        onClick = onNewProject,
    )
    StackSectionFooter(stringResource(Res.string.code_projects_footer))
}
