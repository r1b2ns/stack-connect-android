package one.zerosixteen.stackconnect.feature.code.list

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.collect
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.designsystem.adaptive.StackListDetail
import one.zerosixteen.stackconnect.core.designsystem.adaptive.WidthClass
import one.zerosixteen.stackconnect.core.designsystem.adaptive.currentWidthClass
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.navigation.AccountSettingsRoute
import one.zerosixteen.stackconnect.core.navigation.CodeFeedRoute
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.RepositoryRoute
import one.zerosixteen.stackconnect.core.navigation.Route
import one.zerosixteen.stackconnect.feature.code.HiddenRepositoriesRoute
import one.zerosixteen.stackconnect.feature.code.NotImportedRepositoriesRoute
import one.zerosixteen.stackconnect.feature.code.common.CodeScreen
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.ScreenScope
import one.zerosixteen.stackconnect.feature.code.common.updateToken
import one.zerosixteen.stackconnect.feature.code.history.route
import one.zerosixteen.stackconnect.feature.code.home.RepositoryHome
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** The repositories of an account, beside the one that is open when the window is wide. */
@Composable
internal fun RepositoryListPanes(accountId: String, navigator: Navigator) {
    if (currentWidthClass() >= WidthClass.EXPANDED) {
        StackListDetail(
            list = { selectedId, onOpen -> RepositoryList(accountId, navigator, onOpen, selectedId) },
            detail = { id, onBack -> key(id) { ScreenScope { RepositoryHome(RepositoryRef(accountId, id), navigator, onBack) } } },
        )
    } else {
        RepositoryList(accountId, navigator, onOpen = { navigator.open(RepositoryRoute(accountId, it)) })
    }
}

@Composable
private fun RepositoryList(accountId: String, navigator: Navigator, onOpen: (String) -> Unit, selectedId: String? = null) {
    val viewModel = koinViewModel<RepositoryListViewModel> { parametersOf(accountId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val search by viewModel.search.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    LifecycleResumeEffect(viewModel) {
        viewModel.resumed()
        onPauseOrDispose { }
    }

    fun go(button: AnalyticsButton, route: Route) {
        viewModel.tap(button)
        navigator.open(route)
    }
    CodeScreen(viewModel, snackbar, navigator) {
        RepositoryListScreen(
            state,
            search,
            RepositoryListActions(
                onBack = navigator::back,
                onOpen = {
                    viewModel.tap(AnalyticsButton.REPOSITORY)
                    onOpen(it)
                },
                onOpenFeed = { go(AnalyticsButton.CODE_FEED_BELL, CodeFeedRoute(accountId)) },
                onOpenSettings = { go(AnalyticsButton.ACCOUNT_SETTINGS, AccountSettingsRoute(accountId)) },
                onOpenHidden = { go(AnalyticsButton.ARCHIVED_APPS, HiddenRepositoriesRoute(accountId)) },
                onOpenNotImported = { go(AnalyticsButton.NOT_IMPORTED_REPOSITORIES, NotImportedRepositoriesRoute(accountId)) },
                onUpdateToken = {
                    viewModel.tap(AnalyticsButton.UPDATE_TOKEN)
                    navigator.updateToken(accountId)
                },
                onRefresh = viewModel::refresh,
                onShowScope = viewModel::show,
                onRowShown = viewModel::loadSummary,
                onTogglePin = viewModel::togglePin,
                onHide = viewModel::hide,
                onStopImporting = viewModel::stopImporting,
                onSearch = viewModel::search,
                onSort = viewModel::sort,
                onRetrySearch = viewModel::retrySearch,
                onMoreResults = viewModel::loadMoreResults,
            ),
            snackbar,
            selectedId = selectedId,
        )
    }
}

@Composable
internal fun HiddenRepositories(accountId: String, navigator: Navigator) {
    val viewModel = koinViewModel<HiddenRepositoriesViewModel> { parametersOf(accountId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    CodeScreen(viewModel, snackbar, navigator) {
        HiddenRepositoriesScreen(
            state,
            onBack = navigator::back,
            onOpen = {
                viewModel.tap(AnalyticsButton.REPOSITORY)
                navigator.open(RepositoryRoute(accountId, it))
            },
            onShow = viewModel::showAgain,
            snackbar = snackbar,
        )
    }
}

@Composable
internal fun NotImportedRepositories(accountId: String, navigator: Navigator) {
    val viewModel = koinViewModel<NotImportedRepositoriesViewModel> { parametersOf(accountId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()

    fun open(id: String) {
        viewModel.tap(AnalyticsButton.REPOSITORY)
        navigator.open(RepositoryRoute(accountId, id))
    }
    LaunchedEffect(viewModel) { viewModel.opening.collect(::open) }
    CodeScreen(viewModel, snackbar, navigator) {
        NotImportedRepositoriesScreen(
            state,
            onBack = navigator::back,
            onOpen = ::open,
            onImport = viewModel::import,
            onRefresh = {
                viewModel.tap(AnalyticsButton.TRY_AGAIN)
                viewModel.load()
            },
            onUpdateToken = { navigator.updateToken(accountId) },
            snackbar = snackbar,
        )
    }
}
