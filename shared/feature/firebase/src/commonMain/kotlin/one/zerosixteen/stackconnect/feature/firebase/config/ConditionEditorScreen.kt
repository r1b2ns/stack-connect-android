package one.zerosixteen.stackconnect.feature.firebase.config

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.r1b2ns.stackcore.RemoteConfigConditionInfo
import io.github.r1b2ns.stackcore.RemoteConfigTagColor
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonSize
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCardSection
import one.zerosixteen.stackconnect.core.designsystem.component.StackColorPicker
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackLogicConnector
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.component.StackToggleRow
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.draft.KeepsForm
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.monospace
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.providers.firebase.RemoteConfigRule
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.add_at_least_one_rule
import one.zerosixteen.stackconnect.core.resources.add_rule
import one.zerosixteen.stackconnect.core.resources.all_rules_must_apply_and
import one.zerosixteen.stackconnect.core.resources.and
import one.zerosixteen.stackconnect.core.resources.android_firebase_uncertain
import one.zerosixteen.stackconnect.core.resources.android_rc_check_again
import one.zerosixteen.stackconnect.core.resources.android_rc_condition_gone
import one.zerosixteen.stackconnect.core.resources.android_rc_condition_unknown
import one.zerosixteen.stackconnect.core.resources.android_rc_expression_missing
import one.zerosixteen.stackconnect.core.resources.applies_if
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.color
import one.zerosixteen.stackconnect.core.resources.complete_every_rule_to_see_the
import one.zerosixteen.stackconnect.core.resources.create
import one.zerosixteen.stackconnect.core.resources.create_condition
import one.zerosixteen.stackconnect.core.resources.description
import one.zerosixteen.stackconnect.core.resources.edit_condition
import one.zerosixteen.stackconnect.core.resources.edit_expression_manually
import one.zerosixteen.stackconnect.core.resources.expression
import one.zerosixteen.stackconnect.core.resources.name
import one.zerosixteen.stackconnect.core.resources.new_condition
import one.zerosixteen.stackconnect.core.resources.not_now
import one.zerosixteen.stackconnect.core.resources.optional_description
import one.zerosixteen.stackconnect.core.resources.renaming_also_updates_the_parameters
import one.zerosixteen.stackconnect.core.resources.save
import one.zerosixteen.stackconnect.core.resources.the_condition_is_published_to_firebase
import one.zerosixteen.stackconnect.core.resources.this_expression_uses_forms_the_rule
import one.zerosixteen.stackconnect.feature.firebase.common.FailureActions
import one.zerosixteen.stackconnect.feature.firebase.common.FailureView
import one.zerosixteen.stackconnect.feature.firebase.common.LoadState
import one.zerosixteen.stackconnect.feature.firebase.common.failureActions
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

internal class ConditionEditorActions(
    val onSave: () -> Unit = {},
    val onAddRule: () -> Unit = {},
    val onRemoveRule: (RuleForm) -> Unit = {},
    val onCheckAgain: () -> Unit = {},
    val onCloseUnknown: () -> Unit = {},
    val failure: FailureActions = FailureActions(onBack = {}),
)

/** @param onClose with `true` when the condition was published. */
@Composable
internal fun ConditionEditor(
    accountId: String,
    projectId: String,
    name: String?,
    navigator: Navigator,
    onClose: (isSaved: Boolean) -> Unit,
) {
    val viewModel = koinViewModel<ConditionEditorViewModel> { parametersOf(accountId, projectId, name) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    KeepsForm(viewModel, state.form, ConditionForm.texts)
    val isSaving by viewModel.isWriting.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val cancel = {
        viewModel.tap(AnalyticsButton.CANCEL)
        onClose(false)
    }
    LaunchedEffect(state.isDone) { if (state.isDone) onClose(true) }
    FeatureScreen(viewModel, snackbar) {
        ConditionEditorScreen(
            state,
            name == null,
            ConditionEditorActions(
                viewModel::save,
                viewModel::addRule,
                viewModel::removeRule,
                viewModel::checkAgain,
                viewModel::closeUnknown,
                failureActions(viewModel, accountId, navigator, cancel, viewModel::retry),
            ),
            snackbar,
            isSaving,
            onClose = cancel,
        )
    }
}

@Composable
internal fun ConditionEditorScreen(
    state: ConditionEditorState,
    isNew: Boolean,
    actions: ConditionEditorActions,
    snackbar: StackSnackbarState,
    isSaving: Boolean,
    onClose: () -> Unit,
) {
    val save = stringResource(if (isNew) Res.string.create_condition else Res.string.save)
    StackFormDialog(
        stringResource(if (isNew) Res.string.new_condition else Res.string.edit_condition),
        onClose = { if (!isSaving) onClose() },
        confirmText = stringResource(if (isNew) Res.string.create else Res.string.save).takeIf { state.form != null },
        onConfirm = actions.onSave,
        hasChanges = state.form?.hasChanges == true && !state.isDone,
        isSaving = isSaving,
        snackbar = snackbar,
    ) { padding ->
        val failure = state.load.blocking(hasContent = state.form != null || state.isGone)
        when {
            failure != null -> FailureView(failure, actions.failure, Modifier.padding(padding))

            state.isGone -> StackEmptyState(
                stringResource(Res.string.android_rc_condition_gone),
                Modifier.padding(padding),
                icon = StackIcons.FilterList,
            )

            state.form == null -> StackLoading(Modifier.padding(padding))

            else -> ConditionFields(state.form, state.apps, save, actions, isSaving, padding)
        }
        if (state.isUnknown) UnknownDialog(actions)
    }
}

@Composable
private fun UnknownDialog(actions: ConditionEditorActions) = StackConfirmDialog(
    stringResource(Res.string.android_firebase_uncertain),
    stringResource(Res.string.android_rc_condition_unknown),
    stringResource(Res.string.android_rc_check_again),
    actions.onCheckAgain,
    actions.onCloseUnknown,
    dismissText = stringResource(Res.string.not_now),
)

@Composable
private fun ConditionFields(
    form: ConditionForm,
    apps: AppChoices,
    save: String,
    actions: ConditionEditorActions,
    isSaving: Boolean,
    padding: PaddingValues,
) = StackFormColumn(padding) {
    StackTextField(
        form.name,
        stringResource(Res.string.name),
        supportingText = if (form.isNew) null else stringResource(Res.string.renaming_also_updates_the_parameters),
        errorText = form.nameError?.asString(),
        limit = MAX_CONDITION_NAME,
        enabled = !isSaving,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
    )
    StackTextField(
        form.description,
        stringResource(Res.string.description),
        placeholder = stringResource(Res.string.optional_description),
        enabled = !isSaving,
        maxLines = 4,
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences),
    )
    StackCardSection(title = stringResource(Res.string.color)) {
        val names = conditionColors.associateWith { stringResource(it.title) }
        StackColorPicker(conditionColors, form.color, { it.color }, { names.getValue(it) }, { form.color = it })
    }
    if (!form.isManual) Rules(form, apps, actions)
    Expression(form, isSaving)
    StackCardSection(footer = stringResource(Res.string.the_condition_is_published_to_firebase)) {
        StackButton(save, actions.onSave, Modifier.fillMaxWidth(), size = ButtonSize.MEDIUM, isBusy = isSaving)
    }
}

