package one.zerosixteen.stackconnect.feature.projects.detail

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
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
import one.zerosixteen.stackconnect.core.model.StackProjectItem
import one.zerosixteen.stackconnect.core.providers.errors.AppStoreErrors
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_project_item_removed
import one.zerosixteen.stackconnect.core.resources.now_card_undo
import one.zerosixteen.stackconnect.core.sync.data.ProjectCandidate
import one.zerosixteen.stackconnect.core.sync.data.ProjectContents
import one.zerosixteen.stackconnect.core.sync.data.ProjectInventory
import one.zerosixteen.stackconnect.core.sync.data.ProjectLook
import one.zerosixteen.stackconnect.core.sync.data.ProjectRepository
import one.zerosixteen.stackconnect.core.sync.data.ProjectRules
import one.zerosixteen.stackconnect.feature.projects.common.ProjectChanges

@Immutable
data class ProjectState(
    val isLoading: Boolean = true,
    /** `null` once it is deleted. */
    val project: StackProject? = null,
    val look: ProjectLook = ProjectLook.Default,
    val contents: ProjectContents = ProjectContents(emptyList(), emptyMap()),
)

/** What is open over the project. @property session each time it opens it starts with what is stored */
sealed interface ProjectWindow {
    val session: Int

    data class Editor(override val session: Int) : ProjectWindow

    data class Items(override val session: Int) : ProjectWindow
}

/** Everything that belongs to one product, whatever the account. */
internal class ProjectViewModel(
    private val id: String,
    private val projects: ProjectRepository,
    private val inventory: ProjectInventory,
    private val changes: ProjectChanges,
    tracker: AnalyticsTracker,
) : FeatureViewModel(tracker, AnalyticsScreen.PROJECT_DETAIL) {
    val state: StateFlow<ProjectState> = combine(projects.observe(id), inventory.observe()) { project, items ->
        if (project == null) {
            ProjectState(isLoading = false)
        } else {
            ProjectState(isLoading = false, project, ProjectRules.look(project, items), ProjectRules.contents(project, items))
        }
    }.stateIn(viewModelScope, whileShown, ProjectState())

    private val deleted = MutableStateFlow(false)

    /** Deleted from here. One that was deleted elsewhere is only not found. */
    val isDeleted: StateFlow<Boolean> = deleted.asStateFlow()

    private val open = MutableStateFlow<ProjectWindow?>(null)
    private var sessions = 0

    val window: StateFlow<ProjectWindow?> = open.asStateFlow()

    init {
        viewModelScope.launch { readFirebaseProjects() }
    }

    /** No sync brings the Firebase projects: without this their names would be missing until their account is opened. */
    private suspend fun readFirebaseProjects() {
        val linked = combine(projects.observe(id), inventory.observe()) { project, items ->
            project
                ?.items
                .orEmpty()
                .mapNotNull { it.accountId }
                .toSet()
                .intersect(items.unread)
        }.distinctUntilChanged()
        val asked = mutableSetOf<String>()
        linked.collect { accounts -> accounts.filter(asked::add).forEach { inventory.refreshFirebaseProjects(it) } }
    }

    fun setPinned(candidate: ProjectCandidate, isPinned: Boolean) {
        tap(if (isPinned) AnalyticsButton.FAVORITE else AnalyticsButton.UNFAVORITE)
        change {
            val outcome = projects.setPinned(id, candidate.item, isPinned)
            // Pinned in the list of its account too, it would stay where it is.
            val done = if (!isPinned && candidate.isPinned && outcome is Outcome.Success) {
                inventory.unpinInItsList(candidate.item)
            } else {
                outcome
            }
            track(AnalyticsAction.TOGGLE_FAVORITE, done, mapOf(AnalyticsParameterKey.ENABLED to isPinned.analytics))
            done
        }
    }

    fun remove(candidate: ProjectCandidate) {
        tap(AnalyticsButton.REMOVE)
        change {
            val wasPinned = projects
                .observe(id)
                .first()
                ?.favoriteItems
                .orEmpty()
                .contains(candidate.item)
            projects.setLinked(id, candidate.item, isLinked = false).also {
                if (it is Outcome.Success) {
                    offer(
                        UiText.of(Res.string.android_project_item_removed, candidate.title),
                        UiText.of(Res.string.now_card_undo),
                    ) { putBack(candidate, wasPinned) }
                }
            }
        }
    }

    private fun putBack(candidate: ProjectCandidate, isPinned: Boolean) = change {
        val outcome = projects.setLinked(id, candidate.item, isLinked = true)
        if (isPinned && outcome is Outcome.Success) projects.setPinned(id, candidate.item, isPinned = true) else outcome
    }

    /** After Android ended the app while the user typed. */
    fun reopenEditor() {
        open.value = ProjectWindow.Editor(++sessions)
    }

    fun openEditor() {
        tap(AnalyticsButton.EDIT)
        open.value = ProjectWindow.Editor(++sessions)
    }

    fun openItems() {
        tap(AnalyticsButton.LINK_ITEMS)
        open.value = ProjectWindow.Items(++sessions)
    }

    fun close() {
        open.value = null
    }

    fun link(items: List<StackProjectItem>) {
        close()
        change { projects.setItems(id, items) }
    }

    fun delete() {
        val project = state.value.project ?: return
        tap(AnalyticsButton.DELETE)
        change {
            val count = countBucket(project.items.size)
            changes.delete(project).also {
                track(AnalyticsAction.DELETE_PROJECT, it, mapOf(AnalyticsParameterKey.COUNT to count.value.analytics))
                if (it is Outcome.Success) deleted.value = true
            }
        }
    }

    private fun change(block: suspend () -> Outcome<*>) {
        viewModelScope.launch {
            withContext(NonCancellable) {
                val outcome = block()
                if (outcome is Outcome.Failure) tell(AppStoreErrors.text(outcome.error))
            }
        }
    }
}
