package one.zerosixteen.stackconnect.feature.projects.editor

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.countBucket
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.FeatureViewModel
import one.zerosixteen.stackconnect.core.appstoreui.decodePhoto
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.map
import one.zerosixteen.stackconnect.core.model.StackProject
import one.zerosixteen.stackconnect.core.model.StackProjectColor
import one.zerosixteen.stackconnect.core.model.StackProjectIcon
import one.zerosixteen.stackconnect.core.model.StackProjectItem
import one.zerosixteen.stackconnect.core.providers.errors.AppStoreErrors
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.enter_a_name_for_the_project
import one.zerosixteen.stackconnect.core.resources.resolve
import one.zerosixteen.stackconnect.core.resources.this_project_was_deleted
import one.zerosixteen.stackconnect.core.sync.data.ProjectCandidate
import one.zerosixteen.stackconnect.core.sync.data.ProjectInventory
import one.zerosixteen.stackconnect.core.sync.data.ProjectItemKind
import one.zerosixteen.stackconnect.core.sync.data.ProjectItems
import one.zerosixteen.stackconnect.core.sync.data.ProjectLook
import one.zerosixteen.stackconnect.core.sync.data.ProjectRepository
import one.zerosixteen.stackconnect.core.sync.data.ProjectRules
import one.zerosixteen.stackconnect.core.sync.data.withItems
import one.zerosixteen.stackconnect.feature.projects.common.ProjectChanges
import one.zerosixteen.stackconnect.feature.projects.list.newId
import one.zerosixteen.stackconnect.feature.projects.platform.ChosenPhoto
import kotlin.time.Clock

internal sealed interface EditorMode {
    /** @param groupId the group the project goes into */
    data class New(val groupId: String? = null) : EditorMode

    data class Edit(val projectId: String) : EditorMode
}

/** A photo that is not stored yet. */
class NewPhoto(val bytes: ByteArray, val image: ImageBitmap)

/** What the tile of the project shows once it is saved. @param photo wins over [icon] */
@Immutable
data class IconDraft(val color: StackProjectColor? = null, val icon: StackProjectIcon? = null, val photo: NewPhoto? = null)

/** What is open over the form. */
sealed interface EditorStep {
    /** @param session each time it opens it starts with what the project has */
    data class Items(val session: Int) : EditorStep

    data class Icon(val draft: IconDraft, val photo: PhotoStatus = PhotoStatus.IDLE) : EditorStep
}

enum class PhotoStatus { IDLE, READING, FAILED, NO_CAMERA_ACCESS }

@Immutable
data class EditorState(
    val isLoading: Boolean = true,
    /** `null` for a new one. */
    val projectId: String? = null,
    val icon: IconDraft = IconDraft(),
    val look: ProjectLook = ProjectLook.Default,
    /** What is linked, as it is stored. */
    val links: List<StackProjectItem> = emptyList(),
    val items: Map<ProjectItemKind, List<ProjectCandidate>> = emptyMap(),
    val nameError: UiText? = null,
    val problem: UiText? = null,
    val hasChanges: Boolean = false,
    val isSaving: Boolean = false,
    val step: EditorStep? = null,
    /** The project, once it is saved. */
    val savedId: String? = null,
) {
    val itemCount: Int get() = items.values.sumOf { it.size }

    /** The apps whose icon the project can have. */
    val apps: List<ProjectCandidate>
        get() = listOf(ProjectItemKind.APP_STORE, ProjectItemKind.GOOGLE_PLAY).flatMap { items[it].orEmpty() }.filter { it.iconUrl != null }
}

internal class EditorDependencies(
    val projects: ProjectRepository,
    val inventory: ProjectInventory,
    val changes: ProjectChanges,
    val clock: Clock,
)

