package one.zerosixteen.stackconnect.feature.push.flow

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.put
import one.zerosixteen.stackconnect.core.analytics.AnalyticsValue
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.common.map
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.StackBackHandler
import one.zerosixteen.stackconnect.core.designsystem.component.StackCover
import one.zerosixteen.stackconnect.core.designsystem.component.StackStepHeader
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.navigation.LaunchNotice
import one.zerosixteen.stackconnect.core.navigation.LinkTarget
import one.zerosixteen.stackconnect.core.navigation.LocalNavigator
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.NoticeLevel
import one.zerosixteen.stackconnect.core.navigation.NoticeTrigger
import one.zerosixteen.stackconnect.core.navigation.OnboardingPushPages
import one.zerosixteen.stackconnect.core.navigation.OnboardingPushResult
import one.zerosixteen.stackconnect.core.navigation.PushPaywallPage
import one.zerosixteen.stackconnect.core.navigation.PushSubscriptionPages
import one.zerosixteen.stackconnect.core.navigation.Route
import one.zerosixteen.stackconnect.core.navigation.TopLevelDestination
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.preferences.get
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.push_onb_configure_title
import one.zerosixteen.stackconnect.feature.push.ProviderPushRoute
import one.zerosixteen.stackconnect.feature.push.common.PushAccess
import one.zerosixteen.stackconnect.feature.push.common.rememberNotificationQuestion
import one.zerosixteen.stackconnect.feature.push.hub.HubContent
import one.zerosixteen.stackconnect.feature.push.hubPane
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** The pages about push. [onEnd] is called once. */
@Composable
internal fun PushFlow(source: FlowSource, onEnd: (OnboardingPushResult) -> Unit) {
    val viewModel = koinViewModel<FlowViewModel>(key = "flow.$source") { parametersOf(source) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val end by rememberUpdatedState(onEnd)
    val question = rememberNotificationQuestion(viewModel::onPermission)
    val paywall = koinInject<PaywallSlot>().page
    val access = koinInject<PushAccess>()
    LaunchedEffect(state.end) { state.end?.let { end(it) } }
    LifecycleResumeEffect(viewModel) {
        viewModel.onResume()
        onPauseOrDispose { }
    }
    val canGoBack = state.step.previous != null
    // At the start of the onboarding the pages before these decide.
    StackBackHandler(canGoBack || state.canClose || state.step == FlowStep.CONFIGURE) {
        when {
            canGoBack -> viewModel.onBack()
            state.canClose -> viewModel.onClose()
            else -> viewModel.onContinue(needsQuestion = false)
        }
    }
    TrackedScreen(state.step.screen, state.details) {
        FlowScreen(
            state,
            FlowActions(
                onContinue = { viewModel.onContinue(question.isNeeded) },
                onAsk = {
                    viewModel.onAsk()
                    question.ask()
                },
                onOpenSettings = viewModel::onOpenSettings,
                onBack = viewModel::onBack,
                onClose = viewModel::onClose,
            ),
            FlowSlots(
                offer = paywall?.let { page -> { page.Content(source.value, viewModel::onOffer) } },
                configure = { Configure() },
                isConfigured = access.isConfigured,
            ),
        )
    }
}

/** What the billing feature may give. */
class PaywallSlot(val page: PushPaywallPage?)

private val FlowState.details: Map<String, AnalyticsValue>
    get() = buildMap {
        step.page?.let { put(AnalyticsParameterKey.PAGE, it.analytics) }
        if (step.page != null && profile.isNotEmpty()) put(AnalyticsParameterKey.PROFILE, profile.analytics)
        if (step == FlowStep.OFFER) put(AnalyticsParameterKey.SUBSCRIBED, isSubscribed.analytics)
        source.value?.let { put(AnalyticsParameterKey.SOURCE, it.analytics) }
    }

/** The hub without the subscription. Its rows open over the flow, which waits. */
@Composable
private fun Configure() {
    val navigator = LocalNavigator.current
    val hub = hubPane(isInFlow = true, onProvider = { navigator.open(ProviderPushRoute(it.raw)) })
    HubContent(hub.state, hub.actions, PaddingValues()) {
        StackStepHeader(
            stringResource(Res.string.push_onb_configure_title),
            Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s),
        )
    }
}

/** The pages inside the onboarding. */
internal class OnboardingPages(private val access: PushAccess) : OnboardingPushPages {
    /** Without the push service there is nothing to explain or to sell. */
    override suspend fun isOffered(): Boolean = access.isConfigured

    @Composable
    override fun Content(navigator: Navigator, onEnd: (OnboardingPushResult) -> Unit) =
        CompositionLocalProvider(LocalNavigator provides navigator) { PushFlow(FlowSource.ONBOARDING, onEnd) }
}

/** Shows the pages once to who finished the onboarding before they existed. */
internal class UpdatePrompt(private val access: PushAccess, private val preferences: PreferenceStore) : LaunchNotice {
    override val id = "pushUpdatePrompt"
    override val level = NoticeLevel.ANNOUNCEMENT
    override val trigger = NoticeTrigger.COLD_START
    override val changes: Flow<Unit> = preferences.observe(PreferenceKeys.hasSeenWelcome).map { }

    override suspend fun isDue(): Boolean = access.isConfigured &&
        !preferences.get(PreferenceKeys.pushUpdatePromptShown) &&
        preferences.get(PreferenceKeys.hasSeenWelcome) &&
        !access.hasSubscription()

    @Composable
    override fun Content(navigator: Navigator, onEnd: () -> Unit) {
        val end by rememberUpdatedState(onEnd)
        LaunchedEffect(Unit) {
            preferences.set(PreferenceKeys.pushUpdatePromptShown, true)
            navigator.open(LinkTarget(TopLevelDestination.NOW))
        }
        FlowCover(FlowSource.UPDATE, navigator) { end() }
    }
}

/** The pages over whatever shows, for the offers of the support sheets. */
internal class SubscriptionPages : PushSubscriptionPages {
    @Composable
    override fun Content(
        navigator: Navigator,
        onEnd: (OnboardingPushResult) -> Unit,
    ) = FlowCover(FlowSource.SUPPORT_SHEET, navigator, onEnd)
}

/** The last page opens screens of the app, below this cover: it makes room for them. */
@Composable
private fun FlowCover(source: FlowSource, navigator: Navigator, onEnd: (OnboardingPushResult) -> Unit) {
    var isAway by rememberSaveable { mutableStateOf(false) }
    val opening = remember(navigator) {
        object : Navigator by navigator {
            override fun open(route: Route) {
                isAway = true
                navigator.open(route)
            }
        }
    }
    LaunchedEffect(navigator, isAway) {
        if (!isAway) return@LaunchedEffect
        val _ = navigator.hasOpenScreens.dropWhile { !it }.first { !it }
        isAway = false
    }
    if (isAway) return
    StackCover(onBack = {}) {
        CompositionLocalProvider(LocalNavigator provides opening) { PushFlow(source, onEnd) }
    }
}
