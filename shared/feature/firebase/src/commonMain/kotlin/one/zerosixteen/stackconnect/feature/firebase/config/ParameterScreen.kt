package one.zerosixteen.stackconnect.feature.firebase.config

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import io.github.r1b2ns.stackcore.RemoteConfigParameterInfo
import io.github.r1b2ns.stackcore.RemoteConfigValueContent
import io.github.r1b2ns.stackcore.RemoteConfigValueInfo
import io.github.r1b2ns.stackcore.RemoteConfigValueType
import io.ktor.client.request.parameter
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.OptionSheet
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackCardSection
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackDropdownField
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackIconButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackManagedValueRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSegmentedChoice
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.component.StackToggleRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.add_condition_value
import one.zerosixteen.stackconnect.core.resources.android_rc_new_condition_value
import one.zerosixteen.stackconnect.core.resources.android_rc_parameter_gone
import one.zerosixteen.stackconnect.core.resources.are_you_sure_you_want_to_delete_this_beab
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.condition_values
import one.zerosixteen.stackconnect.core.resources.condition_values_override_the_default
import one.zerosixteen.stackconnect.core.resources.data_type
import one.zerosixteen.stackconnect.core.resources.default_value
import one.zerosixteen.stackconnect.core.resources.delete
import one.zerosixteen.stackconnect.core.resources.delete_parameter
import one.zerosixteen.stackconnect.core.resources.description
import one.zerosixteen.stackconnect.core.resources.name
import one.zerosixteen.stackconnect.core.resources.optional_description
import one.zerosixteen.stackconnect.core.resources.parameter
import one.zerosixteen.stackconnect.core.resources.parameter_name
import one.zerosixteen.stackconnect.core.resources.remote_config_managed_note
import one.zerosixteen.stackconnect.core.resources.remove
import one.zerosixteen.stackconnect.core.resources.save
import one.zerosixteen.stackconnect.core.resources.the_apps_compiled_in_default_value_will
import one.zerosixteen.stackconnect.core.resources.use_in_app_default
import one.zerosixteen.stackconnect.core.resources.value
import one.zerosixteen.stackconnect.core.resources.value_cd42
import one.zerosixteen.stackconnect.feature.firebase.common.FailureActions
import one.zerosixteen.stackconnect.feature.firebase.common.FailureView
import one.zerosixteen.stackconnect.feature.firebase.common.LoadState
import org.jetbrains.compose.resources.stringResource

internal class ParameterActions(
    val onSave: () -> Unit = {},
    val onDelete: () -> Unit = {},
    val onAddValue: (String) -> Unit = {},
    val onRemoveValue: (ValueField) -> Unit = {},
    val onTap: (AnalyticsButton) -> Unit = {},
    val failure: FailureActions = FailureActions(onBack = {}),
)

/** @param onClose `null` in the pane beside the list. */
@Composable
internal fun ParameterScreen(
    state: ParameterState,
    actions: ParameterActions,
    snackbar: StackSnackbarState,
    onClose: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val failure = state.load.blocking(hasContent = state.form != null || state.isGone)
    StackScaffold(
        topBar = {
            StackTopAppBar(
                state.form
                    ?.name
                    ?.text
                    ?.toString()
                    ?: stringResource(Res.string.parameter),
                onBack = onClose,
                isClose = true,
                actions = if (state.form == null) {
                    emptyList()
                } else {
                    listOf(StackAction(stringResource(Res.string.save), StackIcons.Save, onClick = actions.onSave))
                },
                scrollBehavior = it,
            )
        },
        modifier = modifier,
        snackbar = snackbar,
    ) { padding ->
        when {
            failure != null -> FailureView(failure, actions.failure, Modifier.padding(padding))

            state.isGone -> StackEmptyState(
                stringResource(Res.string.android_rc_parameter_gone),
                Modifier.padding(padding),
                icon = StackIcons.Tune,
            )

            state.form == null -> StackLoading(Modifier.padding(padding))

            else -> ParameterFields(state.form, state.conditions, actions, padding)
        }
    }
}

@Composable
internal fun ParameterFields(form: ParameterForm, conditions: List<String>, actions: ParameterActions, padding: PaddingValues) =
    StackFormColumn(padding) {
        IdentityFields(form)
        StackCardSection(title = stringResource(Res.string.default_value)) { ValueFields(form.default, form.type, actions.onRemoveValue) }
        if (!form.isNew) {
            ConditionValues(form, conditions, actions)
            DeleteParameter(form, actions)
        }
    }

@Composable
private fun IdentityFields(form: ParameterForm) {
    val names = form.types.associateWith { it.title.asString() }
    StackTextField(
        form.name,
        stringResource(Res.string.name),
        errorText = form.nameError?.asString(),
        placeholder = stringResource(Res.string.parameter_name),
        isMonospaced = true,
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next),
    )
    StackTextField(
        form.description,
        stringResource(Res.string.description),
        placeholder = stringResource(Res.string.optional_description),
        maxLines = 4,
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences),
    )
    StackDropdownField(
        stringResource(Res.string.data_type),
        form.types,
        form.type ?: RemoteConfigValueType.Text,
        { names.getValue(it) },
        { form.type = it },
    )
}

