package one.zerosixteen.stackconnect.feature.projects.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import io.ktor.client.request.header
import one.zerosixteen.stackconnect.core.appstoreui.ProjectLookTile
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.ScreenKind
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackCollapsibleHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackLargeTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackMenu
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackSwipeRow
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.StackProject
import one.zerosixteen.stackconnect.core.model.StackProjectColor
import one.zerosixteen.stackconnect.core.model.StackProjectItem
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.delete_cff1
import one.zerosixteen.stackconnect.core.resources.delete_project
import one.zerosixteen.stackconnect.core.resources.edit_project
import one.zerosixteen.stackconnect.core.resources.link_items
import one.zerosixteen.stackconnect.core.resources.link_the_apps_firebase_projects_and
import one.zerosixteen.stackconnect.core.resources.no_linked_items
import one.zerosixteen.stackconnect.core.resources.pin_item_action_pin
import one.zerosixteen.stackconnect.core.resources.pin_item_action_unpin
import one.zerosixteen.stackconnect.core.resources.pin_item_section_pinned
import one.zerosixteen.stackconnect.core.resources.project_not_found
import one.zerosixteen.stackconnect.core.resources.remove
import one.zerosixteen.stackconnect.core.resources.the_project_is_deleted_from_this_device
import one.zerosixteen.stackconnect.core.sync.data.ProjectCandidate
import one.zerosixteen.stackconnect.core.sync.data.ProjectContents
import one.zerosixteen.stackconnect.core.sync.data.ProjectItemKind
import one.zerosixteen.stackconnect.core.sync.data.ProjectLook
import one.zerosixteen.stackconnect.feature.projects.common.ProjectItemRow
import one.zerosixteen.stackconnect.feature.projects.common.icon
import one.zerosixteen.stackconnect.feature.projects.common.isAvailable
import one.zerosixteen.stackconnect.feature.projects.common.itemCount
import one.zerosixteen.stackconnect.feature.projects.common.title
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Instant

internal class ProjectActions(
    /** `null` when the screen is beside the list. */
    val onBack: (() -> Unit)? = {},
    val onItem: (ProjectCandidate) -> Unit = {},
    val onPin: (ProjectCandidate, isPinned: Boolean) -> Unit = { _, _ -> },
    val onRemove: (ProjectCandidate) -> Unit = {},
    val onLinkItems: () -> Unit = {},
    val onEdit: () -> Unit = {},
    val onDelete: () -> Unit = {},
)

/** What a project links, the pinned items first. */
@Composable
internal fun ProjectScreen(state: ProjectState, actions: ProjectActions, snackbar: StackSnackbarState, modifier: Modifier = Modifier) {
    var isDeleting by rememberSaveable { mutableStateOf(false) }
    val menu = listOf(
        listOf(
            StackAction(stringResource(Res.string.edit_project), StackIcons.Edit, onClick = actions.onEdit),
            StackAction(stringResource(Res.string.link_items), StackIcons.Link, onClick = actions.onLinkItems),
        ),
        listOf(StackAction(stringResource(Res.string.delete_project), StackIcons.Delete, isDestructive = true) { isDeleting = true }),
    )
    StackScaffold(
        topBar = {
            StackLargeTopAppBar(
                state.project?.name.orEmpty(),
                it,
                onBack = actions.onBack,
                menu = if (state.project == null) emptyList() else menu,
            )
        },
        modifier = modifier,
        kind = ScreenKind.TOP_LEVEL,
        snackbar = snackbar,
    ) { padding ->
        when {
            state.isLoading -> StackLoading(Modifier.padding(padding))

            state.project == null -> StackEmptyState(
                stringResource(Res.string.project_not_found),
                Modifier.padding(padding),
                icon = StackIcons.Layers,
            )

            else -> Items(state, state.project, actions, padding)
        }
    }
    val project = state.project
    if (isDeleting && project != null) {
        DeleteProjectDialog(
            project.name,
            onDelete = {
                isDeleting = false
                actions.onDelete()
            },
            onClose = { isDeleting = false },
        )
    }
}

@Composable
internal fun DeleteProjectDialog(name: String, onDelete: () -> Unit, onClose: () -> Unit) = StackConfirmDialog(
    title = stringResource(Res.string.delete_cff1, name),
    message = stringResource(Res.string.the_project_is_deleted_from_this_device),
    confirmText = stringResource(Res.string.delete_project),
    onConfirm = onDelete,
    onDismiss = onClose,
    isDestructive = true,
)

@Composable
private fun Items(state: ProjectState, project: StackProject, actions: ProjectActions, padding: PaddingValues) {
    // Only while the screen is open, as on iOS.
    var collapsed by rememberSaveable { mutableStateOf(emptyList<String>()) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = Spacing.xl)) {
        item(key = "header", contentType = "header") { ProjectHeader(state, project) }
        if (state.contents.count == 0) {
            item(key = "empty", contentType = "empty") {
                StackEmptyState(
                    title = stringResource(Res.string.no_linked_items),
                    message = stringResource(Res.string.link_the_apps_firebase_projects_and),
                    icon = StackIcons.Link,
                    actionText = stringResource(Res.string.link_items),
                    onAction = actions.onLinkItems,
                )
            }
        }

        fun toggle(id: String) {
            collapsed = if (id in collapsed) collapsed - id else collapsed + id
        }
        section(PINNED, state.contents.pinned, isPinned = true, PINNED !in collapsed, ::toggle, actions) {
            stringResource(Res.string.pin_item_section_pinned) to StackIcons.KeepFilled
        }
        state.contents.groups.forEach { (kind, items) ->
            section(kind.name, items, isPinned = false, kind.name !in collapsed, ::toggle, actions) { kind.title to kind.icon }
        }
    }
}

