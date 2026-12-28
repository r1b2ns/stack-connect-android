package one.zerosixteen.stackconnect.feature.projects.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.ProjectLookTile
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackIconButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.draft.FormTexts
import one.zerosixteen.stackconnect.core.designsystem.draft.KeepsForm
import one.zerosixteen.stackconnect.core.designsystem.icon.ProjectTile
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIconTile
import one.zerosixteen.stackconnect.core.designsystem.icon.StackProjectTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.TileColors
import one.zerosixteen.stackconnect.core.model.StackProject
import one.zerosixteen.stackconnect.core.model.StackProjectItem
import one.zerosixteen.stackconnect.core.navigation.LocalHasPush
import one.zerosixteen.stackconnect.core.navigation.LocalNavigator
import one.zerosixteen.stackconnect.core.navigation.ProjectPushLink
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_unlink_item
import one.zerosixteen.stackconnect.core.resources.apps_firebase_projects_and_repositories
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.create
import one.zerosixteen.stackconnect.core.resources.edit_project
import one.zerosixteen.stackconnect.core.resources.error
import one.zerosixteen.stackconnect.core.resources.link_items
import one.zerosixteen.stackconnect.core.resources.new_project
import one.zerosixteen.stackconnect.core.resources.project_name
import one.zerosixteen.stackconnect.core.resources.projects_description_placeholder
import one.zerosixteen.stackconnect.core.resources.projects_description_title
import one.zerosixteen.stackconnect.core.resources.projects_icon_change
import one.zerosixteen.stackconnect.core.resources.push
import one.zerosixteen.stackconnect.core.resources.save
import one.zerosixteen.stackconnect.core.sync.data.ProjectCandidate
import one.zerosixteen.stackconnect.core.sync.data.ProjectItemKind
import one.zerosixteen.stackconnect.core.sync.data.ProjectLook
import one.zerosixteen.stackconnect.feature.projects.common.ProjectItemIcon
import one.zerosixteen.stackconnect.feature.projects.common.itemCount
import one.zerosixteen.stackconnect.feature.projects.common.route
import one.zerosixteen.stackconnect.feature.projects.common.title
import one.zerosixteen.stackconnect.feature.projects.picker.ItemPicker
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.getKoin
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

internal class EditorActions(
    val onSave: () -> Unit = {},
    val onClose: () -> Unit = {},
    val onItems: () -> Unit = {},
    val onUnlink: (StackProjectItem) -> Unit = {},
    val onIcon: () -> Unit = {},
    val onNameChanged: () -> Unit = {},
    /** `null` while the app has no push alerts, and for a project that is not saved yet. */
    val onPush: (() -> Unit)? = null,
    val onProblemClosed: () -> Unit = {},
)

/** For when Android ends the app while the user types. */
private val editorTexts = FormTexts<EditorViewModel>(
    id = { "" },
    read = { model -> listOf(model.name.text.toString(), model.description.text.toString()).takeIf { model.state.value.hasChanges } },
    write = { model, (name, description) ->
        model.name.setTextAndPlaceCursorAtEnd(name)
        model.description.setTextAndPlaceCursorAtEnd(description)
    },
)

