package one.zerosixteen.stackconnect.feature.projects.delivery

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.deliveries.repositoryId
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.files.rememberLinkOpener
import one.zerosixteen.stackconnect.core.navigation.BuildRoute
import one.zerosixteen.stackconnect.core.navigation.DeliveryRoute
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.PipelineRunRoute
import one.zerosixteen.stackconnect.feature.projects.common.rememberNow
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds

@Composable
internal fun DeliveryTracker(route: DeliveryRoute, navigator: Navigator) {
    val viewModel = koinViewModel<DeliveryViewModel> { parametersOf(route) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isInProgress = state.delivery?.state?.isInProgress == true
    val now = rememberNow(koinInject<Clock>(), every = if (isInProgress) 1.seconds else null)
    val openLink = rememberLinkOpener()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(viewModel, lifecycle) { lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.follow() } }
    TrackedScreen(viewModel.screen) {
        DeliveryScreen(
            state,
            { now.value },
            DeliveryActions(
                onBack = navigator::back,
                onRefresh = viewModel::refresh,
                onRun = {
                    viewModel.tap(AnalyticsButton.DELIVERY_RUN)
                    navigator.open(PipelineRunRoute(route.accountId, route.repositoryId, route.runId))
                },
                onLink = { link ->
                    viewModel.tap(link.button)
                    when (link) {
                        is DeliveryLink.TestFlight -> navigator.open(BuildRoute(link.accountId, link.appId, link.buildId))
                        is DeliveryLink.PlayConsole -> openLink(link.url)
                        is DeliveryLink.Firebase -> openLink(link.url)
                        is DeliveryLink.CodeHost -> openLink(link.url)
                    }
                },
            ),
        )
    }
}

private val DeliveryLink.button: AnalyticsButton
    get() = when (this) {
        is DeliveryLink.TestFlight -> AnalyticsButton.OPEN_TEST_FLIGHT_BUILD
        is DeliveryLink.PlayConsole -> AnalyticsButton.OPEN_PLAY_CONSOLE
        is DeliveryLink.Firebase -> AnalyticsButton.OPEN_FIREBASE_CONSOLE
        is DeliveryLink.CodeHost -> AnalyticsButton.OPEN_PIPELINE_RUN
    }