private const val PINNED = "pinned"

private fun LazyListScope.section(
    id: String,
    items: List<ProjectCandidate>,
    isPinned: Boolean,
    isExpanded: Boolean,
    onToggle: (String) -> Unit,
    actions: ProjectActions,
    header: @Composable () -> Pair<String, DrawableResource>,
) {
    if (items.isEmpty()) return
    item(key = id, contentType = "section") {
        val (title, icon) = header()
        StackCollapsibleHeader(title, items.size, isExpanded, { onToggle(id) }, Modifier.animateItem()) {
            StackIcon(icon, contentDescription = null, size = Sizes.iconSmall)
        }
    }
    if (!isExpanded) return
    items(items.size, key = { items[it].item.toString() }, contentType = { "item" }) { index ->
        ItemRow(items[index], isPinned, RowPosition(index, items.size), actions, Modifier.animateItem())
    }
}

@Composable
private fun ProjectHeader(state: ProjectState, project: StackProject) = Row(
    Modifier.fillMaxWidth().padding(horizontal = screenMargin()).padding(bottom = Spacing.s),
    horizontalArrangement = Arrangement.spacedBy(Spacing.l),
    verticalAlignment = Alignment.CenterVertically,
) {
    ProjectLookTile(state.look, size = Sizes.iconHero)
    Text(
        project.description ?: itemCount(state.contents.count),
        Modifier.weight(1f),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun ItemRow(
    candidate: ProjectCandidate,
    isPinned: Boolean,
    position: RowPosition,
    actions: ProjectActions,
    modifier: Modifier = Modifier,
) {
    var isMenuOpen by remember { mutableStateOf(false) }
    val pin = StackAction(
        stringResource(if (isPinned) Res.string.pin_item_action_unpin else Res.string.pin_item_action_pin),
        if (isPinned) StackIcons.KeepOff else StackIcons.Keep,
    ) { actions.onPin(candidate, !isPinned) }
    val remove = StackAction(stringResource(Res.string.remove), StackIcons.Remove, isDestructive = true) { actions.onRemove(candidate) }
    Box(modifier) {
        StackSwipeRow(startAction = pin, endAction = remove) {
            ProjectItemRow(
                candidate,
                position,
                // Of a repository that was never read there is no screen: a tap says what can be done with it.
                action = RowAction.Click { if (candidate.isAvailable) actions.onItem(candidate) else isMenuOpen = true },
                onLongClick = { isMenuOpen = true },
            )
        }
        Box(Modifier.align(Alignment.BottomStart).padding(start = screenMargin() + Spacing.l)) {
            StackMenu(isMenuOpen, onDismiss = { isMenuOpen = false }, listOf(listOf(pin), listOf(remove)))
        }
    }
}

// Previews

private val previewAccount =
    AccountModel(id = "a", name = "Northwind Labs", providerType = ProviderType.APPLE, createdAt = Instant.DISTANT_PAST)
private val previewHost =
    AccountModel(id = "h", name = "northwind", providerType = ProviderType.GITHUB, createdAt = Instant.DISTANT_PAST)

internal val previewCandidates = listOf(
    ProjectCandidate(StackProjectItem.AppStoreApp("a", "1"), previewAccount, "Trailhead", "com.northwindlabs.trailhead"),
    ProjectCandidate(
        StackProjectItem.Repository("h", CodeHostKind.GITHUB, "northwind/trailhead-ios"),
        previewHost,
        "trailhead-ios",
        "northwind/trailhead-ios",
        isPrivate = true,
    ),
    ProjectCandidate(
        StackProjectItem.Repository("h", CodeHostKind.GITHUB, "northwind/api"),
        previewHost,
        "api",
        "northwind/api",
        isMissing = true,
    ),
)

@Composable
private fun PreviewProject(state: ProjectState) =
    PreviewTheme { ProjectScreen(state, ProjectActions(), rememberStackSnackbarState()) }

private val previewProject = StackProject(
    id = "1",
    name = "Trailhead",
    createdAt = Instant.DISTANT_PAST,
    sortIndex = 0,
    description = "Hiking maps for iPhone and Android",
)

@StackScreenPreview
@Composable
private fun ProjectPreview() = PreviewProject(
    ProjectState(
        isLoading = false,
        previewProject,
        ProjectLook(StackProjectColor.GREEN, ProjectLook.Content.Initials("T")),
        ProjectContents(previewCandidates.take(1), mapOf(ProjectItemKind.CODE to previewCandidates.drop(1))),
    ),
)

@StackScreenPreview
@Composable
private fun EmptyProjectPreview() = PreviewProject(ProjectState(isLoading = false, previewProject.copy(description = null)))

@StackPreview
@Composable
private fun MissingProjectPreview() = PreviewProject(ProjectState(isLoading = false))
