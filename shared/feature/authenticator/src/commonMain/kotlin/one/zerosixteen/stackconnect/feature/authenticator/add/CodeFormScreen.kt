package one.zerosixteen.stackconnect.feature.authenticator.add

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorPresentation
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackErrorShown
import one.zerosixteen.stackconnect.core.designsystem.component.PrivateInput
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackDisclosure
import one.zerosixteen.stackconnect.core.designsystem.component.StackDropdownField
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSegmentedChoice
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.component.keyMaterial
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.model.OtpAlgorithm
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.account
import one.zerosixteen.stackconnect.core.resources.add_code
import one.zerosixteen.stackconnect.core.resources.advanced
import one.zerosixteen.stackconnect.core.resources.algorithm
import one.zerosixteen.stackconnect.core.resources.android_seconds
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.authenticator
import one.zerosixteen.stackconnect.core.resources.digits
import one.zerosixteen.stackconnect.core.resources.e_g_github
import one.zerosixteen.stackconnect.core.resources.e_mail_or_user_name
import one.zerosixteen.stackconnect.core.resources.edit_code
import one.zerosixteen.stackconnect.core.resources.enter_setup_key
import one.zerosixteen.stackconnect.core.resources.leave_these_as_they_are_unless_the
import one.zerosixteen.stackconnect.core.resources.link_to_an_account
import one.zerosixteen.stackconnect.core.resources.none
import one.zerosixteen.stackconnect.core.resources.optional_shows_which_connected_account
import one.zerosixteen.stackconnect.core.resources.period
import one.zerosixteen.stackconnect.core.resources.required
import one.zerosixteen.stackconnect.core.resources.save
import one.zerosixteen.stackconnect.core.resources.service
import one.zerosixteen.stackconnect.core.resources.setup_key
import one.zerosixteen.stackconnect.core.resources.the_key_the_service_shows_next_to_its_qr
import one.zerosixteen.stackconnect.core.resources.this_key_is_too_short
import one.zerosixteen.stackconnect.core.resources.time_based_totp
import one.zerosixteen.stackconnect.core.resources.type
import one.zerosixteen.stackconnect.core.secrets.NewAuthenticatorCode
import one.zerosixteen.stackconnect.core.security.ProtectedWindow
import one.zerosixteen.stackconnect.feature.authenticator.data.LinkableAccount
import one.zerosixteen.stackconnect.feature.authenticator.otp.OneTimePassword
import one.zerosixteen.stackconnect.feature.authenticator.otp.displayName
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

internal class CodeFormFields(
    val service: TextFieldState = TextFieldState(),
    val account: TextFieldState = TextFieldState(),
    val key: TextFieldState = TextFieldState(),
)

internal class CodeFormActions(
    val onClose: () -> Unit = {},
    val onSave: () -> Unit = {},
    val onLink: (String?) -> Unit = {},
    val onAlgorithm: (OtpAlgorithm) -> Unit = {},
    val onDigits: (Int) -> Unit = {},
    val onPeriod: (Int) -> Unit = {},
    val onProblemClosed: () -> Unit = {},
)

@Composable
internal fun CodeFormScreen(
    mode: FormMode,
    state: CodeFormState,
    fields: CodeFormFields,
    actions: CodeFormActions,
    isNested: Boolean = false,
) {
    val title = when (mode) {
        FormMode.Typed -> Res.string.enter_setup_key
        is FormMode.Scanned -> Res.string.add_code
        is FormMode.Edit -> Res.string.edit_code
    }
    StackFormDialog(
        stringResource(title),
        actions.onClose,
        stringResource(Res.string.save),
        actions.onSave,
        state.hasChanges,
        isSaving = state.isSaving,
        isNested = isNested,
    ) { padding ->
        ProtectedWindow()
        if (state.isLoading) StackLoading(Modifier.padding(padding)) else FormContent(mode, state, fields, actions, padding)
        state.problem?.let {
            TrackErrorShown(it.toString(), AnalyticsErrorPresentation.INLINE, AnalyticsErrorCategory.STORAGE)
            StackErrorDialog(stringResource(Res.string.authenticator), it.asString(), actions.onProblemClosed)
        }
    }
}

