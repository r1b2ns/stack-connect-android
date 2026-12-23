package one.zerosixteen.stackconnect.feature.appstoreteam.testflight

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.ScreenScope
import one.zerosixteen.stackconnect.core.appstoreui.asDate
import one.zerosixteen.stackconnect.core.catalog.Platforms
import one.zerosixteen.stackconnect.core.catalog.label
import one.zerosixteen.stackconnect.core.designsystem.adaptive.StackListDetail
import one.zerosixteen.stackconnect.core.designsystem.adaptive.WidthClass
import one.zerosixteen.stackconnect.core.designsystem.adaptive.currentWidthClass
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackSearch
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFilterChips
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackProgress
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearch
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearchBar
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.model.BuildModel
import one.zerosixteen.stackconnect.core.model.displayVersion
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.all
import one.zerosixteen.stackconnect.core.resources.all_builds
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.build
import one.zerosixteen.stackconnect.core.resources.builds
import one.zerosixteen.stackconnect.core.resources.builds_you_upload_to_app_store_connect
import one.zerosixteen.stackconnect.core.resources.couldnt_load_more_builds
import one.zerosixteen.stackconnect.core.resources.loading
import one.zerosixteen.stackconnect.core.resources.no_builds
import one.zerosixteen.stackconnect.core.resources.other
import one.zerosixteen.stackconnect.core.resources.search_by_version_or_build
import one.zerosixteen.stackconnect.core.resources.syncing
import one.zerosixteen.stackconnect.core.resources.version_69ea
import one.zerosixteen.stackconnect.feature.appstoreteam.BuildRoute
import one.zerosixteen.stackconnect.feature.appstoreteam.common.LoadState
import one.zerosixteen.stackconnect.feature.appstoreteam.common.LoadedList
import one.zerosixteen.stackconnect.feature.appstoreteam.common.refreshMenu
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun BuildsPanes(accountId: String, appId: String, platform: AppPlatform?, navigator: Navigator) {
    if (currentWidthClass() >= WidthClass.EXPANDED) {
        StackListDetail(
            list = { selectedId, onOpen -> Builds(accountId, appId, platform, navigator, onOpen, selectedId) },
            detail = { id, onBack -> key(id) { ScreenScope { BuildDetail(accountId, appId, id, onBack) } } },
        )
    } else {
        Builds(accountId, appId, platform, navigator, onOpen = { navigator.open(BuildRoute(accountId, appId, it)) })
    }
}

