package one.zerosixteen.stackconnect.feature.appstore.version

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackCopyButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackSecretField
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.component.StackToggleRow
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.model.ReviewContactModel
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_no_review_details
import one.zerosixteen.stackconnect.core.resources.app_review_information
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.contact_information
import one.zerosixteen.stackconnect.core.resources.demo_account_name
import one.zerosixteen.stackconnect.core.resources.demo_account_password
import one.zerosixteen.stackconnect.core.resources.demo_account_required
import one.zerosixteen.stackconnect.core.resources.email
import one.zerosixteen.stackconnect.core.resources.first_name
import one.zerosixteen.stackconnect.core.resources.last_name
import one.zerosixteen.stackconnect.core.resources.notes
import one.zerosixteen.stackconnect.core.resources.phone
import one.zerosixteen.stackconnect.core.resources.save
import one.zerosixteen.stackconnect.core.security.ProtectedWindow
import one.zerosixteen.stackconnect.feature.appstore.common.DraftField
import one.zerosixteen.stackconnect.feature.appstore.common.ScreenScope
import one.zerosixteen.stackconnect.feature.appstore.common.rememberCopy
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun ReviewContact(accountId: String, versionId: String, onSaved: () -> Unit, onClose: () -> Unit) = ScreenScope {
    val viewModel = koinViewModel<ReviewContactViewModel> { parametersOf(accountId, versionId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isWriting by viewModel.isWriting.collectAsStateWithLifecycle()
    val copy = rememberCopy()
    LaunchedEffect(state.isSaved) { if (state.isSaved) onSaved() }
    TrackedScreen(viewModel.screen) {
        ReviewContactDialog(state, viewModel.form, isWriting, viewModel::save, viewModel::load, onClose) {
            viewModel.tap(AnalyticsButton.COPY)
            copy(it)
        }
    }
}

@Composable
internal fun ReviewContactDialog(
    state: ReviewContactState,
    form: ReviewContactForm,
    isSaving: Boolean,
    onSave: () -> Unit,
    onRetry: () -> Unit,
    onClose: () -> Unit,
    onCopy: (String) -> Unit,
) = StackFormDialog(
    stringResource(Res.string.app_review_information),
    onClose,
    stringResource(Res.string.save).takeIf { !state.isLoading && state.error == null && !state.isMissing },
    onSave,
    form.hasChanges,
    isSaving = isSaving,
) { padding ->
    when {
        state.isLoading -> {
            StackLoading(Modifier.padding(padding))
        }

        state.error != null -> {
            StackErrorState(state.error.asString(), Modifier.padding(padding), onRetry)
        }

        state.isMissing -> {
            StackEmptyState(
                stringResource(Res.string.app_review_information),
                Modifier.padding(padding),
                stringResource(Res.string.android_no_review_details),
                StackIcons.VerifiedUser,
            )
        }

        else -> {
            // It holds the password of the demo account.
            ProtectedWindow()
            Fields(state, form, isSaving, padding, onCopy)
        }
    }
}

@Composable
private fun Fields(
    state: ReviewContactState,
    form: ReviewContactForm,
    isSaving: Boolean,
    padding: PaddingValues,
    onCopy: (String) -> Unit,
) =
    StackFormColumn(padding) {
        state.failure?.let { StackInlineError(it.asString()) }
        StackToggleRow(
            stringResource(Res.string.demo_account_required),
            form.isDemoRequired,
            { form.isDemoRequired = it },
            enabled = !isSaving,
            position = RowPosition(0, 1),
        )
        if (form.isDemoRequired) {
            ContactField(Res.string.demo_account_name, form.demoName, isSaving, KeyboardType.Email) {
                StackCopyButton({ onCopy(form.demoName.text) })
            }
            StackSecretField(
                form.demoPassword.state,
                stringResource(Res.string.demo_account_password),
                errorText = form.demoPassword.error?.asString(),
                enabled = !isSaving,
                imeAction = ImeAction.Next,
            )
        }
        Heading(Res.string.contact_information)
        ContactField(Res.string.first_name, form.firstName, isSaving, KeyboardType.Text, KeyboardCapitalization.Words)
        ContactField(Res.string.last_name, form.lastName, isSaving, KeyboardType.Text, KeyboardCapitalization.Words)
        ContactField(Res.string.email, form.email, isSaving, KeyboardType.Email)
        ContactField(Res.string.phone, form.phone, isSaving, KeyboardType.Phone)
        Heading(Res.string.notes)
        StackTextField(
            form.notes.state,
            stringResource(Res.string.notes),
            errorText = form.notes.error?.asString(),
            limit = ReviewContactForm.NOTES_LIMIT,
            enabled = !isSaving,
            minLines = 4,
            maxLines = 12,
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences),
        )
    }

@Composable
private fun Heading(title: StringResource) =
    Text(stringResource(title), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)

@Composable
private fun ContactField(
    title: StringResource,
    field: DraftField,
    isSaving: Boolean,
    keyboard: KeyboardType,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.None,
    trailing: (@Composable () -> Unit)? = null,
) = StackTextField(
    field.state,
    stringResource(title),
    errorText = field.error?.asString(),
    enabled = !isSaving,
    trailing = trailing,
    keyboardOptions = KeyboardOptions(capitalization, autoCorrectEnabled = false, keyboardType = keyboard, imeAction = ImeAction.Next),
)

@Composable
private fun PreviewContact(state: ReviewContactState, change: ReviewContactForm.() -> Unit = {}) = PreviewTheme {
    val form = remember {
        ReviewContactForm().apply {
            load(
                ReviewContactModel(
                    "1",
                    "Ana",
                    "Souza",
                    "ana@example.com",
                    "+1 555 0100",
                    "demo@example.com",
                    "demo",
                    true,
                    "Use the demo trail.",
                ),
            )
            change()
        }
    }
    ReviewContactDialog(state, form, isSaving = false, {}, {}, {}, {})
}

@StackScreenPreview
@Composable
private fun ReviewContactPreview() = PreviewContact(ReviewContactState(isLoading = false))

@StackScreenPreview
@Composable
private fun ReviewContactErrorsPreview() = PreviewContact(ReviewContactState(isLoading = false)) {
    val _ = apply { phone.state.edit { replace(0, length, "555") } }.check()
}

@StackScreenPreview
@Composable
private fun MissingReviewContactPreview() = PreviewContact(ReviewContactState(isLoading = false, isMissing = true))
