package one.zerosixteen.stackconnect.feature.appstore.list

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.designsystem.adaptive.StackListDetail
import one.zerosixteen.stackconnect.core.designsystem.adaptive.WidthClass
import one.zerosixteen.stackconnect.core.designsystem.adaptive.currentWidthClass
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.providerType
import one.zerosixteen.stackconnect.core.navigation.AccountSettingsRoute
import one.zerosixteen.stackconnect.core.navigation.AppStoreAppRoute
import one.zerosixteen.stackconnect.core.navigation.AppStoreUsersRoute
import one.zerosixteen.stackconnect.core.navigation.ConnectAccountRoute
import one.zerosixteen.stackconnect.core.navigation.ConnectSource
import one.zerosixteen.stackconnect.core.navigation.GooglePlayAppRoute
import one.zerosixteen.stackconnect.core.navigation.HiddenAppsRoute
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.Route
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.feature.appstore.app.AppDetail
import one.zerosixteen.stackconnect.feature.appstore.common.FeatureScreen
import one.zerosixteen.stackconnect.feature.appstore.common.ScreenScope
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** The apps of an account, beside the one that is open when the window is wide. */
@Composable
internal fun AppListPanes(accountId: String, navigator: Navigator) {
    if (currentWidthClass() >= WidthClass.EXPANDED) {
        StackListDetail(
            list = { selectedId, onOpen -> AppList(accountId, navigator, onOpen, selectedId) },
            detail = { id, onBack -> key(id) { ScreenScope { AppDetail(accountId, id, navigator, onBack) } } },
        )
    } else {
        AppList(accountId, navigator, onOpen = { navigator.open(AppStoreAppRoute(accountId, it)) })
    }
}

@Composable
private fun AppList(accountId: String, navigator: Navigator, onOpen: (String) -> Unit, selectedId: String? = null) {
    val viewModel = koinViewModel<AppListViewModel> { parametersOf(accountId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()

    fun go(button: AnalyticsButton, route: Route) {
        viewModel.tap(button)
        navigator.open(route)
    }
    FeatureScreen(viewModel, snackbar) {
        AppListScreen(
            state,
            AppListActions(
                onBack = navigator::back,
                onOpen = {
                    viewModel.tap(AnalyticsButton.APP)
                    onOpen(it)
                },
                onTogglePin = viewModel::togglePin,
                onHide = viewModel::hide,
                onOpenHidden = { go(AnalyticsButton.ARCHIVED_APPS, HiddenAppsRoute(accountId)) },
                onOpenUsers = { navigator.open(AppStoreUsersRoute(accountId)) },
                onOpenSettings = { go(AnalyticsButton.ACCOUNT_SETTINGS, AccountSettingsRoute(accountId)) },
                onReconnect = { go(AnalyticsButton.SIGN_IN_AGAIN, ConnectAccountRoute.reconnect(accountId, ConnectSource.OTHER)) },
                onRefresh = viewModel::refresh,
                onDismissTip = viewModel::dismissTip,
            ),
            snackbar,
            selectedId = selectedId,
        )
    }
}

@Composable
internal fun HiddenApps(accountId: String, navigator: Navigator) {
    val accounts = koinInject<AccountRepository>()
    val provider by produceState<ProviderType?>(null, accountId) { value = accounts.find(accountId)?.providerType }
    provider?.let { HiddenApps(accountId, it, navigator) }
}

@Composable
private fun HiddenApps(accountId: String, provider: ProviderType, navigator: Navigator) {
    val viewModel = koinViewModel<HiddenAppsViewModel> { parametersOf(accountId, provider) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    FeatureScreen(viewModel, snackbar) {
        HiddenAppsScreen(
            state,
            snackbar,
            onBack = navigator::back,
            onOpen = {
                viewModel.tap(AnalyticsButton.APP)
                navigator.open(if (state.isGooglePlay) GooglePlayAppRoute(accountId, it) else AppStoreAppRoute(accountId, it))
            },
            onShow = viewModel::showAgain,
            onRefresh = viewModel::refresh,
        )
    }
}
