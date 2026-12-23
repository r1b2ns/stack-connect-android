package one.zerosixteen.stackconnect.feature.projects.editor

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.StackPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.model.StackProjectColor
import one.zerosixteen.stackconnect.core.model.StackProjectIcon
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.enter_a_name_for_the_project
import one.zerosixteen.stackconnect.core.sync.data.ProjectItemKind
import one.zerosixteen.stackconnect.core.sync.data.ProjectLook
import one.zerosixteen.stackconnect.feature.projects.detail.previewCandidates

private val previewItems = mapOf(ProjectItemKind.APP_STORE to previewCandidates.take(1), ProjectItemKind.CODE to previewCandidates.drop(1))

private val previewLook = ProjectLook(StackProjectColor.PURPLE, ProjectLook.Content.Symbol("map.fill"))

private val previewState = EditorState(isLoading = false, projectId = "1", look = previewLook, items = previewItems)

@StackScreenPreview
@Composable
private fun EditProjectPreview() = PreviewTheme {
    ProjectEditorDialog(previewState, TextFieldState("Trailhead"), TextFieldState("Hiking maps"), EditorActions(onPush = {}))
}

@StackScreenPreview
@Composable
private fun NewProjectPreview() = PreviewTheme {
    val state = EditorState(isLoading = false, nameError = UiText.of(Res.string.enter_a_name_for_the_project))
    ProjectEditorDialog(state, TextFieldState(), TextFieldState(), EditorActions())
}

@Composable
private fun PreviewIcon(draft: IconDraft, photo: PhotoStatus = PhotoStatus.IDLE) = PreviewTheme {
    IconDialog(previewState, EditorStep.Icon(draft, photo), hasChanges = false, previewLook, IconActions())
}

@StackScreenPreview
@Composable
private fun SymbolPreview() = PreviewIcon(IconDraft(StackProjectColor.PURPLE, StackProjectIcon.Symbol("map.fill")))

@StackPreview
@Composable
private fun PhotoPreview() = PreviewIcon(IconDraft(icon = StackProjectIcon.Photo("photo.jpg")), PhotoStatus.FAILED)

@StackPreview
@Composable
private fun AppsPreview() = PreviewIcon(IconDraft(icon = StackProjectIcon.App(previewCandidates.first().item)))
