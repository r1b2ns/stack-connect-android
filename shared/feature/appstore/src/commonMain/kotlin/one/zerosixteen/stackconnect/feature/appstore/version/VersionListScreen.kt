package one.zerosixteen.stackconnect.feature.appstore.version

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.onClick
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.catalog.Platforms
import one.zerosixteen.stackconnect.core.catalog.tone
import one.zerosixteen.stackconnect.core.designsystem.adaptive.StackListDetail
import one.zerosixteen.stackconnect.core.designsystem.adaptive.WidthClass
import one.zerosixteen.stackconnect.core.designsystem.adaptive.currentWidthClass
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackSearch
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSkeletonRows
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLine
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearch
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearchBar
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.navigation.AppStoreVersionRoute
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.no_versions
import one.zerosixteen.stackconnect.core.resources.no_versions_found_for_this_platform
import one.zerosixteen.stackconnect.core.resources.prepare_for_submission
import one.zerosixteen.stackconnect.core.resources.ready_for_sale
import one.zerosixteen.stackconnect.core.resources.refresh
import one.zerosixteen.stackconnect.core.resources.replaced_with_new_version
import one.zerosixteen.stackconnect.core.resources.search_versions
import one.zerosixteen.stackconnect.core.resources.syncing_versions
import one.zerosixteen.stackconnect.feature.appstore.common.FeatureScreen
import one.zerosixteen.stackconnect.feature.appstore.common.ScreenScope
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** The versions of a platform, beside the one that is open when the window is wide. */
@Composable
internal fun VersionListPanes(accountId: String, appId: String, platform: AppPlatform, navigator: Navigator) {
    if (currentWidthClass() >= WidthClass.EXPANDED) {
        StackListDetail(
            list = { selectedId, onOpen -> VersionList(accountId, appId, platform, navigator, onOpen, selectedId) },
            detail = { id, onBack -> key(id) { ScreenScope { VersionDetail(accountId, appId, id, navigator, onBack) } } },
        )
    } else {
        VersionList(accountId, appId, platform, navigator, onOpen = { navigator.open(AppStoreVersionRoute(accountId, appId, it)) })
    }
}

@Composable
private fun VersionList(
    accountId: String,
    appId: String,
    platform: AppPlatform,
    navigator: Navigator,
    onOpen: (String) -> Unit,
    selectedId: String? = null,
) {
    val viewModel = koinViewModel<VersionListViewModel> { parametersOf(accountId, appId, platform) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    FeatureScreen(viewModel, snackbar) {
        VersionListScreen(
            state,
            Platforms.name(platform.raw).asString(),
            snackbar,
            onBack = navigator::back,
            onOpen = {
                viewModel.tap(AnalyticsButton.VERSION)
                onOpen(it)
            },
            onRefresh = viewModel::refresh,
            selectedId = selectedId,
        )
    }
}

@Composable
internal fun VersionListScreen(
    state: VersionListState,
    title: String,
    snackbar: StackSnackbarState,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    selectedId: String? = null,
) = StackScaffold(
    topBar = {
        StackTopAppBar(
            title,
            onBack = onBack,
            menu = listOf(listOf(StackAction(stringResource(Res.string.refresh), StackIcons.Refresh, onClick = onRefresh))),
            scrollBehavior = it,
        )
    },
    modifier = modifier,
    snackbar = snackbar,
    syncLabel = stringResource(Res.string.syncing_versions).takeIf { state.isSyncing && !state.isLoading },
) { padding ->
    StackPullToRefresh(state.isSyncing, onRefresh) {
        when {
            state.isLoading -> StackSkeletonRows(Modifier.padding(padding))

            state.rows.isEmpty() -> StackEmptyState(
                stringResource(Res.string.no_versions),
                Modifier.padding(padding),
                state.syncError?.asString() ?: stringResource(Res.string.no_versions_found_for_this_platform),
                StackIcons.Search,
            )

            else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = Spacing.xl)) {
                item(key = "search") { VersionSearch(state.rows, onOpen) }
                stackGroup(state.rows, key = VersionListRow::id) { row, position ->
                    VersionItem(row, Modifier, position, selectedId?.let { it == row.id }) { onOpen(row.id) }
                }
            }
        }
    }
}

@Composable
private fun VersionItem(
    row: VersionListRow,
    modifier: Modifier = Modifier,
    position: RowPosition? = null,
    isSelected: Boolean? = null,
    onOpen: () -> Unit,
) = StackRow(
    modifier,
    RowAction.Click(isSelected, onOpen),
    position,
    supporting = row.state?.let { { StackStatusLine(it.asString(), row.tone) } },
) { Text(row.name) }

/** Finds by number or by state, in the words of the screen. */
@Composable
private fun VersionSearch(rows: List<VersionListRow>, onOpen: (String) -> Unit) {
    val query = rememberTextFieldState()
    StackSearchBar(query, stringResource(Res.string.search_versions), Modifier.padding(bottom = Spacing.s)) { close ->
        val text = query.text.trim().toString()
        val words = rows.map { it to it.state?.asString() }
        val found = StackSearch.filter(words, text) { (row, state) -> listOf(row.name, state) }
        TrackSearch(text, found.size)
        if (found.isEmpty()) {
            StackNoResults(text)
        } else {
            LazyColumn {
                items(found, key = { (row, _) -> row.id }) { (row, _) ->
                    VersionItem(row) {
                        close()
                        onOpen(row.id)
                    }
                }
            }
        }
    }
}

private val previewVersions = listOf(
    VersionListRow("1", "4.10.0", UiText.of(Res.string.prepare_for_submission), StatusTone.INFO),
    VersionListRow("2", "4.9.0", UiText.of(Res.string.ready_for_sale), StatusTone.SUCCESS),
    VersionListRow("3", "4.8.0", UiText.of(Res.string.replaced_with_new_version), StatusTone.NEUTRAL),
)

@Composable
private fun PreviewVersions(state: VersionListState) =
    PreviewTheme { VersionListScreen(state, "iOS", rememberStackSnackbarState(), {}, {}, {}) }

@StackScreenPreview
@Composable
private fun VersionListPreview() = PreviewVersions(VersionListState(isLoading = false, rows = previewVersions, isSyncing = true))

@StackScreenPreview
@Composable
private fun NoVersionsPreview() = PreviewVersions(VersionListState(isLoading = false))
