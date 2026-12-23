package one.zerosixteen.stackconnect.feature.googleplay.sections

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.ktor.client.request.header
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.rememberCopy
import one.zerosixteen.stackconnect.core.designsystem.adaptive.StackListDetail
import one.zerosixteen.stackconnect.core.designsystem.adaptive.WidthClass
import one.zerosixteen.stackconnect.core.designsystem.adaptive.currentWidthClass
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackSearch
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackCopyButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorState
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTag
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearch
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearchBar
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.model.GooglePlayStoreListingModel
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_play_no_app_opens_it
import one.zerosixteen.stackconnect.core.resources.default_text
import one.zerosixteen.stackconnect.core.resources.full_description
import one.zerosixteen.stackconnect.core.resources.language
import one.zerosixteen.stackconnect.core.resources.languages_ecab
import one.zerosixteen.stackconnect.core.resources.no_store_listings
import one.zerosixteen.stackconnect.core.resources.not_set
import one.zerosixteen.stackconnect.core.resources.promo_video
import one.zerosixteen.stackconnect.core.resources.refresh
import one.zerosixteen.stackconnect.core.resources.search_languages
import one.zerosixteen.stackconnect.core.resources.short_description
import one.zerosixteen.stackconnect.core.resources.store_listings
import one.zerosixteen.stackconnect.core.resources.syncing_store_listings
import one.zerosixteen.stackconnect.core.resources.the_item_wasnt_found_it_may_have_been
import one.zerosixteen.stackconnect.core.resources.this_app_has_no_store_listing_yet
import one.zerosixteen.stackconnect.core.resources.title
import one.zerosixteen.stackconnect.core.sync.data.PlayAppRepository
import one.zerosixteen.stackconnect.feature.googleplay.StoreListingRoute
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** The languages, beside the texts of one when the window is wide. */
@Composable
internal fun StoreListingsPanes(accountId: String, packageName: String, navigator: Navigator) {
    val viewModel = koinViewModel<StoreListingsViewModel> { parametersOf(accountId, packageName) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()

    @Composable
    fun Languages(selected: String?, onOpen: (String) -> Unit) = StoreListingsScreen(
        state,
        snackbar,
        StoreListingsActions(
            navigator::back,
            viewModel::refresh,
            {
                viewModel.tap(AnalyticsButton.STORE_LISTING)
                onOpen(it)
            },
            viewModel::tap,
        ),
        selected,
    )
    FeatureScreen(viewModel, snackbar) {
        if (currentWidthClass() >= WidthClass.EXPANDED) {
            StackListDetail(
                list = { selected, onOpen -> Languages(selected, onOpen) },
                detail = {
                    language,
                    onBack,
                    ->
                    ListingDetail(state.content?.firstOrNull { it.language == language }, viewModel::tap, onBack)
                },
            )
        } else {
            Languages(null) { navigator.open(StoreListingRoute(accountId, packageName, it)) }
        }
    }
}

@Composable
internal fun StoreListing(route: StoreListingRoute, navigator: Navigator) {
    val apps = koinInject<PlayAppRepository>()
    val tracker = koinInject<AnalyticsTracker>()
    val rows by produceState<List<ListingRow>?>(null, route) {
        combine(
            apps.observeListings(route.accountId, route.packageName),
            apps.observeDetails(route.accountId, route.packageName),
        ) { listings, details -> listingRows(listings.orEmpty(), details?.defaultLanguage) }.collect { value = it }
    }
    rows?.let { found ->
        ListingDetail(
            found.firstOrNull { it.language == route.language },
            { tracker.track(AnalyticsEvent.buttonTap(it, AnalyticsScreen.GOOGLE_PLAY_STORE_LISTING_DETAIL)) },
            navigator::back,
        )
    }
}

internal class StoreListingsActions(
    val onBack: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onOpen: (String) -> Unit = {},
    val onTap: (AnalyticsButton) -> Unit = {},
)

@Composable
internal fun StoreListingsScreen(
    state: SectionState<List<ListingRow>>,
    snackbar: StackSnackbarState,
    actions: StoreListingsActions,
    selected: String? = null,
) = StackScaffold(
    topBar = { behavior ->
        StackTopAppBar(
            stringResource(Res.string.store_listings),
            onBack = actions.onBack,
            menu = listOf(listOf(StackAction(stringResource(Res.string.refresh), StackIcons.Refresh, onClick = actions.onRefresh))),
            scrollBehavior = behavior,
        )
    },
    snackbar = snackbar,
    syncLabel = stringResource(Res.string.syncing_store_listings).takeIf { state.isSyncing && state.content != null },
) { padding ->
    SectionContent(state, padding, actions.onRefresh, actions.onTap) { rows, header ->
        if (rows.isEmpty()) {
            StackEmptyState(
                stringResource(Res.string.no_store_listings),
                Modifier.padding(padding),
                stringResource(Res.string.this_app_has_no_store_listing_yet),
                StackIcons.Language,
            )
        } else {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = Spacing.xl)) {
                item(key = "search") { ListingSearch(rows, actions.onOpen) }
                header()
                item(key = "title") { StackSectionHeader(stringResource(Res.string.languages_ecab, rows.size)) }
                stackGroup(rows, key = ListingRow::language) { row, position ->
                    ListingItem(row, { actions.onOpen(row.language) }, position, selected?.let { it == row.language })
                }
            }
        }
    }
}