/** Creates a project or changes one. Nothing is stored before it is saved. */
internal class EditorViewModel(private val mode: EditorMode, private val dependencies: EditorDependencies, tracker: AnalyticsTracker) :
    FeatureViewModel(tracker, AnalyticsScreen.PROJECT_EDITOR) {
    /** What the user can change besides the texts. */
    private data class Draft(val links: List<StackProjectItem> = emptyList(), val icon: IconDraft = IconDraft())

    private data class Status(
        val isLoading: Boolean = false,
        val nameError: UiText? = null,
        val problem: UiText? = null,
        val isSaving: Boolean = false,
        val step: EditorStep? = null,
        val savedId: String? = null,
    )

    private data class Texts(val name: String = "", val description: String = "")

    val name = TextFieldState()
    val description = TextFieldState()

    private val draft = MutableStateFlow(Draft())
    private val original = MutableStateFlow(Draft() to Texts())
    private val status = MutableStateFlow(Status(isLoading = mode is EditorMode.Edit))
    private var sessions = 0

    val state: StateFlow<EditorState> = combine(
        draft,
        original,
        status,
        snapshotFlow { texts() },
        dependencies.inventory.observe(),
    ) { draft, original, status, _, items ->
        // What is in the fields now: the flow only tells that it changed, a moment later.
        val texts = texts()
        EditorState(
            isLoading = status.isLoading,
            projectId = (mode as? EditorMode.Edit)?.projectId,
            icon = draft.icon,
            look = look(draft.icon, texts.name, draft.links, items),
            links = draft.links,
            items = ProjectRules.grouped(draft.links.mapNotNull(items::resolve)),
            nameError = status.nameError,
            problem = status.problem,
            hasChanges = !status.isLoading && (draft to texts) != original,
            isSaving = status.isSaving,
            step = status.step,
            savedId = status.savedId,
        )
    }.stateIn(viewModelScope, whileShown, EditorState(isLoading = mode is EditorMode.Edit))

    init {
        if (mode is EditorMode.Edit) viewModelScope.launch { load(mode.projectId) }
    }

    private suspend fun load(id: String) {
        val project = dependencies.projects.observe(id).first()
        if (project == null) {
            status.update { it.copy(isLoading = false, problem = UiText.of(Res.string.this_project_was_deleted)) }
            return
        }
        name.setTextAndPlaceCursorAtEnd(project.name)
        description.setTextAndPlaceCursorAtEnd(project.description.orEmpty())
        val stored = Draft(project.items.filter { it !is StackProjectItem.Unknown }, IconDraft(project.color, project.icon))
        original.value = stored to texts()
        draft.value = stored
        status.update { it.copy(isLoading = false) }
    }

    private fun texts() = Texts(name.text.toString(), description.text.toString())

    // Items

    fun openItems() {
        tap(AnalyticsButton.LINK_ITEMS)
        status.update { it.copy(step = EditorStep.Items(++sessions)) }
    }

    fun link(items: List<StackProjectItem>) {
        draft.update { it.copy(links = items) }
        closeStep()
    }

    fun unlink(item: StackProjectItem) = draft.update { it.copy(links = it.links - item) }

    fun closeStep() = status.update { it.copy(step = null) }

    // Icon

    fun openIcon() {
        tap(AnalyticsButton.CHANGE_PROJECT_ICON)
        status.update { it.copy(step = EditorStep.Icon(draft.value.icon)) }
    }

    fun setIcon(change: (IconDraft) -> IconDraft) = updateIcon { it.copy(draft = change(it.draft)) }

    fun usePhoto(photo: ChosenPhoto) {
        updateIcon { it.copy(photo = PhotoStatus.READING) }
        viewModelScope.launch {
            val bytes = photo.read()
            val image = bytes?.let { decodePhoto(it) }
            updateIcon {
                if (bytes == null || image == null) {
                    it.copy(photo = PhotoStatus.FAILED)
                } else {
                    it.copy(draft = it.draft.copy(icon = null, photo = NewPhoto(bytes, image)), photo = PhotoStatus.IDLE)
                }
            }
        }
    }

    fun onCameraDenied() = updateIcon { it.copy(photo = PhotoStatus.NO_CAMERA_ACCESS) }

    private fun updateIcon(change: (EditorStep.Icon) -> EditorStep.Icon) =
        status.update { status -> status.copy(step = (status.step as? EditorStep.Icon)?.let(change) ?: status.step) }

    fun applyIcon() {
        val step = status.value.step as? EditorStep.Icon ?: return
        if (step.photo == PhotoStatus.READING) return
        draft.update { it.copy(icon = step.draft) }
        track(AnalyticsAction.SET_PROJECT_ICON, Outcome.Success(Unit), mapOf(AnalyticsParameterKey.KIND to step.draft.kind.analytics))
        closeStep()
    }

    private val IconDraft.kind: String
        get() = when {
            photo != null -> "photo"

            else -> when (icon) {
                StackProjectIcon.Initials -> "initials"
                is StackProjectIcon.Symbol -> "symbol"
                is StackProjectIcon.Photo -> "photo"
                is StackProjectIcon.App -> "app"
                null -> "default"
            }
        }

    // Save

    fun onNameChanged() = status.update { if (it.nameError == null) it else it.copy(nameError = null) }

    fun closeSaveProblem() = status.update { it.copy(problem = null) }

    fun save() {
        val title = name.text
            .trim()
            .toString()
            .take(StackProject.MAX_NAME_LENGTH)
        if (title.isEmpty()) {
            status.update { it.copy(nameError = UiText.of(Res.string.enter_a_name_for_the_project)) }
            return
        }
        val now = draft.value
        val text = description.text
            .trim()
            .toString()
            .ifEmpty { null }
        val count = mapOf(AnalyticsParameterKey.COUNT to countBucket(now.links.size).value.analytics)
        status.update { it.copy(isSaving = true, problem = null) }
        write(
            if (mode is EditorMode.New) AnalyticsAction.CREATE_PROJECT else AnalyticsAction.UPDATE_PROJECT,
            count,
            onFailure = { error ->
                val problem = if (error is AppError.NotFound) UiText.of(Res.string.this_project_was_deleted) else AppStoreErrors.text(error)
                status.update { it.copy(isSaving = false, problem = problem) }
            },
            change = { store(now, title, text) },
        ) { id -> status.update { it.copy(isSaving = false, savedId = id) } }
    }

    private suspend fun store(draft: Draft, name: String, description: String?): Outcome<String> {
        val photo = draft.icon.photo?.bytes
        return when (mode) {
            is EditorMode.New -> {
                val project = StackProject(
                    id = newId(),
                    name = name,
                    items = draft.links,
                    createdAt = dependencies.clock.now(),
                    sortIndex = 0,
                    color = draft.icon.color,
                    description = description,
                    groupId = mode.groupId,
                    icon = draft.icon.icon,
                )
                dependencies.changes.add(project, photo).map { project.id }
            }

            is EditorMode.Edit -> {
                dependencies.changes
                    .update(mode.projectId, photo) {
                        it.withItems(draft.links).copy(
                            name = name,
                            description = description,
                            color = draft.icon.color,
                            icon = draft.icon.icon,
                        )
                    }.map { it.id }
            }
        }
    }

    internal companion object {
        fun look(icon: IconDraft, name: String, links: List<StackProjectItem>, items: ProjectItems): ProjectLook =
            ProjectRules.look(name.trim(), icon.color, icon.icon, links) { items.resolve(it)?.iconUrl }
    }
}
