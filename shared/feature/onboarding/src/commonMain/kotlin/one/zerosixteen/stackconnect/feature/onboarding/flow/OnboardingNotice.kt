package one.zerosixteen.stackconnect.feature.onboarding.flow

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.Flow
import one.zerosixteen.stackconnect.core.designsystem.analytics.LocalAnalyticsScreen
import one.zerosixteen.stackconnect.core.designsystem.component.StackCover
import one.zerosixteen.stackconnect.core.navigation.BackupImportRoute
import one.zerosixteen.stackconnect.core.navigation.BackupSource
import one.zerosixteen.stackconnect.core.navigation.ConnectAccountRoute
import one.zerosixteen.stackconnect.core.navigation.ConnectSource
import one.zerosixteen.stackconnect.core.navigation.LaunchNotice
import one.zerosixteen.stackconnect.core.navigation.LinkTarget
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.NoticeLevel
import one.zerosixteen.stackconnect.core.navigation.NoticeTrigger
import one.zerosixteen.stackconnect.core.navigation.OnboardingPushPages
import one.zerosixteen.stackconnect.core.navigation.TopLevelDestination
import one.zerosixteen.stackconnect.core.security.rememberSendToBackground
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

internal class OnboardingNotice(private val status: OnboardingStatus) : LaunchNotice {
    override val id = "onboarding"
    override val level = NoticeLevel.ONBOARDING
    override val trigger = NoticeTrigger.ANY_TIME
    override val changes: Flow<Unit> = status.changes

    override suspend fun isDue(): Boolean = status.isDue()

    @Composable
    override fun Content(navigator: Navigator, onEnd: () -> Unit) {
        val viewModel = koinViewModel<OnboardingViewModel>(key = "onboarding-${status.resets}")
        val state by viewModel.state.collectAsStateWithLifecycle()
        val end by rememberUpdatedState(onEnd)
        val currentNavigator by rememberUpdatedState(navigator)
        LaunchedEffect(state.end) {
            if (state.end == null) return@LaunchedEffect
            currentNavigator.open(LinkTarget(TopLevelDestination.NOW))
            end()
        }
        // The wizard and the import are screens of the app, below this cover: it makes room for them.
        val isCovered by remember(navigator) { navigator.hasOpenScreens }.collectAsStateWithLifecycle(initialValue = null)
        var wasCovered by rememberSaveable { mutableStateOf(false) }
        LaunchedEffect(isCovered) {
            val covered = isCovered ?: return@LaunchedEffect
            if (wasCovered && !covered) viewModel.onReturn()
            wasCovered = covered
        }
        if (state.isLoaded && state.end == null && isCovered == false) {
            Onboarding(viewModel, state, navigator)
        }
    }
}

@Composable
private fun Onboarding(viewModel: OnboardingViewModel, state: OnboardingUiState, navigator: Navigator) {
    val sendToBackground = rememberSendToBackground()
    val push = koinInject<OnboardingPush>().pages
    // There is no way back from the first page: Android then leaves the app.
    val onBack: () -> Unit = {
        when {
            state.previous != null -> viewModel.onBack()
            state.step == OnboardingStep.Welcome(1) -> sendToBackground?.invoke()
        }
    }
    StackCover(onBack) {
        if (state.step == OnboardingStep.Push && push != null) {
            push.Content(navigator, viewModel::onPushEnd)
        } else {
            CompositionLocalProvider(LocalAnalyticsScreen provides state.step.screen) {
                OnboardingScreen(
                    state,
                    OnboardingFields(viewModel.projects.name, viewModel.projects.description, viewModel.projects.search),
                    OnboardingActions(
                        onPrimary = viewModel::onPrimary,
                        onSecondary = {
                            if (state.step == OnboardingStep.Welcome(1)) {
                                viewModel.onRestore()
                                navigator.open(BackupImportRoute(BackupSource.ONBOARDING))
                            } else {
                                viewModel.onSecondary()
                            }
                        },
                        onSkip = viewModel::onSkip,
                        onBack = viewModel::onBack,
                        onSwipe = viewModel::onSwipe,
                        onProfile = viewModel::onProfile,
                        onConnect = { provider ->
                            viewModel.accounts.onConnect(provider)
                            navigator.open(ConnectAccountRoute.provider(provider, ConnectSource.ONBOARDING))
                        },
                        onRetry = viewModel.accounts::onRetry,
                        onSuggestion = viewModel.projects::onSuggestion,
                        onNameChanged = viewModel.projects::onNameChanged,
                        onColor = viewModel.projects::onColor,
                        onItem = viewModel.projects::onItem,
                        onGroup = viewModel.projects::onGroup,
                        onCompany = viewModel.projects::onCompany,
                    ),
                )
            }
        }
    }
}

/** What the push feature may give. */
internal class OnboardingPush(val pages: OnboardingPushPages?)