@Composable
private fun ConditionValues(form: ParameterForm, conditions: List<String>, actions: ParameterActions) {
    var isPicking by rememberSaveable { mutableStateOf(false) }
    val unused = conditions - form.values.mapNotNull { it.condition }.toSet()
    StackCardSection(
        title = stringResource(Res.string.condition_values),
        footer = stringResource(Res.string.condition_values_override_the_default),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.betweenFields)) {
            form.values.forEach { field -> key(field) { ValueFields(field, form.type, actions.onRemoveValue) } }
            if (unused.isNotEmpty()) {
                StackButton(
                    stringResource(Res.string.add_condition_value),
                    { isPicking = true },
                    emphasis = ButtonEmphasis.TONAL,
                    icon = StackIcons.Add,
                )
            }
        }
    }
    if (isPicking) {
        OptionSheet(stringResource(Res.string.android_rc_new_condition_value), unused, null, { it }, {
            isPicking = false
            actions.onAddValue(it)
        }, { isPicking = false })
    }
}

/** A value of the default or of one condition. */
@Composable
private fun ValueFields(field: ValueField, type: RemoteConfigValueType?, onRemove: (ValueField) -> Unit) = StackCard(
    title = field.condition,
    accessory = if (field.condition == null || field.managedTitle != null) {
        null
    } else {
        {
            StackIconButton(
                StackIcons.Delete,
                "${stringResource(Res.string.remove)}: ${field.condition}",
                { onRemove(field) },
            )
        }
    },
) {
    if (field.managedTitle != null) {
        StackManagedValueRow(field.managedTitle.asString(), stringResource(Res.string.remote_config_managed_note))
    } else {
        StackToggleRow(
            stringResource(Res.string.use_in_app_default),
            field.usesAppDefault,
            { field.usesAppDefault = it },
            subtitle = if (field.usesAppDefault) stringResource(Res.string.the_apps_compiled_in_default_value_will) else null,
        )
        if (!field.usesAppDefault) ValueInput(field, type)
    }
}

@Composable
private fun ValueInput(field: ValueField, type: RemoteConfigValueType?) {
    if (type == RemoteConfigValueType.Boolean) {
        StackSegmentedChoice(
            listOf("true", "false"),
            field.text.text.toString(),
            { it },
            { field.text.setTextAndPlaceCursorAtEnd(it) },
        )
        return
    }
    val isJson = type == RemoteConfigValueType.Json
    val isNumber = type == RemoteConfigValueType.Number
    StackTextField(
        field.text,
        stringResource(Res.string.value),
        supportingText = field.warning(type)?.asString(),
        placeholder = when {
            isJson -> "{}"
            isNumber -> "0"
            else -> stringResource(Res.string.value_cd42)
        },
        isMonospaced = isJson,
        minLines = if (isJson) JSON_LINES else 1,
        maxLines = if (isNumber) 1 else MAX_LINES,
        keyboardOptions = KeyboardOptions(
            autoCorrectEnabled = false,
            keyboardType = if (isNumber) KeyboardType.Decimal else KeyboardType.Text,
        ),
    )
}

@Composable
private fun DeleteParameter(form: ParameterForm, actions: ParameterActions) {
    var isAsked by rememberSaveable { mutableStateOf(false) }
    val delete = stringResource(Res.string.delete_parameter)
    StackButton(delete, {
        actions.onTap(AnalyticsButton.DELETE)
        isAsked = true
    }, emphasis = ButtonEmphasis.TEXT, icon = StackIcons.Delete, isDestructive = true)
    if (isAsked) {
        StackConfirmDialog(
            delete,
            stringResource(Res.string.are_you_sure_you_want_to_delete_this_beab, form.trimmedName),
            stringResource(Res.string.delete),
            {
                isAsked = false
                actions.onDelete()
            },
            { isAsked = false },
            isDestructive = true,
        )
    }
}

private const val JSON_LINES = 4
private const val MAX_LINES = 12

private fun textValue(text: String) = RemoteConfigValueInfo(RemoteConfigValueContent.Text(text))

@Composable
private fun PreviewParameter(info: RemoteConfigParameterInfo) = PreviewTheme {
    ParameterScreen(
        ParameterState(LoadState(isSyncing = false), ParameterForm(info), conditions = listOf("iOS users", "Beta testers", "Brazil")),
        ParameterActions(),
        rememberStackSnackbarState(),
        onClose = {},
    )
}

@StackScreenPreview
@Composable
private fun BooleanParameterPreview() = PreviewParameter(
    RemoteConfigParameterInfo(
        "shade_forecast_enabled",
        group = null,
        textValue("false"),
        mapOf("Beta testers" to textValue("true"), "iOS users" to RemoteConfigValueInfo(RemoteConfigValueContent.InAppDefault)),
        "Shows the shade forecast layer on routes",
        RemoteConfigValueType.Boolean,
    ),
)

@StackScreenPreview
@Composable
private fun JsonParameterPreview() = PreviewParameter(
    RemoteConfigParameterInfo(
        "map_style_config",
        group = "Maps",
        textValue("{ \"darkMode\": "),
        mapOf("Brazil" to RemoteConfigValueInfo(RemoteConfigValueContent.Personalization("p13n", "{}"))),
        description = null,
        RemoteConfigValueType.Json,
    ),
)
