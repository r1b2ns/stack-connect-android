package one.zerosixteen.stackconnect.feature.projects.list

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.countBucket
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.FeatureViewModel
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.model.StackProject
import one.zerosixteen.stackconnect.core.model.StackProjectGroup
import one.zerosixteen.stackconnect.core.preferences.PreferenceKey
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.providers.errors.AppStoreErrors
import one.zerosixteen.stackconnect.core.resources.resolve
import one.zerosixteen.stackconnect.core.sync.data.ProjectInventory
import one.zerosixteen.stackconnect.core.sync.data.ProjectItemKind
import one.zerosixteen.stackconnect.core.sync.data.ProjectItems
import one.zerosixteen.stackconnect.core.sync.data.ProjectLook
import one.zerosixteen.stackconnect.core.sync.data.ProjectPlace
import one.zerosixteen.stackconnect.core.sync.data.ProjectRepository
import one.zerosixteen.stackconnect.core.sync.data.ProjectRules
import one.zerosixteen.stackconnect.feature.projects.common.ProjectChanges
import java.util.UUID
import kotlin.time.Clock

@Immutable
data class ProjectRow(
    val id: String,
    val name: String,
    val look: ProjectLook,
    val counts: Map<ProjectItemKind, Int>,
    val groupId: String?,
) {
    val count: Int get() = counts.values.sum()
}

/** @param id `null` for the projects that are in no group */
@Immutable
data class ProjectListSection(val id: String?, val name: String?, val rows: List<ProjectRow>)

@Immutable
data class ProjectListState(
    val isLoading: Boolean = true,
    val sections: List<ProjectListSection> = emptyList(),
    val showsTip: Boolean = false,
    val showsIntro: Boolean = false,
) {
    val rows: List<ProjectRow> get() = sections.flatMap { it.rows }
    val groups: List<ProjectListSection> get() = sections.filter { it.id != null }
    val isEmpty: Boolean get() = sections.isEmpty()
}

/** What is open over the list. */
sealed interface ProjectListWindow {
    /** @param session set by the ViewModel: each time the editor opens it starts anew */
    data class Editor(val groupId: String?, val session: Int = 0) : ProjectListWindow

    /** @param movingId the project that goes into the new group */
    data class NewGroup(val movingId: String? = null) : ProjectListWindow

    data class RenameGroup(val id: String) : ProjectListWindow

    data class DeleteGroup(val id: String) : ProjectListWindow

    data class DeleteProject(val id: String) : ProjectListWindow

    data class MoveProject(val id: String) : ProjectListWindow

    data class MoveInto(val groupId: String) : ProjectListWindow

    data object ReorderGroups : ProjectListWindow

    data object ReorderProjects : ProjectListWindow
}

internal class ProjectListDependencies(
    val projects: ProjectRepository,
    val inventory: ProjectInventory,
    val changes: ProjectChanges,
    val preferences: PreferenceStore,
    val clock: Clock,
)