@Composable
private fun ListingSearch(rows: List<ListingRow>, onOpen: (String) -> Unit) {
    val query = rememberTextFieldState()
    StackSearchBar(query, stringResource(Res.string.search_languages), Modifier.padding(bottom = Spacing.s)) { close ->
        val text = query.text.trim().toString()
        val found = StackSearch.filter(rows, text) { listOf(it.name, it.language, it.listing.title.orEmpty()) }
        TrackSearch(text, found.size)
        if (found.isEmpty()) {
            StackNoResults(text)
        } else {
            LazyColumn {
                items(found, key = ListingRow::language) { row ->
                    ListingItem(row, {
                        close()
                        onOpen(row.language)
                    })
                }
            }
        }
    }
}

@Composable
private fun ListingItem(row: ListingRow, onOpen: () -> Unit, position: RowPosition? = null, isSelected: Boolean? = null) = StackRow(
    action = RowAction.Click(isSelected, onOpen),
    position = position,
    trailing = if (row.isDefault) ({ StackTag(stringResource(Res.string.default_text)) }) else null,
    supporting = { Text(listOfNotNull(row.listing.title?.ifBlank { null }, row.language).joinToString("\n")) },
) { Text(row.name) }

/** The texts of one language. @param row `null` when the app has no listing in it anymore. */
@Composable
internal fun ListingDetail(row: ListingRow?, onTap: (AnalyticsButton) -> Unit, onBack: (() -> Unit)?) =
    TrackedScreen(AnalyticsScreen.GOOGLE_PLAY_STORE_LISTING_DETAIL) {
        val copy = rememberCopy()
        val browser = LocalUriHandler.current
        val snackbar = rememberStackSnackbarState()
        val scope = rememberCoroutineScope()
        val noApp = stringResource(Res.string.android_play_no_app_opens_it)
        StackScaffold(
            topBar = { StackTopAppBar(row?.name.orEmpty(), onBack = onBack, scrollBehavior = it) },
            snackbar = snackbar,
        ) { padding ->
            if (row == null) {
                StackErrorState(stringResource(Res.string.the_item_wasnt_found_it_may_have_been), Modifier.padding(padding))
            } else {
                ListingTexts(
                    row,
                    padding,
                    onOpen = { address ->
                        if (runCatching { browser.openUri(address) }.isFailure) scope.launch { snackbar.show(noApp) }
                    },
                    onCopy = {
                        onTap(AnalyticsButton.COPY)
                        copy(it)
                    },
                )
            }
        }
    }

@Composable
private fun ListingTexts(row: ListingRow, padding: PaddingValues, onOpen: (String) -> Unit, onCopy: (String) -> Unit) {
    val listing = row.listing
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(padding)
            .padding(top = Spacing.l, bottom = Spacing.xl),
    ) {
        StackRow(
            position = RowPosition(0, 1),
            trailing = if (row.isDefault) ({ StackTag(stringResource(Res.string.default_text)) }) else null,
            supporting = { Text(row.language) },
        ) { Text(stringResource(Res.string.language)) }
        TextSection(Res.string.title, listing.title, onCopy)
        TextSection(Res.string.short_description, listing.shortDescription, onCopy)
        TextSection(Res.string.full_description, listing.fullDescription, onCopy)
        val video = listing.video?.trim()?.ifEmpty { null }
        StackSectionHeader(stringResource(Res.string.promo_video))
        if (video != null && isWebAddress(video)) {
            StackListRow(
                video,
                leading = { StackIcon(StackIcons.PlayCircle, contentDescription = null) },
                trailing = { StackIcon(StackIcons.OpenInNew, contentDescription = null) },
                onClick = { onOpen(video) },
                position = RowPosition(0, 1),
            )
        } else {
            SelectionContainer { StackListRow(video ?: stringResource(Res.string.not_set), position = RowPosition(0, 1)) }
        }
    }
}

@Composable
private fun TextSection(title: StringResource, text: String?, onCopy: (String) -> Unit) {
    StackSectionHeader(stringResource(title))
    StackRow(
        position = RowPosition(0, 1),
        trailing = text?.ifBlank { null }?.let { { StackCopyButton({ onCopy(it) }) } },
    ) {
        if (text.isNullOrBlank()) Text(stringResource(Res.string.not_set)) else SelectionContainer { Text(text) }
    }
}

// Previews

private val previewRows = listingRows(
    listOf(
        GooglePlayStoreListingModel("pt-BR", "Trailhead: Mapas de Trilha", "Mapas topográficos offline, rotas e GPS."),
        GooglePlayStoreListingModel(
            "en-US",
            "Trailhead: Offline Hiking Maps",
            "Offline topo maps, route planning and GPS tracking for every trail.",
            "Trailhead keeps working when the signal doesn't.\n\n• Download topographic maps\n• Plan routes",
            "https://video.northwind.example/trailhead",
        ),
        GooglePlayStoreListingModel("de-DE"),
    ),
    "en-US",
)

@StackScreenPreview
@Composable
private fun ListingsPreview() = PreviewTheme {
    StoreListingsScreen(SectionState(previewRows, isLoading = false), rememberStackSnackbarState(), StoreListingsActions())
}

@StackScreenPreview
@Composable
private fun NoListingsPreview() = PreviewTheme {
    StoreListingsScreen(SectionState(emptyList(), isLoading = false), rememberStackSnackbarState(), StoreListingsActions())
}

@StackScreenPreview
@Composable
private fun ListingPreview() = PreviewTheme { ListingDetail(previewRows.first(), {}, {}) }