@Composable
private fun Rules(form: ConditionForm, apps: AppChoices, actions: ConditionEditorActions) = StackCardSection(
    title = stringResource(Res.string.applies_if),
    footer = stringResource(if (form.rules.isEmpty()) Res.string.add_at_least_one_rule else Res.string.all_rules_must_apply_and),
) {
    form.rules.forEachIndexed { index, rule ->
        key(rule) {
            if (index > 0) StackLogicConnector(stringResource(Res.string.and))
            RuleFields(rule, apps) { actions.onRemoveRule(rule) }
        }
    }
    StackButton(
        stringResource(Res.string.add_rule),
        actions.onAddRule,
        Modifier.padding(top = Spacing.m),
        emphasis = ButtonEmphasis.TONAL,
        icon = StackIcons.Add,
    )
}

@Composable
private fun Expression(form: ConditionForm, isSaving: Boolean) {
    val missing = stringResource(Res.string.android_rc_expression_missing).takeIf { form.hasExpressionError && form.expression == null }
    StackCardSection(
        title = stringResource(Res.string.expression),
        footer = if (form.isUnsupported) stringResource(Res.string.this_expression_uses_forms_the_rule) else null,
    ) {
        if (form.isManual) {
            StackTextField(
                form.manual,
                stringResource(Res.string.expression),
                errorText = missing,
                placeholder = "device.os == 'ios'",
                enabled = !isSaving,
                isMonospaced = true,
                minLines = 3,
                maxLines = 10,
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Ascii),
            )
        } else {
            val expression = form.expression
            if (expression != null) {
                SelectionContainer { Text(expression, style = MaterialTheme.typography.bodyMedium.monospace()) }
            } else {
                Text(
                    missing ?: stringResource(Res.string.complete_every_rule_to_see_the),
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    color = if (missing == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        StackToggleRow(
            stringResource(Res.string.edit_expression_manually),
            form.isManual,
            form::editManually,
            Modifier.padding(top = Spacing.m),
            position = RowPosition(0, 1),
        )
    }
}

@Composable
private fun PreviewEditor(condition: RemoteConfigConditionInfo?, change: ConditionEditorState.() -> ConditionEditorState = { this }) =
    PreviewTheme {
        val state = ConditionEditorState(LoadState(isSyncing = false), ConditionForm(condition), apps = AppChoices.Loaded(emptyList()))
        ConditionEditorScreen(
            state.change(),
            condition == null,
            ConditionEditorActions(),
            rememberStackSnackbarState(),
            isSaving = false,
            onClose = {},
        )
    }

@StackScreenPreview
@Composable
private fun NewConditionPreview() = PreviewEditor(null)

@StackScreenPreview
@Composable
private fun RulesPreview() = PreviewEditor(
    RemoteConfigConditionInfo(
        "Beta testers",
        "app.userProperty['beta_tester'].exactlyMatches(['true']) && percent('beta') between 0 and 10",
        RemoteConfigTagColor.Purple,
        null,
    ),
)

@StackScreenPreview
@Composable
private fun ManualExpressionPreview() = PreviewEditor(
    RemoteConfigConditionInfo("Phones", "device.os == 'ios' || device.os == 'android'", RemoteConfigTagColor.Teal, "Not the web"),
)

@StackScreenPreview
@Composable
private fun UnknownResultPreview() = PreviewEditor(null) { copy(isUnknown = true) }
