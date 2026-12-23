package one.zerosixteen.stackconnect.feature.appstoreteam.testflight

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.AvailableBuilds
import one.zerosixteen.stackconnect.core.appstoreui.BuildPickerDialog
import one.zerosixteen.stackconnect.core.appstoreui.DraftField
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.KeepsDrafts
import one.zerosixteen.stackconnect.core.appstoreui.languageName
import one.zerosixteen.stackconnect.core.designsystem.component.LocalGroupMargin
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.component.StackToggleRow
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.model.BetaGroupModel
import one.zerosixteen.stackconnect.core.model.BuildModel
import one.zerosixteen.stackconnect.core.model.displayVersion
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.add_build
import one.zerosixteen.stackconnect.core.resources.android_limit_empty
import one.zerosixteen.stackconnect.core.resources.apple_requires_testers_to_know_what_to
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.automatically_distribute_new_builds_for
import one.zerosixteen.stackconnect.core.resources.build
import one.zerosixteen.stackconnect.core.resources.create
import one.zerosixteen.stackconnect.core.resources.edit_group
import one.zerosixteen.stackconnect.core.resources.enable_automatic_distribution
import one.zerosixteen.stackconnect.core.resources.enable_to_allow_anyone_with_the_link_to
import one.zerosixteen.stackconnect.core.resources.external_testers_are_invited_via_email
import one.zerosixteen.stackconnect.core.resources.feedback_enabled
import one.zerosixteen.stackconnect.core.resources.group_name
import one.zerosixteen.stackconnect.core.resources.internal_group
import one.zerosixteen.stackconnect.core.resources.internal_testers_are_members_of_your_app
import one.zerosixteen.stackconnect.core.resources.locale
import one.zerosixteen.stackconnect.core.resources.new_beta_group
import one.zerosixteen.stackconnect.core.resources.public_link
import one.zerosixteen.stackconnect.core.resources.save
import one.zerosixteen.stackconnect.core.resources.submit
import one.zerosixteen.stackconnect.core.resources.submit_for_review
import one.zerosixteen.stackconnect.core.resources.tester_limit
import one.zerosixteen.stackconnect.core.resources.what_to_test
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun NewGroup(accountId: String, appId: String, onClose: (Boolean) -> Unit) {
    val viewModel = koinViewModel<NewGroupViewModel> { parametersOf(accountId, appId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isSaving by viewModel.isWriting.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    LaunchedEffect(state.isDone) { if (state.isDone) onClose(true) }
    FeatureScreen(viewModel, snackbar) {
        NewGroupDialog(state, viewModel.name, isSaving, viewModel::change, viewModel::create) {
            viewModel.tap(AnalyticsButton.CANCEL)
            onClose(false)
        }
    }
}

@Composable
internal fun NewGroupDialog(
    state: GroupFormState,
    name: DraftField,
    isSaving: Boolean,
    onChange: ((GroupFormState) -> GroupFormState) -> Unit,
    onCreate: () -> Unit,
    onClose: () -> Unit,
) = StackFormDialog(
    stringResource(Res.string.new_beta_group),
    onClose,
    stringResource(Res.string.create),
    onCreate,
    hasChanges = name.isChanged || state.isInternal,
    isSaving = isSaving,
) { padding ->
    StackFormColumn(padding) {
        state.error?.let { StackInlineError(it.asString()) }
        GroupName(name, isSaving)
        FormSwitch(Res.string.internal_group, state.isInternal, isSaving) { isOn -> onChange { it.copy(isInternal = isOn) } }
        StackSectionFooter(
            stringResource(
                if (state.isInternal) {
                    Res.string.internal_testers_are_members_of_your_app
                } else {
                    Res.string.external_testers_are_invited_via_email
                },
            ),
        )
        if (state.isInternal) {
            FormSwitch(Res.string.enable_automatic_distribution, state.isAutomatic, isSaving) { isOn ->
                onChange { it.copy(isAutomatic = isOn) }
            }
            StackSectionFooter(stringResource(Res.string.automatically_distribute_new_builds_for))
        }
    }
}

@Composable
private fun GroupName(name: DraftField, isSaving: Boolean) = StackTextField(
    name.state,
    stringResource(Res.string.group_name),
    Modifier.fillMaxWidth(),
    errorText = name.error?.asString(),
    enabled = !isSaving,
    keyboardOptions = KeyboardOptions(KeyboardCapitalization.Words, autoCorrectEnabled = false, imeAction = ImeAction.Done),
)

/** A switch of a form, as wide as its fields. */
@Composable
internal fun FormSwitch(title: StringResource, isOn: Boolean, isSaving: Boolean, onChange: (Boolean) -> Unit) =
    CompositionLocalProvider(LocalGroupMargin provides 0.dp) {
        StackToggleRow(stringResource(title), isOn, onChange, enabled = !isSaving, position = RowPosition(0, 1))
    }

@Composable
internal fun EditGroup(accountId: String, group: BetaGroupModel, onSaved: () -> Unit, onClose: () -> Unit) {
    val viewModel = koinViewModel<EditGroupViewModel> { parametersOf(accountId, group) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isSaving by viewModel.isWriting.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    LaunchedEffect(state.isDone) { if (state.isDone) onSaved() }
    FeatureScreen(viewModel, snackbar) {
        EditGroupDialog(
            state,
            viewModel.name,
            viewModel.limit,
            viewModel.hasChanges(state),
            isSaving,
            viewModel::change,
            viewModel::save,
        ) {
            viewModel.tap(AnalyticsButton.CANCEL)
            onClose()
        }
    }
}

@Composable
internal fun EditGroupDialog(
    state: GroupFormState,
    name: DraftField,
    limit: DraftField,
    hasChanges: Boolean,
    isSaving: Boolean,
    onChange: ((GroupFormState) -> GroupFormState) -> Unit,
    onSave: () -> Unit,
    onClose: () -> Unit,
) = StackFormDialog(
    stringResource(Res.string.edit_group),
    onClose,
    stringResource(Res.string.save),
    onSave,
    hasChanges,
    isSaving = isSaving,
) { padding ->
    StackFormColumn(padding) {
        state.error?.let { StackInlineError(it.asString()) }
        GroupName(name, isSaving)
        FormSwitch(
            Res.string.feedback_enabled,
            state.isFeedbackEnabled,
            isSaving,
        ) { isOn -> onChange { it.copy(isFeedbackEnabled = isOn) } }
        if (!state.isInternal) {
            FormSwitch(Res.string.public_link, state.isPublicLinkEnabled, isSaving) { isOn ->
                onChange { it.copy(isPublicLinkEnabled = isOn) }
            }
            StackSectionFooter(stringResource(Res.string.enable_to_allow_anyone_with_the_link_to))
            if (state.isPublicLinkEnabled) {
                StackTextField(
                    limit.state,
                    stringResource(Res.string.tester_limit),
                    Modifier.fillMaxWidth(),
                    supportingText = stringResource(Res.string.android_limit_empty),
                    errorText = limit.error?.asString(),
                    enabled = !isSaving,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                )
            }
        }
    }
}

@Composable
internal fun GroupBuildPicker(accountId: String, appId: String, groupId: String, onAdded: () -> Unit, onClose: () -> Unit) {
    val viewModel = koinViewModel<GroupBuildPickerViewModel> { parametersOf(accountId, appId, groupId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isWriting by viewModel.isWriting.collectAsStateWithLifecycle()
    val inGroup by produceState(emptySet<String>()) { value = viewModel.inGroup() }
    var platform by rememberSaveable { mutableStateOf<AppPlatform?>(null) }
    val snackbar = rememberStackSnackbarState()
    LaunchedEffect(state.pickedId) { if (state.pickedId != null) onAdded() }
    FeatureScreen(viewModel, snackbar) {
        BuildPickerDialog(
            stringResource(Res.string.add_build),
            state,
            currentId = null,
            isWriting,
            snackbar,
            onPick = viewModel::pick,
            onSeeMore = {
                viewModel.tap(AnalyticsButton.SEE_MORE)
                platform = it
            },
            onRetry = viewModel::load,
            onClose = {
                viewModel.tap(AnalyticsButton.CANCEL)
                onClose()
            },
        )
        platform?.let { open ->
            AvailableBuilds(accountId, appId, open, inGroup, isWriting, { viewModel.pick(it, AnalyticsScreen.AVAILABLE_BUILDS) }) {
                platform = null
            }
        }
    }
}

@Composable
internal fun SubmitBuild(accountId: String, build: BuildModel, onSubmitted: () -> Unit, onClose: () -> Unit) {
    val viewModel = koinViewModel<SubmitBuildViewModel> { parametersOf(accountId, build.id) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    KeepsDrafts(viewModel.text)
    val isSending by viewModel.isWriting.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    LaunchedEffect(state.isDone) { if (state.isDone) onSubmitted() }
    FeatureScreen(viewModel, snackbar) {
        SubmitBuildDialog(state, build, viewModel.text, isSending, viewModel::submit, viewModel::load) {
            viewModel.tap(AnalyticsButton.CANCEL)
            onClose()
        }
    }
}

@Composable
internal fun SubmitBuildDialog(
    state: SubmitBuildState,
    build: BuildModel,
    text: DraftField,
    isSending: Boolean,
    onSubmit: () -> Unit,
    onRetry: () -> Unit,
    onClose: () -> Unit,
) = StackFormDialog(
    stringResource(Res.string.submit_for_review),
    onClose,
    stringResource(Res.string.submit).takeIf { !state.isLoading && state.error == null },
    onSubmit,
    hasChanges = text.isChanged,
    isSaving = isSending,
) { padding ->
    when {
        state.isLoading -> StackLoading(Modifier.padding(padding))

        state.error != null -> StackErrorState(state.error.asString(), Modifier.padding(padding), onRetry)

        else -> StackFormColumn(padding) {
            state.failure?.let { StackInlineError(it.asString()) }
            CompositionLocalProvider(LocalGroupMargin provides 0.dp) {
                Column {
                    StackListRow(stringResource(Res.string.build), value = build.displayVersion, position = RowPosition(0, 2))
                    StackListRow(stringResource(Res.string.locale), value = languageName(state.locale), position = RowPosition(1, 2))
                }
            }
            StackTextField(
                text.state,
                stringResource(Res.string.what_to_test),
                Modifier.fillMaxWidth(),
                supportingText = stringResource(Res.string.apple_requires_testers_to_know_what_to),
                errorText = text.error?.asString(),
                limit = SubmitBuildViewModel.LIMIT,
                enabled = !isSending,
                minLines = 5,
                maxLines = 14,
                keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences),
            )
        }
    }
}

// Previews

@StackScreenPreview
@Composable
private fun NewGroupPreview() =
    PreviewTheme { NewGroupDialog(GroupFormState(isInternal = true), DraftField("Hikers"), isSaving = false, {}, {}, {}) }

@StackScreenPreview
@Composable
private fun EditGroupPreview() = PreviewTheme {
    EditGroupDialog(GroupFormState(isPublicLinkEnabled = true), DraftField("Hikers"), DraftField(), true, isSaving = false, {}, {}, {})
}

@StackScreenPreview
@Composable
private fun SubmitBuildPreview() = PreviewTheme {
    SubmitBuildDialog(SubmitBuildState(isLoading = false), previewBuilds[1], DraftField("Try the new map."), isSending = false, {}, {}, {})
}