@Composable
private fun Builds(
    accountId: String,
    appId: String,
    platform: AppPlatform?,
    navigator: Navigator,
    onOpen: (String) -> Unit,
    selectedId: String? = null,
) {
    val viewModel = koinViewModel<BuildsViewModel> { parametersOf(accountId, appId, platform) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val expiry by viewModel.expiry.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    FeatureScreen(viewModel, snackbar) {
        BuildsScreen(
            state,
            BuildsActions(
                onBack = navigator::back,
                onRefresh = viewModel::refresh,
                onFilter = viewModel::filter,
                onLoadMore = viewModel::loadMore,
                builds = BuildActions(
                    onOpen = {
                        viewModel.tap(AnalyticsButton.BUILD)
                        onOpen(it.id)
                    },
                    onExpire = viewModel::askToExpire,
                ),
            ),
            snackbar,
            busyId = expiry.busyId,
            selectedId = selectedId,
        )
        ExpiryDialog(viewModel)
    }
}

internal class BuildsActions(
    val onBack: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onFilter: (AppPlatform?) -> Unit = {},
    val onLoadMore: () -> Unit = {},
    val builds: BuildActions = BuildActions(),
)

@Composable
internal fun BuildsScreen(
    state: BuildsState,
    actions: BuildsActions,
    snackbar: StackSnackbarState,
    modifier: Modifier = Modifier,
    busyId: String? = null,
    selectedId: String? = null,
) = StackScaffold(
    topBar = {
        StackTopAppBar(
            stringResource(Res.string.all_builds),
            subtitle = state.appName,
            onBack = actions.onBack,
            menu = refreshMenu(actions.onRefresh),
            scrollBehavior = it,
        )
    },
    modifier = modifier,
    snackbar = snackbar,
    syncLabel = stringResource(Res.string.syncing).takeIf { busyId != null },
) { padding ->
    val isFiltered = state.platforms.size > 1 || state.platform != null
    Column(Modifier.padding(top = padding.calculateTopPadding())) {
        // Above the list: it stays while another platform loads.
        if (isFiltered) PlatformFilter(state, actions.onFilter)
        val rest = PaddingValues(bottom = padding.calculateBottomPadding())
        LoadedList(
            state.load,
            rest,
            actions.onRefresh,
            empty = if (state.builds.isEmpty()) ({ NoBuilds(it) }) else null,
        ) {
            item(key = "search") { BuildSearch(state.builds, actions.builds.onOpen) }
            state.versions.forEach { (version, builds) ->
                item(key = "version-$version") {
                    val name = version?.let { stringResource(Res.string.version_69ea, it) } ?: stringResource(Res.string.other)
                    StackSectionHeader("$name · ${pluralStringResource(Res.plurals.builds, builds.size, builds.size)}")
                }
                stackGroup(builds, key = { it.id }) { build, position ->
                    BuildItem(
                        build,
                        position,
                        BuildRights(canExpire = state.canExpire),
                        actions.builds,
                        title = buildTitle(build),
                        showsPlatform = state.platform == null && state.platforms.size > 1,
                        isBusy = build.id == busyId,
                        isSelected = selectedId?.let { it == build.id },
                    )
                }
            }
            item(key = "end") { EndOfBuilds(state, actions.onLoadMore) }
        }
    }
}

@Composable
private fun PlatformFilter(state: BuildsState, onFilter: (AppPlatform?) -> Unit) {
    val names = state.platforms.associateWith { Platforms.name(it.raw).asString() } + (null to stringResource(Res.string.all))
    StackFilterChips(listOf(null) + state.platforms, state.platform, { names[it].orEmpty() }, onFilter)
}

@Composable
private fun buildTitle(build: BuildModel): String = if (build.marketingVersion == null || build.version == null) {
    build.displayVersion
} else {
    "${stringResource(Res.string.build)} ${build.version}"
}

@Composable
private fun NoBuilds(modifier: Modifier) = StackEmptyState(
    stringResource(Res.string.no_builds),
    modifier,
    stringResource(Res.string.builds_you_upload_to_app_store_connect),
    StackIcons.BuildFilled,
)

/** Coming here reads the next page. After a failure only the user does. */
@Composable
private fun EndOfBuilds(state: BuildsState, onLoadMore: () -> Unit) = when {
    state.moreError != null -> {
        StackInlineError(
            "${stringResource(Res.string.couldnt_load_more_builds)}. ${state.moreError.asString()}",
            Modifier.padding(horizontal = screenMargin(), vertical = Spacing.l),
            onLoadMore,
        )
    }

    state.hasMore -> {
        LaunchedEffect(state.builds.size) { onLoadMore() }
        Box(Modifier.fillMaxWidth().padding(Spacing.l), contentAlignment = Alignment.Center) {
            StackProgress(stringResource(Res.string.loading))
        }
    }

    else -> {
        Unit
    }
}

/** In what is loaded: it does not read more. */
@Composable
private fun BuildSearch(builds: List<BuildModel>, onOpen: (BuildModel) -> Unit) {
    val query = rememberTextFieldState()
    StackSearchBar(query, stringResource(Res.string.search_by_version_or_build)) { close ->
        val text = query.text.trim().toString()
        val found = StackSearch.filter(builds, text) { listOf(it.displayVersion, it.marketingVersion, it.version) }
        TrackSearch(text, found.size)
        if (found.isEmpty()) {
            StackNoResults(text)
        } else {
            LazyColumn {
                items(found, key = { it.id }) { build ->
                    StackRow(
                        action = RowAction.Click {
                            close()
                            onOpen(build)
                        },
                        supporting = { StatusLabelLine(build.label, build.uploadedDate?.asDate()) },
                    ) { Text(build.displayVersion) }
                }
            }
        }
    }
}

@StackScreenPreview
@Composable
private fun BuildsPreview() = PreviewTheme {
    BuildsScreen(
        BuildsState(
            LoadState(hasContent = true),
            "Trailhead",
            previewBuilds,
            listOf(AppPlatform.IOS, AppPlatform.MAC_OS),
            moreError = UiText.Plain("No connection."),
            canExpire = true,
        ),
        BuildsActions(),
        rememberStackSnackbarState(),
    )
}

@StackScreenPreview
@Composable
private fun NoBuildsPreview() = PreviewTheme {
    BuildsScreen(BuildsState(LoadState(hasContent = true), "Trailhead"), BuildsActions(), rememberStackSnackbarState())
}
