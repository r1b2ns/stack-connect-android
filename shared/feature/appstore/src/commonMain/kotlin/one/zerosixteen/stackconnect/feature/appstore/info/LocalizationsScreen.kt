package one.zerosixteen.stackconnect.feature.appstore.info

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.ChoiceError
import one.zerosixteen.stackconnect.core.appstoreui.DraftField
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.MISSING
import one.zerosixteen.stackconnect.core.appstoreui.OptionRow
import one.zerosixteen.stackconnect.core.appstoreui.languageName
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackSearch
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFab
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackOverflowMenu
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSkeletonRows
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTag
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.draft.KeepsForm
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearch
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearchBar
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.model.AppInfoLocalizationModel
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.add
import one.zerosixteen.stackconnect.core.resources.add_localization
import one.zerosixteen.stackconnect.core.resources.android_add_language_first
import one.zerosixteen.stackconnect.core.resources.android_remove_language
import one.zerosixteen.stackconnect.core.resources.android_remove_language_text
import one.zerosixteen.stackconnect.core.resources.app_name
import one.zerosixteen.stackconnect.core.resources.app_name_is_required_subtitle_is
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.language
import one.zerosixteen.stackconnect.core.resources.language_code
import one.zerosixteen.stackconnect.core.resources.localizations
import one.zerosixteen.stackconnect.core.resources.no_localizations
import one.zerosixteen.stackconnect.core.resources.no_localizations_found_for_this_app
import one.zerosixteen.stackconnect.core.resources.primary
import one.zerosixteen.stackconnect.core.resources.refresh
import one.zerosixteen.stackconnect.core.resources.remove
import one.zerosixteen.stackconnect.core.resources.save
import one.zerosixteen.stackconnect.core.resources.search_languages
import one.zerosixteen.stackconnect.core.resources.select_1339
import one.zerosixteen.stackconnect.core.resources.subtitle_optional
import one.zerosixteen.stackconnect.core.resources.syncing
import one.zerosixteen.stackconnect.core.resources.the_app_name_and_subtitle_visible_on_the
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun Localizations(accountId: String, appId: String, navigator: Navigator) {
    val viewModel = koinViewModel<LocalizationsViewModel> { parametersOf(accountId, appId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val form by viewModel.form.collectAsStateWithLifecycle()
    KeepsForm(viewModel, form, LocalizationForm.texts, isReady = state.information != null, viewModel::reopen)
    val removing by viewModel.removing.collectAsStateWithLifecycle()
    val isWriting by viewModel.isWriting.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    FeatureScreen(viewModel, snackbar) {
        LocalizationsScreen(
            state,
            isWriting,
            snackbar,
            navigator::back,
            viewModel::edit,
            viewModel::add,
            viewModel::askToRemove,
            viewModel::refresh,
        )
        form?.let {
            TrackedScreen(if (it.isNew) AnalyticsScreen.ADD_LOCALIZATION else AnalyticsScreen.EDIT_LOCALIZATION) {
                LocalizationDialog(it, viewModel.missingLocales(), isWriting, viewModel::save, viewModel::closeForm)
            }
        }
        removing?.let {
            StackConfirmDialog(
                stringResource(Res.string.android_remove_language, languageName(it.locale)),
                stringResource(Res.string.android_remove_language_text),
                stringResource(Res.string.remove),
                viewModel::remove,
                viewModel::closeRemoval,
                isDestructive = true,
            )
        }
    }
}

@Composable
internal fun LocalizationsScreen(
    state: InformationState,
    isWriting: Boolean,
    snackbar: StackSnackbarState,
    onBack: () -> Unit,
    onEdit: (AppInfoLocalizationModel) -> Unit,
    onAdd: () -> Unit,
    onRemove: (AppInfoLocalizationModel) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) = StackScaffold(
    topBar = {
        StackTopAppBar(
            stringResource(Res.string.localizations),
            onBack = onBack,
            menu = listOf(listOf(StackAction(stringResource(Res.string.refresh), StackIcons.Refresh, onClick = onRefresh))),
            scrollBehavior = it,
        )
    },
    modifier = modifier,
    snackbar = snackbar,
    syncLabel = stringResource(Res.string.syncing).takeIf { isWriting || (state.isRefreshing && !state.isLoading) },
    floatingActionButton = {
        if (state.canEdit && state.information != null) StackFab(stringResource(Res.string.add_localization), StackIcons.Add, onAdd)
    },
) { padding ->
    val all = state.localizations
    StackPullToRefresh(state.isRefreshing, onRefresh) {
        when {
            state.isLoading -> StackSkeletonRows(Modifier.padding(padding))

            state.information == null -> StackErrorState(state.error?.asString().orEmpty(), Modifier.padding(padding), onRefresh)

            all.isEmpty() -> StackEmptyState(
                stringResource(Res.string.no_localizations),
                Modifier.padding(padding),
                stringResource(Res.string.no_localizations_found_for_this_app),
                StackIcons.Language,
            )

            else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = FAB_ROOM)) {
                item(key = "search") { LanguageSearch(all, onEdit) }
                stackGroup(all, key = { it.id }) { text, position ->
                    val isPrimary = text.locale == state.primaryLocale
                    LanguageRow(text, isPrimary, position, state.canDelete && !isPrimary && !isWriting, state.canEdit, onEdit, onRemove)
                }
            }
        }
    }
}