@Composable
private fun FormContent(mode: FormMode, state: CodeFormState, fields: CodeFormFields, actions: CodeFormActions, padding: PaddingValues) {
    val isTyped = mode == FormMode.Typed
    StackFormColumn(padding) {
        StackTextField(
            fields.service,
            stringResource(Res.string.service),
            errorText = state.serviceError?.asString(),
            placeholder = stringResource(Res.string.e_g_github),
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Words, imeAction = ImeAction.Next),
        )
        StackTextField(
            fields.account,
            stringResource(Res.string.account),
            placeholder = stringResource(Res.string.e_mail_or_user_name),
            keyboardOptions = KeyboardOptions(
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Email,
                imeAction = if (isTyped) ImeAction.Next else ImeAction.Done,
            ),
        )
        if (isTyped) {
            PrivateInput {
                StackTextField(
                    fields.key,
                    stringResource(Res.string.setup_key),
                    Modifier.keyMaterial(),
                    supportingText = stringResource(Res.string.the_key_the_service_shows_next_to_its_qr),
                    errorText = state.keyError?.asString(),
                    isMonospaced = true,
                    maxLines = KEY_LINES,
                    // The keyboard learns nothing from a password. The text stays visible, to compare it.
                    keyboardOptions = KeyboardOptions(
                        KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                    ),
                )
            }
        }
        val none = stringResource(Res.string.none)
        val names = state.accounts.associate { it.id to "${it.name} · ${it.provider.style.name}" }
        StackDropdownField(
            stringResource(Res.string.link_to_an_account),
            listOf(NO_LINK) + names.keys,
            state.linkedAccount?.id ?: NO_LINK,
            text = { names[it] ?: none },
            onSelect = { id -> actions.onLink(id.takeIf { it != NO_LINK }) },
            supportingText = stringResource(Res.string.optional_shows_which_connected_account),
        )
        when (mode) {
            FormMode.Typed -> AdvancedChoices(state, actions)
            is FormMode.Scanned -> ScannedSettings(state)
            is FormMode.Edit -> Unit
        }
    }
}

private const val KEY_LINES = 3
private const val NO_LINK = ""

@Composable
private fun AdvancedChoices(state: CodeFormState, actions: CodeFormActions) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    Column {
        StackDisclosure(stringResource(Res.string.advanced), isOpen, { isOpen = !isOpen })
        AnimatedVisibility(isOpen) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.betweenFields)) {
                StackListRow(stringResource(Res.string.type), value = stringResource(Res.string.time_based_totp))
                Choice(Res.string.algorithm, OtpAlgorithm.entries, state.algorithm, { it.displayName }, actions.onAlgorithm)
                Choice(Res.string.digits, OneTimePassword.supportedDigits, state.digits, { it.toString() }, actions.onDigits)
                val periods = CodeFormViewModel.periods.associateWith { pluralStringResource(Res.plurals.android_seconds, it, it) }
                Choice(Res.string.period, CodeFormViewModel.periods, state.period, periods::getValue, actions.onPeriod)
                StackSectionFooter(stringResource(Res.string.leave_these_as_they_are_unless_the))
            }
        }
    }
}

@Composable
private fun <T> Choice(title: StringResource, options: List<T>, selected: T, text: (T) -> String, onSelect: (T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Text(stringResource(title), style = MaterialTheme.typography.titleSmall)
        StackSegmentedChoice(options, selected, text, onSelect, Modifier.fillMaxWidth())
    }
}

@Composable
private fun ScannedSettings(state: CodeFormState) {
    Column {
        StackSectionHeader(stringResource(Res.string.advanced))
        val rows = listOf(
            Res.string.type to stringResource(Res.string.time_based_totp),
            Res.string.algorithm to state.algorithm.displayName,
            Res.string.digits to state.digits.toString(),
            Res.string.period to pluralStringResource(Res.plurals.android_seconds, state.period, state.period),
        )
        rows.forEachIndexed { index, (title, value) ->
            StackListRow(stringResource(title), value = value, position = RowPosition(index, rows.size))
        }
    }
}

private val previewAccounts = listOf(
    LinkableAccount("a", "Northwind Studio", ProviderType.APPLE),
    LinkableAccount("b", "Driftwood", ProviderType.GITHUB),
)

@Composable
private fun PreviewForm(mode: FormMode, state: CodeFormState, fields: CodeFormFields = CodeFormFields()) =
    PreviewTheme { CodeFormScreen(mode, state.copy(accounts = previewAccounts), fields, CodeFormActions()) }

@StackScreenPreview
@Composable
private fun TypedFormPreview() = PreviewForm(
    FormMode.Typed,
    CodeFormState(serviceError = UiText.of(Res.string.required), keyError = UiText.of(Res.string.this_key_is_too_short)),
    CodeFormFields(key = TextFieldState("abcd efgh")),
)

@StackScreenPreview
@Composable
private fun ScannedFormPreview() = PreviewForm(
    FormMode.Scanned(NewAuthenticatorCode("Repovale", "dana", "")),
    CodeFormState(linkedAccountId = "b"),
    CodeFormFields(TextFieldState("Repovale"), TextFieldState("dana")),
)

@StackScreenPreview
@Composable
private fun EditFormPreview() = PreviewForm(FormMode.Edit(""), CodeFormState(), CodeFormFields(TextFieldState("Repovale")))
