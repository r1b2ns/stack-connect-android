package one.zerosixteen.stackconnect.feature.projects.picker

import androidx.compose.runtime.Composable
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.feature.projects.detail.previewCandidates

@Composable
private fun PreviewPicker(state: ItemPickerState) = PreviewTheme { ItemPickerDialog(state, ItemPickerActions()) }

@StackScreenPreview
@Composable
private fun ItemPickerPreview() {
    val sections = previewCandidates.groupBy { it.account }.map { (account, rows) ->
        PickerSection(account, rows, PickerSection.Status.Loaded)
    }
    PreviewPicker(ItemPickerState(isLoading = false, sections, previewCandidates.take(2).map { it.item }))
}

@StackScreenPreview
@Composable
private fun FailedItemPickerPreview() {
    val account = previewCandidates.first().account.copy(providerType = ProviderType.FIREBASE)
    val failed = PickerSection(account, emptyList(), PickerSection.Status.Failed(UiText.Plain("No connection")))
    PreviewPicker(ItemPickerState(isLoading = false, listOf(failed)))
}

@StackScreenPreview
@Composable
private fun NoAccountsPickerPreview() = PreviewPicker(ItemPickerState(isLoading = false))
