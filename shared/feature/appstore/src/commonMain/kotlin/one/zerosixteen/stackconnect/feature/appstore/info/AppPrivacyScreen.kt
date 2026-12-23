package one.zerosixteen.stackconnect.feature.appstore.info

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.DraftField
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.languageName
import one.zerosixteen.stackconnect.core.common.onFailure
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorState
import one.zerosixteen.stackconnect.core.designsystem.component.StackExternalLink
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSkeletonRows
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.draft.FormTexts
import one.zerosixteen.stackconnect.core.designsystem.draft.KeepsForm
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.colors
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.AppInfoLocalizationModel
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.providers.errors.AppStoreErrors
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.a_url_that_links_to_your_privacy_policy
import one.zerosixteen.stackconnect.core.resources.a_url_where_users_can_modify_their
import one.zerosixteen.stackconnect.core.resources.android_has_privacy_data
import one.zerosixteen.stackconnect.core.resources.android_no_privacy_data
import one.zerosixteen.stackconnect.core.resources.android_url_invalid
import one.zerosixteen.stackconnect.core.resources.app_privacy
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.data_collection_declarations_privacy
import one.zerosixteen.stackconnect.core.resources.manage_data_collection
import one.zerosixteen.stackconnect.core.resources.no_localizations
import one.zerosixteen.stackconnect.core.resources.no_localizations_found_for_this_app
import one.zerosixteen.stackconnect.core.resources.no_privacy_policy_url
import one.zerosixteen.stackconnect.core.resources.optional_inline_privacy_policy_text
import one.zerosixteen.stackconnect.core.resources.privacy_by_locale
import one.zerosixteen.stackconnect.core.resources.privacy_choices_url
import one.zerosixteen.stackconnect.core.resources.privacy_policy_text
import one.zerosixteen.stackconnect.core.resources.privacy_policy_url
import one.zerosixteen.stackconnect.core.resources.privacy_updated
import one.zerosixteen.stackconnect.core.resources.refresh
import one.zerosixteen.stackconnect.core.resources.save
import one.zerosixteen.stackconnect.core.resources.syncing
import one.zerosixteen.stackconnect.core.resources.tap_a_locale_to_edit_the_privacy_policy
import one.zerosixteen.stackconnect.feature.appstore.common.AppStoreLinks
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Stable
class PrivacyForm(val localization: AppInfoLocalizationModel) {
    val policyUrl = DraftField(localization.privacyPolicyUrl)
    val choicesUrl = DraftField(localization.privacyChoicesUrl)
    val policyText = DraftField(localization.privacyPolicyText)
    var failure: UiText? by mutableStateOf(null)
        internal set

    private val fields get() = listOf(policyUrl, choicesUrl, policyText)
    val hasChanges: Boolean get() = fields.any { it.isChanged }

    fun check(): Boolean = listOf(policyUrl.checkUrl(), choicesUrl.checkUrl()).all { it }

    companion object {
        /** For when Android ends the app while the user types. */
        internal val texts = FormTexts<PrivacyForm>(
            id = { it.localization.id },
            read = { form -> form.fields.map { it.text }.takeIf { form.hasChanges } },
            write = { form, texts -> form.fields.zip(texts).forEach { (field, text) -> field.state.setTextAndPlaceCursorAtEnd(text) } },
        )
    }

    private fun DraftField.checkUrl(): Boolean {
        val address = text.trim().lowercase()
        val isRight = address.isEmpty() || address.startsWith("http://") || address.startsWith("https://")
        error = UiText.of(Res.string.android_url_invalid).takeIf { !isRight }
        return isRight
    }
}

class AppPrivacyViewModel(accountId: String, appId: String, dependencies: InformationDependencies, tracker: AnalyticsTracker) :
    InformationViewModel(accountId, appId, dependencies, tracker, AnalyticsScreen.APP_PRIVACY) {
    private val openForm = MutableStateFlow<PrivacyForm?>(null)

    val form: StateFlow<PrivacyForm?> = openForm.asStateFlow()

    fun edit(localization: AppInfoLocalizationModel) {
        tap(AnalyticsButton.LOCALIZATION)
        openForm.value = PrivacyForm(localization)
    }

    fun reopen(id: String) {
        openForm.value = state.value.localizations
            .find { it.id == id }
            ?.let(::PrivacyForm)
    }

    fun closeForm() {
        tap(AnalyticsButton.CANCEL, AnalyticsScreen.APP_PRIVACY_EDIT)
        openForm.value = null
    }

    fun save() {
        val form = openForm.value ?: return
        tap(AnalyticsButton.SAVE, AnalyticsScreen.APP_PRIVACY_EDIT)
        if (!form.check()) return
        if (!form.hasChanges) {
            openForm.value = null
            return
        }
        form.failure = null
        write(
            AnalyticsAction.UPDATE_APP_PRIVACY,
            onFailure = { form.failure = AppStoreErrors.text(it) },
            change = {
                dependencies.access.withAccount(accountId) {
                    dependencies.metadata.updatePrivacy(
                        it,
                        appId,
                        form.localization,
                        policyUrl = form.policyUrl.change?.trim(),
                        choicesUrl = form.choicesUrl.change?.trim(),
                        policyText = form.policyText.change,
                    )
                }
            },
        ) {
            openForm.value = null
            tell(Res.string.privacy_updated)
        }
    }
}

