package one.zerosixteen.stackconnect.feature.appstore.info

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.error
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.catalog.AppStoreCategories
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.onFailure
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.model.AppCategoryModel
import one.zerosixteen.stackconnect.core.model.AppInformationModel
import one.zerosixteen.stackconnect.core.providers.appstore.AppCategorySelection
import one.zerosixteen.stackconnect.core.providers.errors.AppStoreErrors
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_same_category
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.category
import one.zerosixteen.stackconnect.core.resources.choose_the_primary_category_that_best
import one.zerosixteen.stackconnect.core.resources.none
import one.zerosixteen.stackconnect.core.resources.optionally_choose_a_second_category_to
import one.zerosixteen.stackconnect.core.resources.primary_category
import one.zerosixteen.stackconnect.core.resources.save
import one.zerosixteen.stackconnect.core.resources.secondary_category
import one.zerosixteen.stackconnect.core.resources.subcategory
import one.zerosixteen.stackconnect.feature.appstore.common.ChoiceError
import one.zerosixteen.stackconnect.feature.appstore.common.FeatureViewModel
import one.zerosixteen.stackconnect.feature.appstore.common.OptionRow
import one.zerosixteen.stackconnect.feature.appstore.common.ScreenScope
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Immutable
data class CategoryState(
    val isLoading: Boolean = true,
    val error: UiText? = null,
    val categories: List<AppCategoryModel> = emptyList(),
    val saved: AppCategorySelection = AppCategorySelection(null),
    val selection: AppCategorySelection = AppCategorySelection(null),
    val failure: UiText? = null,
    val isSaved: Boolean = false,
) {
    val hasChanges: Boolean get() = selection != saved

    /** Apple refuses the same category twice. */
    val isRepeated: Boolean get() = selection.primaryId != null && selection.primaryId == selection.secondaryId

    fun subcategories(id: String?): List<String> = categories.firstOrNull { it.id == id }?.subcategoryIds.orEmpty()
}

class CategoryViewModel(
    private val accountId: String,
    private val appId: String,
    private val dependencies: InformationDependencies,
    tracker: AnalyticsTracker,
) : FeatureViewModel(tracker, AnalyticsScreen.APP_CATEGORY_PICKER) {
    private val current = MutableStateFlow(CategoryState())
    private var information: AppInformationModel? = null

    val state: StateFlow<CategoryState> = current.asStateFlow()

    init {
        load()
    }

    fun load() {
        current.value = CategoryState()
        viewModelScope.launch {
            val metadata = dependencies.metadata
            val stored = metadata.observeInformation(accountId, appId).first()
            val answer = if (stored == null) metadata.refreshInformation(accountId, appId) else Outcome.Success(stored)
            val info = answer.getOrNull()
            information = info
            if (info == null) {
                current.value = CategoryState(isLoading = false, error = answer.errorOrNull()?.let(AppStoreErrors::text))
                return@launch
            }
            val used = listOf(
                info.primaryCategoryId,
                info.primarySubcategoryId,
                info.secondaryCategoryId,
                info.secondarySubcategoryId,
            )
            val selection =
                AppCategorySelection(
                    info.primaryCategoryId,
                    info.primarySubcategoryId,
                    info.secondaryCategoryId,
                    info.secondarySubcategoryId,
                )
            // The categories hardly ever change: without an answer the built-in ones are right.
            val all = metadata.categories(accountId).getOrNull()?.ifEmpty { null } ?: AppStoreCategories.all
            current.value = CategoryState(
                isLoading = false,
                categories = AppStoreCategories.ensuring(used, all),
                saved = selection,
                selection = selection,
            )
        }
    }

    /** Another category has other subcategories. */
    fun choosePrimary(id: String) = choose { if (it.primaryId == id) it else it.copy(primaryId = id, primarySubcategoryId = null) }

    fun chooseSecondary(id: String?) =
        choose { if (it.secondaryId == id) it else it.copy(secondaryId = id, secondarySubcategoryId = null) }

    fun choosePrimarySubcategory(id: String?) = choose { it.copy(primarySubcategoryId = id) }

    fun chooseSecondarySubcategory(id: String?) = choose { it.copy(secondarySubcategoryId = id) }

    private fun choose(change: (AppCategorySelection) -> AppCategorySelection) =
        current.update { it.copy(selection = change(it.selection), failure = null) }

    fun save() {
        tap(AnalyticsButton.SAVE)
        val information = information ?: return
        val state = current.value
        if (state.isRepeated || state.selection.primaryId == null) return
        if (!state.hasChanges) {
            current.update { it.copy(isSaved = true) }
            return
        }
        write(
            AnalyticsAction.UPDATE_CATEGORY,
            onFailure = { error -> current.update { it.copy(failure = AppStoreErrors.text(error)) } },
            change = {
                dependencies.access.withAccount(accountId) {
                    dependencies.metadata.updateCategories(it, information, state.selection)
                }
            },
        ) { current.update { it.copy(isSaved = true) } }
    }
}

