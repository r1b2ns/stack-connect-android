package one.zerosixteen.stackconnect.feature.appstore.info

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.onClick
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.catalog.AgeRatings
import one.zerosixteen.stackconnect.core.catalog.AppStoreCategories
import one.zerosixteen.stackconnect.core.catalog.contentRightsLabel
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackBottomSheet
import one.zerosixteen.stackconnect.core.designsystem.component.StackCopyableRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorState
import one.zerosixteen.stackconnect.core.designsystem.component.StackExternalLink
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackRadioRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSkeletonRows
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTag
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.AgeRatingDeclarationModel
import one.zerosixteen.stackconnect.core.model.AppInfoLocalizationModel
import one.zerosixteen.stackconnect.core.model.AppInformationModel
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.age_rating
import one.zerosixteen.stackconnect.core.resources.app_information
import one.zerosixteen.stackconnect.core.resources.app_name_localizations
import one.zerosixteen.stackconnect.core.resources.apple_id
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.bundle_id
import one.zerosixteen.stackconnect.core.resources.category
import one.zerosixteen.stackconnect.core.resources.content_rights
import one.zerosixteen.stackconnect.core.resources.general_information
import one.zerosixteen.stackconnect.core.resources.indicate_whether_your_app_contains_shows
import one.zerosixteen.stackconnect.core.resources.manage_localizations
import one.zerosixteen.stackconnect.core.resources.no_localizations
import one.zerosixteen.stackconnect.core.resources.primary
import one.zerosixteen.stackconnect.core.resources.refresh
import one.zerosixteen.stackconnect.core.resources.sku
import one.zerosixteen.stackconnect.core.resources.syncing
import one.zerosixteen.stackconnect.core.resources.this_app_does_not_use_third_party
import one.zerosixteen.stackconnect.core.resources.this_app_uses_third_party_content
import one.zerosixteen.stackconnect.core.resources.view_on_app_store
import one.zerosixteen.stackconnect.feature.appstore.LocalizationsRoute
import one.zerosixteen.stackconnect.feature.appstore.common.AppStoreLinks
import one.zerosixteen.stackconnect.feature.appstore.common.FeatureScreen
import one.zerosixteen.stackconnect.feature.appstore.common.MISSING
import one.zerosixteen.stackconnect.feature.appstore.common.languageName
import one.zerosixteen.stackconnect.feature.appstore.common.rememberCopy
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

private enum class InfoForm { CONTENT_RIGHTS, CATEGORY, AGE_RATING }

