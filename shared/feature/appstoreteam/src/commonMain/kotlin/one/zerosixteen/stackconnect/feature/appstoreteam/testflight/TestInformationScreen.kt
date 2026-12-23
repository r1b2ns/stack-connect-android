package one.zerosixteen.stackconnect.feature.appstoreteam.testflight

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.KeepsDrafts
import one.zerosixteen.stackconnect.core.appstoreui.rememberCopy
import one.zerosixteen.stackconnect.core.designsystem.component.StackCopyButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFlowActions
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSecretField
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberGuardedClose
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.model.BetaAppLocalizationModel
import one.zerosixteen.stackconnect.core.model.ReviewContactModel
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_copy_user_name
import one.zerosixteen.stackconnect.core.resources.android_no_beta_contact
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.beta_app_description
import one.zerosixteen.stackconnect.core.resources.contact_information
import one.zerosixteen.stackconnect.core.resources.email
import one.zerosixteen.stackconnect.core.resources.feedback_email
import one.zerosixteen.stackconnect.core.resources.first_name
import one.zerosixteen.stackconnect.core.resources.last_name
import one.zerosixteen.stackconnect.core.resources.password
import one.zerosixteen.stackconnect.core.resources.phone_number
import one.zerosixteen.stackconnect.core.resources.save
import one.zerosixteen.stackconnect.core.resources.sign_in_information
import one.zerosixteen.stackconnect.core.resources.sign_in_required
import one.zerosixteen.stackconnect.core.resources.syncing
import one.zerosixteen.stackconnect.core.resources.test_information
import one.zerosixteen.stackconnect.core.resources.use_international_format_with_country
import one.zerosixteen.stackconnect.core.resources.user_name
import one.zerosixteen.stackconnect.core.security.ProtectedWindow
import one.zerosixteen.stackconnect.core.sync.data.TestInformation
import one.zerosixteen.stackconnect.feature.appstoreteam.common.PersonField
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun TestInformationEditor(accountId: String, appId: String, onBack: () -> Unit) {
    val viewModel = koinViewModel<TestInformationViewModel> { parametersOf(accountId, appId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Not the password.
    viewModel.form.run { KeepsDrafts(description, feedbackEmail, firstName, lastName, phone, email, userName) }
    val isSaving by viewModel.isWriting.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val copy = rememberCopy()
    LaunchedEffect(state.isSaved) { if (state.isSaved) onBack() }
    FeatureScreen(viewModel, snackbar) {
        TestInformationScreen(
            state,
            viewModel.form,
            isSaving,
            snackbar,
            onBack = rememberGuardedClose(viewModel.form.hasChanges && !state.isSaved, onBack),
            onSave = viewModel::save,
            onRetry = viewModel::load,
            onCopy = {
                viewModel.tap(AnalyticsButton.COPY)
                copy(it)
            },
        )
    }
}

@Composable
internal fun TestInformationScreen(
    state: TestInformationState,
    form: TestInformationForm,
    isSaving: Boolean,
    snackbar: StackSnackbarState,
    onBack: () -> Unit,
    onSave: () -> Unit,
    onRetry: () -> Unit,
    onCopy: (String) -> Unit,
    modifier: Modifier = Modifier,
) = StackScaffold(
    topBar = {
        StackTopAppBar(
            stringResource(Res.string.test_information),
            subtitle = state.appName,
            onBack = onBack,
            scrollBehavior = it,
        )
    },
    modifier = modifier,
    snackbar = snackbar,
    syncLabel = stringResource(Res.string.syncing).takeIf { isSaving },
    bottomBar = {
        if (state.canEdit && !state.isLoading && state.error == null) {
            StackFlowActions(stringResource(Res.string.save), onSave, isPrimaryBusy = isSaving)
        }
    },
) { padding ->
    when {
        state.isLoading -> {
            StackLoading(Modifier.padding(padding))
        }

        state.error != null -> {
            StackErrorState(state.error.asString(), Modifier.padding(padding), onRetry)
        }

        else -> {
            // It holds the password of the demo account.
            ProtectedWindow()
            Fields(state, form, isSaving || !state.canEdit, padding, onCopy)
        }
    }
}

@Composable
private fun Fields(
    state: TestInformationState,
    form: TestInformationForm,
    isLocked: Boolean,
    padding: PaddingValues,
    onCopy: (String) -> Unit,
) = StackFormColumn(padding) {
    state.failure?.let { StackInlineError(it.asString()) }
    StackTextField(
        form.description.state,
        stringResource(Res.string.beta_app_description),
        Modifier.fillMaxWidth(),
        errorText = form.description.error?.asString(),
        limit = TestInformationForm.DESCRIPTION_LIMIT,
        enabled = !isLocked,
        minLines = 4,
        maxLines = 12,
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences),
    )
    PersonField(form.feedbackEmail, Res.string.feedback_email, isLocked, KeyboardType.Email, ContentType.EmailAddress)
    if (!state.hasContact) {
        StackMessageCard(stringResource(Res.string.android_no_beta_contact), tone = StatusTone.WARNING)
        return@StackFormColumn
    }
    StackSectionHeader(stringResource(Res.string.contact_information))
    PersonField(form.firstName, Res.string.first_name, isLocked)
    PersonField(form.lastName, Res.string.last_name, isLocked)
    PersonField(
        form.phone,
        Res.string.phone_number,
        isLocked,
        KeyboardType.Phone,
        ContentType.PhoneNumber,
        supportingText = stringResource(Res.string.use_international_format_with_country),
    )
    PersonField(form.email, Res.string.email, isLocked, KeyboardType.Email, ContentType.EmailAddress)
    StackSectionHeader(stringResource(Res.string.sign_in_information))
    FormSwitch(Res.string.sign_in_required, form.isSignInRequired, isLocked) { form.isSignInRequired = it }
    if (form.isSignInRequired) {
        StackTextField(
            form.userName.state,
            stringResource(Res.string.user_name),
            Modifier.fillMaxWidth(),
            errorText = form.userName.error?.asString(),
            enabled = !isLocked,
            trailing = {
                StackCopyButton(
                    { onCopy(form.userName.text) },
                    label = stringResource(Res.string.android_copy_user_name),
                    enabled = form.userName.text.isNotBlank(),
                )
            },
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
        )
        StackSecretField(
            form.password.state,
            stringResource(Res.string.password),
            Modifier.fillMaxWidth(),
            errorText = form.password.error?.asString(),
            enabled = !isLocked,
        )
    }
}

@Composable
private fun PreviewInformation(state: TestInformationState, change: TestInformationForm.() -> Unit = {}) = PreviewTheme {
    val form = remember {
        TestInformationForm().apply {
            load(
                TestInformation(
                    ReviewContactModel("1", "Ana", "Souza", "ana@example.com", "+1 555 0100", "demo@example.com", "demo", true),
                    BetaAppLocalizationModel("1", "en-US", "beta@example.com", "Plan your next hike."),
                ),
            )
            change()
        }
    }
    TestInformationScreen(state, form, isSaving = false, rememberStackSnackbarState(), {}, {}, {}, {})
}

@StackScreenPreview
@Composable
private fun TestInformationPreview() = PreviewInformation(TestInformationState(isLoading = false, appName = "Trailhead", canEdit = true))

@StackScreenPreview
@Composable
private fun TestInformationErrorsPreview() = PreviewInformation(TestInformationState(isLoading = false, canEdit = true)) {
    phone.state.setTextAndPlaceCursorAtEnd("555")
    lastName.state.setTextAndPlaceCursorAtEnd("")
    check(hasContact = true)
}

@StackScreenPreview
@Composable
private fun NoContactPreview() = PreviewInformation(TestInformationState(isLoading = false, hasContact = false, canEdit = true))