/** The projects of the user in their groups. */
internal class ProjectListViewModel(private val dependencies: ProjectListDependencies, tracker: AnalyticsTracker) :
    FeatureViewModel(tracker, AnalyticsScreen.PROJECTS) {
    private val projects = dependencies.projects
    private val open = MutableStateFlow<ProjectListWindow?>(null)

    private var sessions = 0

    val window: StateFlow<ProjectListWindow?> = open.asStateFlow()

    val state: StateFlow<ProjectListState> = combine(
        projects.observe(),
        projects.observeGroups(),
        dependencies.inventory.observe(),
        dependencies.preferences.observe(PreferenceKeys.projectsIntroSeen),
        dependencies.preferences.observe(PreferenceKeys.projectsTipDone),
    ) { all, groups, items, isIntroSeen, isTipDone ->
        val sections = ProjectRules.sections(all, groups).map { section ->
            ProjectListSection(section.group?.id, section.group?.name, section.projects.map { it.row(items, section.group?.id) })
        }
        ProjectListState(isLoading = false, sections, showsTip = !isTipDone && all.isNotEmpty(), showsIntro = !isIntroSeen)
    }.stateIn(viewModelScope, whileShown, ProjectListState())

    private fun StackProject.row(items: ProjectItems, groupId: String?): ProjectRow {
        val grouped = ProjectRules.grouped(this.items.mapNotNull(items::resolve))
        return ProjectRow(id, name, ProjectRules.look(this, items), grouped.mapValues { it.value.size }, groupId)
    }

    /** After Android ended the app while the user typed. */
    fun reopenEditor(groupId: String?) {
        open.value = ProjectListWindow.Editor(groupId, session = ++sessions)
    }

    fun open(window: ProjectListWindow) {
        when (window) {
            is ProjectListWindow.Editor -> tap(AnalyticsButton.CREATE_PROJECT)
            is ProjectListWindow.NewGroup -> tap(AnalyticsButton.CREATE)
            is ProjectListWindow.RenameGroup -> tap(AnalyticsButton.EDIT)
            is ProjectListWindow.DeleteGroup -> tap(AnalyticsButton.DELETE)
            is ProjectListWindow.MoveInto -> tap(AnalyticsButton.MOVE_EXISTING_PROJECTS)
            is ProjectListWindow.DeleteProject, is ProjectListWindow.MoveProject -> closeTip()
            else -> Unit
        }
        open.value = if (window is ProjectListWindow.Editor) window.copy(session = ++sessions) else window
    }

    fun close() {
        open.value = null
    }

    fun closeTip() = remember(PreferenceKeys.projectsTipDone)

    fun closeIntro() = remember(PreferenceKeys.projectsIntroSeen)

    private fun remember(key: PreferenceKey<Boolean>) {
        viewModelScope.launch { dependencies.preferences.set(key, true) }
    }

    fun delete(id: String) {
        close()
        tap(AnalyticsButton.DELETE)
        change {
            val project = projects.observe(id).first() ?: return@change Outcome.Success(Unit)
            val count = countBucket(project.items.size)
            dependencies.changes.delete(project).also {
                track(AnalyticsAction.DELETE_PROJECT, it, mapOf(AnalyticsParameterKey.COUNT to count.value.analytics))
            }
        }
    }

    fun move(id: String, groupId: String?) {
        close()
        change { projects.move(id, groupId) }
    }

    /** In the order of the list, whatever the order they were picked in. */
    fun move(ids: Set<String>, groupId: String) {
        close()
        val ordered = state.value.rows
            .map { it.id }
            .filter(ids::contains)
        change { projects.move(ordered, groupId) }
    }

    fun addGroup(name: String, movingId: String?) {
        close()
        val group = StackProjectGroup(newId(), name.take(StackProject.MAX_NAME_LENGTH), dependencies.clock.now(), sortIndex = 0)
        change {
            val added = projects.addGroup(group)
            if (added is Outcome.Success && movingId != null) projects.move(movingId, group.id) else added
        }
    }

    fun renameGroup(id: String, name: String) {
        close()
        change { projects.renameGroup(id, name.take(StackProject.MAX_NAME_LENGTH)) }
    }

    fun deleteGroup(id: String) {
        close()
        change { projects.deleteGroup(id) }
    }

    fun arrangeGroups(ids: List<String>) {
        close()
        change { projects.arrangeGroups(ids) }
    }

    fun arrange(places: List<ProjectPlace>) {
        close()
        change { projects.arrange(places) }
    }

    private fun change(block: suspend () -> Outcome<Unit>) {
        viewModelScope.launch {
            withContext(NonCancellable) {
                val outcome = block()
                if (outcome is Outcome.Failure) tell(AppStoreErrors.text(outcome.error))
            }
        }
    }
}

/** Upper case, as iOS writes them: a backup carries them. */
internal fun newId(): String = UUID.randomUUID().toString().uppercase()