@Composable
internal fun AppInformation(accountId: String, appId: String, navigator: Navigator) {
    val viewModel = koinViewModel<AppInformationViewModel> { parametersOf(accountId, appId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isWriting by viewModel.isWriting.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val browser = LocalUriHandler.current
    val copy = rememberCopy()
    var form by rememberSaveable { mutableStateOf<InfoForm?>(null) }

    fun open(button: AnalyticsButton, new: InfoForm) {
        viewModel.tap(button)
        form = new
    }
    FeatureScreen(viewModel, snackbar) {
        AppInformationScreen(
            state,
            snackbar,
            AppInformationActions(
                onBack = navigator::back,
                onRefresh = viewModel::refresh,
                onCopy = {
                    viewModel.tap(AnalyticsButton.COPY)
                    copy(it)
                },
                onOpenLocalizations = {
                    viewModel.tap(AnalyticsButton.LOCALIZATIONS)
                    navigator.open(LocalizationsRoute(accountId, appId))
                },
                onOpenCategory = { open(AnalyticsButton.CATEGORY, InfoForm.CATEGORY) },
                onOpenContentRights = { open(AnalyticsButton.CONTENT_RIGHTS, InfoForm.CONTENT_RIGHTS) },
                onOpenAgeRating = { open(AnalyticsButton.AGE_RATING, InfoForm.AGE_RATING) },
                onOpenStore = {
                    viewModel.tap(AnalyticsButton.VIEW_ON_APP_STORE)
                    browser.openUri(AppStoreLinks.storePage(appId))
                },
            ),
        )
        when (form) {
            null -> Unit

            InfoForm.CONTENT_RIGHTS -> TrackedScreen(AnalyticsScreen.CONTENT_RIGHTS) {
                ContentRightsSheet(
                    state.information?.contentRightsDeclaration,
                    isWriting,
                    onPick = { viewModel.setContentRights(it) { form = null } },
                    onClose = {
                        viewModel.tap(AnalyticsButton.CANCEL, AnalyticsScreen.CONTENT_RIGHTS)
                        form = null
                    },
                )
            }

            InfoForm.CATEGORY -> CategoryForm(accountId, appId, onSaved = {
                form = null
                viewModel.onCategorySaved()
            }) { form = null }

            InfoForm.AGE_RATING -> AgeRatingForm(accountId, appId, onSaved = {
                form = null
                viewModel.onAgeRatingSaved()
            }) { form = null }
        }
    }
}

internal class AppInformationActions(
    val onBack: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onCopy: (String) -> Unit = {},
    val onOpenLocalizations: () -> Unit = {},
    val onOpenCategory: () -> Unit = {},
    val onOpenContentRights: () -> Unit = {},
    val onOpenAgeRating: () -> Unit = {},
    val onOpenStore: () -> Unit = {},
)

@Composable
internal fun AppInformationScreen(
    state: InformationState,
    snackbar: StackSnackbarState,
    actions: AppInformationActions,
    modifier: Modifier = Modifier,
) = StackScaffold(
    topBar = {
        StackTopAppBar(
            stringResource(Res.string.app_information),
            onBack = actions.onBack,
            menu = listOf(listOf(StackAction(stringResource(Res.string.refresh), StackIcons.Refresh, onClick = actions.onRefresh))),
            scrollBehavior = it,
        )
    },
    modifier = modifier,
    snackbar = snackbar,
    syncLabel = stringResource(Res.string.syncing).takeIf { state.isRefreshing && !state.isLoading },
) { padding ->
    val information = state.information
    when {
        state.isLoading -> {
            StackSkeletonRows(Modifier.padding(padding))
        }

        information == null -> {
            StackErrorState(state.error?.asString().orEmpty(), Modifier.padding(padding), onRetry = actions.onRefresh)
        }

        else -> {
            StackPullToRefresh(state.isRefreshing, actions.onRefresh) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(padding)
                        .padding(bottom = Spacing.xl),
                ) {
                    Names(state, actions)
                    General(state, information, actions)
                    StackSectionHeader(stringResource(Res.string.age_rating))
                    StackListRow(
                        stringResource(Res.string.age_rating),
                        value = AgeRatings.rating(information.appStoreAgeRating).asString(),
                        leading = { StackIcon(StackIcons.ShieldFilled, contentDescription = null) },
                        onClick = actions.onOpenAgeRating,
                        enabled = state.canEdit && information.ageRating != null,
                        position = RowPosition(0, 1),
                    )
                    StackExternalLink(
                        stringResource(Res.string.view_on_app_store),
                        actions.onOpenStore,
                        Modifier.padding(horizontal = screenMargin(), vertical = Spacing.l),
                    )
                }
            }
        }
    }
}

@Composable
private fun Names(state: InformationState, actions: AppInformationActions) {
    StackSectionHeader(stringResource(Res.string.app_name_localizations))
    val names = state.localizations
    val count = names.size.coerceAtLeast(1) + 1
    if (names.isEmpty()) StackListRow(stringResource(Res.string.no_localizations), position = RowPosition(0, count))
    names.forEachIndexed { index, text ->
        StackListRow(
            text.name ?: MISSING,
            subtitle = text.subtitle?.ifEmpty { null },
            overline = languageName(text.locale),
            trailing = if (text.locale == state.primaryLocale) ({ StackTag(stringResource(Res.string.primary)) }) else null,
            position = RowPosition(index, count),
        )
    }
    StackListRow(
        stringResource(Res.string.manage_localizations),
        leading = { StackIcon(StackIcons.Language, contentDescription = null) },
        onClick = actions.onOpenLocalizations,
        enabled = state.canEdit,
        position = RowPosition(count - 1, count),
    )
}

