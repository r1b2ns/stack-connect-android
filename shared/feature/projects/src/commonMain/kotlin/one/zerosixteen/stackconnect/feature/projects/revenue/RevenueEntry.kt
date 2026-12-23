package one.zerosixteen.stackconnect.feature.projects.revenue

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.navigation.AppPushSettingsRoute
import one.zerosixteen.stackconnect.core.navigation.ConnectAccountRoute
import one.zerosixteen.stackconnect.core.navigation.ConnectSource
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.RevenueRoute
import one.zerosixteen.stackconnect.feature.projects.common.rememberNow
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes

@Composable
internal fun Revenue(route: RevenueRoute, navigator: Navigator) {
    val viewModel = koinViewModel<RevenueViewModel> { parametersOf(route) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val now = rememberNow(koinInject<Clock>(), every = 1.minutes)
    val snackbar = rememberStackSnackbarState()
    LaunchedEffect(now.value) { viewModel.onTime(now.value) }
    FeatureScreen(viewModel, snackbar) {
        RevenueScreen(
            state,
            { now.value },
            RevenueActions(
                onBack = navigator::back,
                onRange = viewModel::setRange,
                onTile = viewModel::toggleFilter,
                onShowAll = viewModel::showAll,
                onEvent = viewModel::open,
                onCloseEvent = viewModel::closeEvent,
                onTurnOnAlerts = {
                    viewModel.tap(AnalyticsButton.TURN_ON_REVENUE_ALERTS)
                    navigator.open(AppPushSettingsRoute(route.accountId, route.appId))
                },
                onAddKey = {
                    viewModel.tap(AnalyticsButton.ADD_API_KEY)
                    navigator.open(ConnectAccountRoute.appStoreKey(ConnectSource.REVENUE))
                },
            ),
            snackbar,
        )
    }
}
