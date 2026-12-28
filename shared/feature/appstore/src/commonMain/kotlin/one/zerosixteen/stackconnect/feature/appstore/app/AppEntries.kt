package one.zerosixteen.stackconnect.feature.appstore.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.navigation.AnalyticsReportsRoute
import one.zerosixteen.stackconnect.core.navigation.AppPushSettingsRoute
import one.zerosixteen.stackconnect.core.navigation.AppReviewsRoute
import one.zerosixteen.stackconnect.core.navigation.AppStoreVersionRoute
import one.zerosixteen.stackconnect.core.navigation.ConnectAccountRoute
import one.zerosixteen.stackconnect.core.navigation.ConnectSource
import one.zerosixteen.stackconnect.core.navigation.LocalHasPush
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.OfferCodesRoute
import one.zerosixteen.stackconnect.core.navigation.RevenueRoute
import one.zerosixteen.stackconnect.core.navigation.Route
import one.zerosixteen.stackconnect.core.navigation.SubmissionsRoute
import one.zerosixteen.stackconnect.core.navigation.TestFlightRoute
import one.zerosixteen.stackconnect.feature.appstore.AppAccessibilityRoute
import one.zerosixteen.stackconnect.feature.appstore.AppHistoryRoute
import one.zerosixteen.stackconnect.feature.appstore.AppInformationRoute
import one.zerosixteen.stackconnect.feature.appstore.AppPrivacyRoute
import one.zerosixteen.stackconnect.feature.appstore.VersionListRoute
import one.zerosixteen.stackconnect.feature.appstore.common.AppStoreLinks
import one.zerosixteen.stackconnect.feature.appstore.submit.VersionPrompts
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** @param onBack `null` when the app is beside the list. */
@Composable
internal fun AppDetail(accountId: String, appId: String, navigator: Navigator, onBack: (() -> Unit)?) {
    val viewModel = koinViewModel<AppDetailViewModel> { parametersOf(accountId, appId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isActing by viewModel.isWriting.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val browser = LocalUriHandler.current
    var isCreating by rememberSaveable { mutableStateOf(false) }

    fun go(button: AnalyticsButton, route: Route) {
        viewModel.tap(button)
        navigator.open(route)
    }
    FeatureScreen(viewModel, snackbar) {
        AppDetailScreen(
            state,
            AppDetailActions(
                onBack = onBack,
                onOpen = { if (viewModel.open(it)) navigator.open(it.route(accountId, appId)) },
                onOpenVersion = { go(AnalyticsButton.VERSION, AppStoreVersionRoute(accountId, appId, it.id)) },
                onSeeAll = { go(AnalyticsButton.SEE_ALL, VersionListRoute(accountId, appId, it)) },
                onAct = viewModel::ask,
                onCreateVersion = {
                    viewModel.tap(AnalyticsButton.CREATE_PLATFORM)
                    isCreating = true
                },
                onTogglePin = viewModel::togglePin,
                onToggleHidden = viewModel::toggleHidden,
                onOpenPush = { go(AnalyticsButton.APP_PUSH, AppPushSettingsRoute(accountId, appId)) }.takeIf { LocalHasPush.current },
                onOpenResolutionCenter = {
                    viewModel.tap(AnalyticsButton.RESOLUTION_CENTER)
                    browser.openUri(AppStoreLinks.resolutionCenter(appId))
                },
                onAddKey = { go(AnalyticsButton.ADD_API_KEY, ConnectAccountRoute.appStoreKey(ConnectSource.APP_DETAIL)) },
                onRefresh = viewModel::refresh,
            ),
            snackbar,
            isActing = isActing,
        )
        VersionPrompts(viewModel) { navigator.open(SubmissionsRoute(accountId, appId)) }
    }
    if (isCreating) NewVersion(accountId, appId, onClose = { isCreating = false })
}

private fun AppEntry.route(accountId: String, appId: String): Route = when (this) {
    AppEntry.INFORMATION -> AppInformationRoute(accountId, appId)
    AppEntry.SUBMISSIONS -> SubmissionsRoute(accountId, appId)
    AppEntry.HISTORY -> AppHistoryRoute(accountId, appId)
    AppEntry.PRIVACY -> AppPrivacyRoute(accountId, appId)
    AppEntry.ACCESSIBILITY -> AppAccessibilityRoute(accountId, appId)
    AppEntry.REVIEWS -> AppReviewsRoute(accountId, appId)
    AppEntry.ANALYTICS -> AnalyticsReportsRoute(accountId, appId)
    AppEntry.REVENUE -> RevenueRoute(accountId, appId)
    AppEntry.TEST_FLIGHT -> TestFlightRoute(accountId, appId)
    AppEntry.OFFER_CODES -> OfferCodesRoute(accountId, appId)
}