@Composable
private fun LanguageRow(
    text: AppInfoLocalizationModel,
    isPrimary: Boolean,
    position: RowPosition,
    canRemove: Boolean,
    canEdit: Boolean,
    onEdit: (AppInfoLocalizationModel) -> Unit,
    onRemove: (AppInfoLocalizationModel) -> Unit,
) = StackListRow(
    languageName(text.locale),
    subtitle = listOfNotNull(text.name, text.subtitle).filter { it.isNotEmpty() }.joinToString("\n").ifEmpty { MISSING },
    trailing = when {
        isPrimary -> ({ StackTag(stringResource(Res.string.primary)) })

        canRemove -> (
            {
                StackOverflowMenu(
                    listOf(
                        listOf(StackAction(stringResource(Res.string.remove), StackIcons.Delete, isDestructive = true) { onRemove(text) }),
                    ),
                )
            }
        )

        else -> null
    },
    onClick = { onEdit(text) },
    enabled = canEdit,
    position = position,
)

@Composable
private fun LanguageSearch(all: List<AppInfoLocalizationModel>, onOpen: (AppInfoLocalizationModel) -> Unit) {
    val query = rememberTextFieldState()
    StackSearchBar(query, stringResource(Res.string.search_languages), Modifier.padding(bottom = Spacing.s)) { close ->
        val text = query.text.trim().toString()
        val found = StackSearch.filter(all, text) { listOf(languageName(it.locale), it.locale, it.name, it.subtitle) }
        TrackSearch(text, found.size)
        if (found.isEmpty()) {
            StackNoResults(text)
        } else {
            LazyColumn {
                items(found, key = { it.id }) { localization ->
                    StackListRow(languageName(localization.locale), subtitle = localization.name, onClick = {
                        close()
                        onOpen(localization)
                    })
                }
            }
        }
    }
}

@Composable
internal fun LocalizationDialog(form: LocalizationForm, locales: List<String>, isSaving: Boolean, onSave: () -> Unit, onClose: () -> Unit) =
    StackFormDialog(
        if (form.isNew) stringResource(Res.string.add_localization) else languageName(form.locale),
        onClose,
        stringResource(if (form.isNew) Res.string.add else Res.string.save),
        onSave,
        form.hasChanges,
        isSaving = isSaving,
    ) { padding ->
        StackFormColumn(padding) {
            form.failure?.let { StackInlineError(it.asString()) }
            Column {
                if (form.isNew) {
                    OptionRow(
                        stringResource(Res.string.language),
                        locales,
                        form.locale,
                        { languageName(it) },
                        { form.locale = it },
                        !isSaving,
                        RowPosition(0, 1),
                        placeholder = stringResource(Res.string.select_1339),
                    )
                    if (form.isLocaleMissing && form.locale == null) ChoiceError(UiText.of(Res.string.android_add_language_first))
                } else {
                    StackListRow(stringResource(Res.string.language_code), value = form.locale, position = RowPosition(0, 1))
                }
            }
            NameField(form.name, stringResource(Res.string.app_name), isSaving, ImeAction.Next)
            NameField(form.subtitle, stringResource(Res.string.subtitle_optional), isSaving, ImeAction.Done)
            Text(
                stringResource(
                    if (form.isNew) Res.string.app_name_is_required_subtitle_is else Res.string.the_app_name_and_subtitle_visible_on_the,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

@Composable
private fun NameField(field: DraftField, label: String, isSaving: Boolean, imeAction: ImeAction) = StackTextField(
    field.state,
    label,
    errorText = field.error?.asString(),
    limit = LocalizationForm.LIMIT,
    enabled = !isSaving,
    keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = imeAction),
)

/** The last row can be scrolled above the button. */
private val FAB_ROOM = 88.dp

@StackScreenPreview
@Composable
private fun LocalizationsPreview() = PreviewTheme {
    LocalizationsScreen(previewInformationState, false, rememberStackSnackbarState(), {}, {}, {}, {}, {})
}

@StackScreenPreview
@Composable
private fun AddLocalizationPreview() = PreviewTheme {
    val form = remember { LocalizationForm(null).apply { val _ = check() } }
    LocalizationDialog(form, listOf("fr-FR"), isSaving = false, {}, {})
}

@StackScreenPreview
@Composable
private fun EditLocalizationPreview() = PreviewTheme {
    LocalizationDialog(remember { LocalizationForm(previewInformation.localizations.first()) }, emptyList(), isSaving = false, {}, {})
}