@Composable
internal fun CategoryForm(accountId: String, appId: String, onSaved: () -> Unit, onClose: () -> Unit) = ScreenScope {
    val viewModel = koinViewModel<CategoryViewModel> { parametersOf(accountId, appId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isWriting by viewModel.isWriting.collectAsStateWithLifecycle()
    LaunchedEffect(state.isSaved) { if (state.isSaved) onSaved() }
    TrackedScreen(viewModel.screen) {
        CategoryDialog(
            state,
            isWriting,
            CategoryActions(
                viewModel::choosePrimary,
                viewModel::choosePrimarySubcategory,
                viewModel::chooseSecondary,
                viewModel::chooseSecondarySubcategory,
                viewModel::save,
                viewModel::load,
                onClose,
            ),
        )
    }
}

internal class CategoryActions(
    val onPrimary: (String) -> Unit = {},
    val onPrimarySubcategory: (String?) -> Unit = {},
    val onSecondary: (String?) -> Unit = {},
    val onSecondarySubcategory: (String?) -> Unit = {},
    val onSave: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onClose: () -> Unit = {},
)

@Composable
internal fun CategoryDialog(state: CategoryState, isSaving: Boolean, actions: CategoryActions) = StackFormDialog(
    stringResource(Res.string.category),
    actions.onClose,
    stringResource(Res.string.save).takeIf { !state.isLoading && state.error == null },
    actions.onSave,
    state.hasChanges && !state.isSaved,
    isSaving = isSaving,
) { padding ->
    when {
        state.isLoading -> StackLoading(Modifier.padding(padding))
        state.error != null -> StackErrorState(state.error.asString(), Modifier.padding(padding), actions.onRetry)
        else -> CategoryFields(state, isSaving, actions, padding)
    }
}

@Composable
private fun CategoryFields(state: CategoryState, isSaving: Boolean, actions: CategoryActions, padding: PaddingValues) =
    StackFormColumn(padding) {
        val selection = state.selection
        val ids = state.categories.map { it.id }
        state.failure?.let { StackInlineError(it.asString()) }
        Choice(
            stringResource(Res.string.primary_category),
            stringResource(Res.string.choose_the_primary_category_that_best),
            ids,
            selection.primaryId,
            { it?.let(actions.onPrimary) },
            state.subcategories(selection.primaryId),
            selection.primarySubcategoryId,
            actions.onPrimarySubcategory,
            !isSaving,
        )
        Column {
            Choice(
                stringResource(Res.string.secondary_category),
                stringResource(Res.string.optionally_choose_a_second_category_to),
                // What Apple has cannot be taken back through its API.
                (if (state.saved.secondaryId == null) listOf(null) else emptyList()) + ids,
                selection.secondaryId,
                actions.onSecondary,
                state.subcategories(selection.secondaryId),
                selection.secondarySubcategoryId,
                actions.onSecondarySubcategory,
                !isSaving,
            )
            if (state.isRepeated) ChoiceError(UiText.of(Res.string.android_same_category))
        }
    }

@Composable
private fun Choice(
    title: String,
    footer: String,
    options: List<String?>,
    selected: String?,
    onPick: (String?) -> Unit,
    subcategories: List<String>,
    subcategory: String?,
    onPickSubcategory: (String?) -> Unit,
    enabled: Boolean,
) = Column {
    val none = stringResource(Res.string.none)
    val name: @Composable (String?) -> String = { id -> id?.let { AppStoreCategories.name(it).asString() } ?: none }
    val count = if (subcategories.isEmpty()) 1 else 2
    OptionRow(title, options, selected, name, onPick, enabled, RowPosition(0, count), placeholder = none)
    if (subcategories.isNotEmpty()) {
        OptionRow(
            stringResource(Res.string.subcategory),
            listOf<String?>(null) + subcategories,
            subcategory,
            name,
            onPickSubcategory,
            enabled,
            RowPosition(1, count),
            placeholder = none,
        )
    }
    StackSectionFooter(footer)
}

@StackScreenPreview
@Composable
private fun CategoryPreview() = PreviewTheme {
    val saved = AppCategorySelection("GAMES", "GAMES_PUZZLE")
    CategoryDialog(
        CategoryState(isLoading = false, categories = AppStoreCategories.all, saved = saved, selection = saved.copy(secondaryId = "GAMES")),
        isSaving = false,
        CategoryActions(),
    )
}
