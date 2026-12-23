package one.zerosixteen.stackconnect.feature.appstore.templates

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.FilterField
import one.zerosixteen.stackconnect.core.catalog.body
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackSearch
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackBottomSheet
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackOverflowMenu
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSkeletonRows
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarHost
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.draft.KeepsForm
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearch
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.model.ReplyTemplateModel
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_template_menu_tip
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.delete
import one.zerosixteen.stackconnect.core.resources.edit
import one.zerosixteen.stackconnect.core.resources.edit_template
import one.zerosixteen.stackconnect.core.resources.message
import one.zerosixteen.stackconnect.core.resources.name
import one.zerosixteen.stackconnect.core.resources.new_template
import one.zerosixteen.stackconnect.core.resources.no_templates
import one.zerosixteen.stackconnect.core.resources.only_you_can_see_this_name_customers
import one.zerosixteen.stackconnect.core.resources.reply_templates
import one.zerosixteen.stackconnect.core.resources.save
import one.zerosixteen.stackconnect.core.resources.save_replies_you_use_often_and_reuse
import one.zerosixteen.stackconnect.core.resources.search_templates
import one.zerosixteen.stackconnect.core.resources.template_name
import one.zerosixteen.stackconnect.core.resources.this_text_pre_fills_the_reply_composer
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.time.Instant

/** The saved replies of an account, over a review. */
@Composable
internal fun ReplyTemplates(accountId: String, onPick: (ReplyTemplateModel) -> Unit, onClose: () -> Unit) {
    val viewModel = koinViewModel<ReplyTemplatesViewModel> { parametersOf(accountId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val form by viewModel.form.collectAsStateWithLifecycle()
    KeepsForm(viewModel, form, TemplateForm.texts, isReady = !state.isLoading, viewModel::reopen)
    val isWriting by viewModel.isWriting.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    FeatureScreen(viewModel, snackbar) {
        StackBottomSheet({
            viewModel.tap(AnalyticsButton.DONE)
            onClose()
        }) {
            TemplateList(
                state,
                TemplateActions(
                    onPick = {
                        viewModel.tap(AnalyticsButton.TEMPLATE)
                        onPick(it)
                    },
                    onAdd = { viewModel.create(AnalyticsButton.ADD) },
                    onCreate = { viewModel.create(AnalyticsButton.CREATE) },
                    onEdit = viewModel::edit,
                    onDelete = viewModel::delete,
                ),
                // The snackbars of the screen are behind the sheet.
                snackbar = snackbar,
            )
        }
        form?.let {
            TrackedScreen(AnalyticsScreen.REPLY_TEMPLATE_FORM) { TemplateDialog(it, isWriting, viewModel::save, viewModel::closeForm) }
        }
    }
}

@Immutable
internal class TemplateActions(
    val onPick: (ReplyTemplateModel) -> Unit = {},
    val onAdd: () -> Unit = {},
    val onCreate: () -> Unit = {},
    val onEdit: (ReplyTemplateModel) -> Unit = {},
    val onDelete: (ReplyTemplateModel) -> Unit = {},
)

@Composable
internal fun TemplateList(
    state: ReplyTemplatesState,
    actions: TemplateActions,
    modifier: Modifier = Modifier,
    snackbar: StackSnackbarState = rememberStackSnackbarState(),
) = Column(modifier.fillMaxWidth()) {
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = Spacing.l),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(Res.string.reply_templates),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
        )
        if (state.templates.isNotEmpty()) {
            StackButton(stringResource(Res.string.new_template), actions.onAdd, emphasis = ButtonEmphasis.TEXT, icon = StackIcons.Add)
        }
    }
    StackSnackbarHost(snackbar)
    when {
        state.isLoading -> StackSkeletonRows(count = 3)

        state.templates.isEmpty() -> StackEmptyState(
            stringResource(Res.string.no_templates),
            message = stringResource(Res.string.save_replies_you_use_often_and_reuse),
            icon = StackIcons.ChatFilled,
            actionText = stringResource(Res.string.new_template),
            onAction = actions.onCreate,
        )

        else -> Templates(state.templates, actions)
    }
}

@Composable
private fun Templates(templates: List<ReplyTemplateModel>, actions: TemplateActions) {
    val query = rememberTextFieldState()
    val text = query.text.trim().toString()
    val found = StackSearch.filter(templates, text) { listOf(it.title, it.body) }
    TrackSearch(text, found.size)
    FilterField(query, stringResource(Res.string.search_templates), Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s))
    if (found.isEmpty()) {
        StackNoResults(text)
        return
    }
    found.forEach { template ->
        key(template.id) {
            StackRow(
                action = RowAction.Click { actions.onPick(template) },
                trailing = {
                    StackOverflowMenu(
                        listOf(
                            listOf(
                                StackAction(stringResource(Res.string.edit), StackIcons.Edit) { actions.onEdit(template) },
                                StackAction(stringResource(Res.string.delete), StackIcons.Delete, isDestructive = true) {
                                    actions.onDelete(template)
                                },
                            ),
                        ),
                    )
                },
                supporting = { Text(template.body, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                name = template.title,
            ) { Text(template.title) }
        }
    }
    StackSectionFooter(stringResource(Res.string.android_template_menu_tip), Modifier.padding(bottom = Spacing.xl))
}

@Composable
internal fun TemplateDialog(form: TemplateForm, isSaving: Boolean, onSave: () -> Unit, onClose: () -> Unit) = StackFormDialog(
    stringResource(if (form.template == null) Res.string.new_template else Res.string.edit_template),
    onClose,
    stringResource(Res.string.save),
    onSave,
    form.hasChanges,
    isSaving = isSaving,
) { padding ->
    StackFormColumn(padding) {
        form.failure?.let { StackInlineError(it.asString()) }
        StackTextField(
            form.title.state,
            stringResource(Res.string.name),
            supportingText = stringResource(Res.string.only_you_can_see_this_name_customers),
            errorText = form.title.error?.asString(),
            placeholder = stringResource(Res.string.template_name),
            enabled = !isSaving,
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
        )
        StackTextField(
            form.body.state,
            stringResource(Res.string.message),
            supportingText = stringResource(Res.string.this_text_pre_fills_the_reply_composer),
            errorText = form.body.error?.asString(),
            enabled = !isSaving,
            minLines = 6,
            maxLines = Int.MAX_VALUE,
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences),
        )
    }
}

private val previewTemplates = listOf(
    ReplyTemplateModel("1", "a", "Thanks", "Thank you for the kind words!", Instant.DISTANT_PAST, Instant.DISTANT_PAST),
    ReplyTemplateModel(
        "2",
        "a",
        "Ask for details",
        "Sorry about that. Could you write to support@example.com with the version you use?",
        Instant.DISTANT_PAST,
        Instant.DISTANT_PAST,
    ),
)

@StackScreenPreview
@Composable
private fun ReplyTemplatesPreview() = PreviewTheme {
    TemplateList(ReplyTemplatesState(isLoading = false, previewTemplates), TemplateActions())
}

@StackScreenPreview
@Composable
private fun NoReplyTemplatesPreview() = PreviewTheme { TemplateList(ReplyTemplatesState(isLoading = false), TemplateActions()) }

@StackScreenPreview
@Composable
private fun TemplateDialogPreview() = PreviewTheme {
    TemplateDialog(remember { TemplateForm(previewTemplates[1]) }, isSaving = false, {}, {})
}