/** @param session another one starts anew */
@Composable
internal fun ProjectEditor(mode: EditorMode, session: String, onClose: () -> Unit, onSaved: (String) -> Unit) {
    val navigator = LocalNavigator.current
    val push = getKoin().getOrNull<ProjectPushLink>().takeIf { LocalHasPush.current }
    // It lives with the screen below: the draft is still there after an account was added or the push alerts were changed.
    val viewModel = koinViewModel<EditorViewModel>(key = "editor.$session") { parametersOf(mode) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    KeepsForm(viewModel, viewModel.takeIf { !state.isLoading }, editorTexts)
    LaunchedEffect(state.savedId) { state.savedId?.let(onSaved) }
    if (state.savedId != null) return
    TrackedScreen(viewModel.screen) {
        ProjectEditorDialog(
            state,
            viewModel.name,
            viewModel.description,
            EditorActions(
                onSave = viewModel::save,
                onClose = onClose,
                onItems = viewModel::openItems,
                onUnlink = viewModel::unlink,
                onIcon = viewModel::openIcon,
                onNameChanged = viewModel::onNameChanged,
                onPush = (mode as? EditorMode.Edit)?.let { edit ->
                    push?.let {
                        {
                            viewModel.tap(AnalyticsButton.PROJECT_PUSH)
                            navigator.open(it.route(edit.projectId))
                        }
                    }
                },
                onProblemClosed = viewModel::closeSaveProblem,
            ),
        )
        when (val step = state.step) {
            is EditorStep.Items -> ItemPicker(
                "$session.${step.session}",
                state.links,
                viewModel::link,
                viewModel::closeStep,
                isNested = true,
            )

            is EditorStep.Icon -> IconStep(viewModel, state, step)

            null -> Unit
        }
    }
}

@Composable
internal fun ProjectEditorDialog(state: EditorState, name: TextFieldState, description: TextFieldState, actions: EditorActions) {
    val isNew = state.projectId == null
    StackFormDialog(
        title = stringResource(if (isNew) Res.string.new_project else Res.string.edit_project),
        onClose = actions.onClose,
        confirmText = stringResource(if (isNew) Res.string.create else Res.string.save),
        onConfirm = actions.onSave,
        hasChanges = state.hasChanges,
        isSaving = state.isSaving,
    ) { padding ->
        if (state.isLoading) {
            StackLoading(Modifier.padding(padding))
        } else {
            StackFormColumn(padding) { Form(state, name, description, actions) }
        }
        state.problem?.let { StackErrorDialog(stringResource(Res.string.error), it.asString(), actions.onProblemClosed) }
    }
}

@Composable
private fun Form(state: EditorState, name: TextFieldState, description: TextFieldState, actions: EditorActions) {
    val focus = remember { FocusRequester() }
    var hasFocused by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (state.projectId == null && !hasFocused) focus.requestFocus()
        hasFocused = true
    }
    LaunchedEffect(name.text) { actions.onNameChanged() }
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(Spacing.s), Alignment.CenterHorizontally) {
        DraftTile(state.icon, state.look, Sizes.iconHero * 2)
        StackButton(
            stringResource(Res.string.projects_icon_change),
            actions.onIcon,
            emphasis = ButtonEmphasis.TONAL,
            icon = StackIcons.Edit,
        )
    }
    StackTextField(
        name,
        stringResource(Res.string.project_name),
        Modifier.fillMaxWidth().focusRequester(focus),
        errorText = state.nameError?.asString(),
        limit = StackProject.MAX_NAME_LENGTH,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
    )
    StackTextField(
        description,
        stringResource(Res.string.projects_description_title),
        Modifier.fillMaxWidth(),
        placeholder = stringResource(Res.string.projects_description_placeholder),
        maxLines = DESCRIPTION_LINES,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
    )
    Column {
        val rows = if (actions.onPush == null) 1 else 2
        StackListRow(
            stringResource(Res.string.link_items),
            value = itemCount(state.itemCount),
            leading = { StackIconTile(StackIcons.Link, TileColors.blue) },
            onClick = actions.onItems,
            position = RowPosition(0, rows),
        )
        if (actions.onPush != null) {
            StackListRow(
                stringResource(Res.string.push),
                leading = { StackIconTile(StackIcons.NotificationsFilled, TileColors.red) },
                onClick = actions.onPush,
                position = RowPosition(1, rows),
            )
        }
        StackSectionFooter(stringResource(Res.string.apps_firebase_projects_and_repositories))
    }
    state.items.forEach { (kind, items) -> LinkedItems(kind, items, actions.onUnlink) }
}

private const val DESCRIPTION_LINES = 5

/** The tile with a photo that is not stored yet. */
@Composable
internal fun DraftTile(icon: IconDraft, look: ProjectLook, size: Dp, modifier: Modifier = Modifier) {
    val photo = icon.photo
    if (photo == null) ProjectLookTile(look, modifier, size) else StackProjectTile(ProjectTile.Photo(photo.image), modifier, size)
}

@Composable
private fun LinkedItems(kind: ProjectItemKind, items: List<ProjectCandidate>, onUnlink: (StackProjectItem) -> Unit) = Column {
    StackSectionHeader(kind.title)
    items.forEachIndexed { index, item ->
        StackListRow(
            item.title,
            subtitle = listOfNotNull(item.account.name, item.detail).joinToString(" · "),
            leading = { ProjectItemIcon(item) },
            trailing = {
                StackIconButton(StackIcons.Close, stringResource(Res.string.android_unlink_item, item.title), { onUnlink(item.item) })
            },
            position = RowPosition(index, items.size),
        )
    }
}