@Composable
internal fun AppPrivacy(accountId: String, appId: String, navigator: Navigator) {
    val viewModel = koinViewModel<AppPrivacyViewModel> { parametersOf(accountId, appId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val form by viewModel.form.collectAsStateWithLifecycle()
    KeepsForm(viewModel, form, PrivacyForm.texts, isReady = state.information != null, viewModel::reopen)
    val isWriting by viewModel.isWriting.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val browser = LocalUriHandler.current
    FeatureScreen(viewModel, snackbar) {
        AppPrivacyScreen(state, snackbar, navigator::back, viewModel::edit, viewModel::refresh) {
            viewModel.tap(AnalyticsButton.MANAGE_DATA_COLLECTION)
            browser.openUri(AppStoreLinks.privacy(appId))
        }
        form?.let {
            TrackedScreen(AnalyticsScreen.APP_PRIVACY_EDIT) { PrivacyDialog(it, isWriting, viewModel::save, viewModel::closeForm) }
        }
    }
}

@Composable
internal fun AppPrivacyScreen(
    state: InformationState,
    snackbar: StackSnackbarState,
    onBack: () -> Unit,
    onEdit: (AppInfoLocalizationModel) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    onManageDataCollection: () -> Unit,
) = StackScaffold(
    topBar = {
        StackTopAppBar(
            stringResource(Res.string.app_privacy),
            onBack = onBack,
            menu = listOf(listOf(StackAction(stringResource(Res.string.refresh), StackIcons.Refresh, onClick = onRefresh))),
            scrollBehavior = it,
        )
    },
    modifier = modifier,
    snackbar = snackbar,
    syncLabel = stringResource(Res.string.syncing).takeIf { state.isRefreshing && !state.isLoading },
) { padding ->
    StackPullToRefresh(state.isRefreshing, onRefresh) {
        when {
            state.isLoading -> StackSkeletonRows(Modifier.padding(padding))

            state.information == null -> StackErrorState(state.error?.asString().orEmpty(), Modifier.padding(padding), onRefresh)

            state.localizations.isEmpty() -> StackEmptyState(
                stringResource(Res.string.no_localizations),
                Modifier.padding(padding),
                stringResource(Res.string.no_localizations_found_for_this_app),
                StackIcons.PrivacyTipFilled,
            )

            else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = Spacing.xl)) {
                item(key = "title") { StackSectionHeader(stringResource(Res.string.privacy_by_locale)) }
                stackGroup(state.localizations, key = { it.id }) { text, position -> PrivacyRow(text, position, state.canEdit, onEdit) }
                item(key = "footer") { StackSectionFooter(stringResource(Res.string.tap_a_locale_to_edit_the_privacy_policy)) }
                item(key = "labels") {
                    StackMessageCard(
                        stringResource(Res.string.data_collection_declarations_privacy),
                        Modifier.padding(horizontal = screenMargin(), vertical = Spacing.l),
                    ) { StackExternalLink(stringResource(Res.string.manage_data_collection), onManageDataCollection) }
                }
            }
        }
    }
}

@Composable
private fun PrivacyRow(
    text: AppInfoLocalizationModel,
    position: RowPosition,
    canEdit: Boolean,
    onEdit: (AppInfoLocalizationModel) -> Unit,
) {
    val hasData = listOf(text.privacyPolicyUrl, text.privacyChoicesUrl, text.privacyPolicyText).any { !it.isNullOrBlank() }
    StackListRow(
        languageName(text.locale),
        subtitle = text.privacyPolicyUrl?.ifBlank { null } ?: stringResource(Res.string.no_privacy_policy_url),
        trailing = {
            StackIcon(
                if (hasData) StackIcons.CheckCircleFilled else StackIcons.WarningFilled,
                stringResource(if (hasData) Res.string.android_has_privacy_data else Res.string.android_no_privacy_data),
                tint = (if (hasData) StatusTone.SUCCESS else StatusTone.WARNING).colors.color,
            )
        },
        onClick = { onEdit(text) },
        enabled = canEdit,
        position = position,
    )
}

@Composable
internal fun PrivacyDialog(form: PrivacyForm, isSaving: Boolean, onSave: () -> Unit, onClose: () -> Unit) = StackFormDialog(
    languageName(form.localization.locale),
    onClose,
    stringResource(Res.string.save),
    onSave,
    form.hasChanges,
    isSaving = isSaving,
) { padding ->
    StackFormColumn(padding) {
        form.failure?.let { StackInlineError(it.asString()) }
        UrlField(form.policyUrl, Res.string.privacy_policy_url, Res.string.a_url_that_links_to_your_privacy_policy, isSaving)
        UrlField(form.choicesUrl, Res.string.privacy_choices_url, Res.string.a_url_where_users_can_modify_their, isSaving)
        StackTextField(
            form.policyText.state,
            stringResource(Res.string.privacy_policy_text),
            supportingText = stringResource(Res.string.optional_inline_privacy_policy_text),
            errorText = form.policyText.error?.asString(),
            enabled = !isSaving,
            minLines = 6,
            maxLines = Int.MAX_VALUE,
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences),
        )
    }
}

@Composable
private fun UrlField(field: DraftField, label: StringResource, help: StringResource, isSaving: Boolean) = StackTextField(
    field.state,
    stringResource(label),
    supportingText = stringResource(help),
    errorText = field.error?.asString(),
    enabled = !isSaving,
    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
)

@StackScreenPreview
@Composable
private fun AppPrivacyPreview() =
    PreviewTheme { AppPrivacyScreen(previewInformationState, rememberStackSnackbarState(), {}, {}, {}, onManageDataCollection = {}) }

@StackScreenPreview
@Composable
private fun PrivacyDialogPreview() = PreviewTheme {
    PrivacyDialog(remember { PrivacyForm(previewInformation.localizations.first()) }, isSaving = false, {}, {})
}