@Composable
private fun General(state: InformationState, information: AppInformationModel, actions: AppInformationActions) {
    StackSectionHeader(stringResource(Res.string.general_information))
    val facts = listOfNotNull(
        state.app?.bundleId?.let { Res.string.bundle_id to it },
        information.sku?.let { Res.string.sku to it },
        Res.string.apple_id to information.appId,
    )
    val count = facts.size + 2
    facts.forEachIndexed { index, (title, value) ->
        StackCopyableRow(stringResource(title), value, { actions.onCopy(value) }, position = RowPosition(index, count))
    }
    StackListRow(
        stringResource(Res.string.category),
        subtitle = information.primaryCategoryId?.let { AppStoreCategories.name(it).asString() } ?: MISSING,
        leading = { StackIcon(StackIcons.CategoryFilled, contentDescription = null) },
        onClick = actions.onOpenCategory,
        enabled = state.canEdit,
        position = RowPosition(count - 2, count),
    )
    StackListRow(
        stringResource(Res.string.content_rights),
        subtitle = contentRightsLabel(information.contentRightsDeclaration).asString(),
        leading = { StackIcon(StackIcons.DescriptionFilled, contentDescription = null) },
        onClick = actions.onOpenContentRights,
        enabled = state.canEdit,
        position = RowPosition(count - 1, count),
    )
}

/** A tap saves at once. */
@Composable
internal fun ContentRightsSheet(current: String?, isSaving: Boolean, onPick: (String) -> Unit, onClose: () -> Unit) =
    StackBottomSheet(onClose, title = stringResource(Res.string.content_rights)) {
        val options = listOf(
            "DOES_NOT_USE_THIRD_PARTY_CONTENT" to Res.string.this_app_does_not_use_third_party,
            "USES_THIRD_PARTY_CONTENT" to Res.string.this_app_uses_third_party_content,
        )
        Column(Modifier.selectableGroup()) {
            options.forEach { (raw, text) -> StackRadioRow(stringResource(text), raw == current, { onPick(raw) }, enabled = !isSaving) }
        }
        if (isSaving) LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = Spacing.l))
        StackSectionFooter(stringResource(Res.string.indicate_whether_your_app_contains_shows))
    }

internal val previewInformation = AppInformationModel(
    "i",
    "6479201101",
    sku = "TRAIL-1",
    primaryLocale = "en-US",
    contentRightsDeclaration = "DOES_NOT_USE_THIRD_PARTY_CONTENT",
    primaryCategoryId = "HEALTH_AND_FITNESS",
    appStoreAgeRating = "FOUR_PLUS",
    localizations = listOf(
        AppInfoLocalizationModel("1", "en-US", "Trailhead", "Hike with friends", "https://example.com/privacy"),
        AppInfoLocalizationModel("2", "pt-BR", "Trailhead", "Trilhas com amigos"),
    ),
    ageRating = AgeRatingDeclarationModel("a"),
)

internal val previewInformationState =
    InformationState(isLoading = false, information = previewInformation, canEdit = true, canDelete = true)

@StackScreenPreview
@Composable
private fun AppInformationPreview() =
    PreviewTheme { AppInformationScreen(previewInformationState, rememberStackSnackbarState(), AppInformationActions()) }

@StackScreenPreview
@Composable
private fun LockedInformationPreview() = PreviewTheme {
    AppInformationScreen(
        previewInformationState.copy(canEdit = false, isRefreshing = true),
        rememberStackSnackbarState(),
        AppInformationActions(),
    )
}

@StackScreenPreview
@Composable
private fun ContentRightsPreview() = PreviewTheme { ContentRightsSheet("USES_THIRD_PARTY_CONTENT", isSaving = false, {}, {}) }
