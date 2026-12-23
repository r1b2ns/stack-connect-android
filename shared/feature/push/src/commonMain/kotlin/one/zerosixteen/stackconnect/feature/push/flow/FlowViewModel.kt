package one.zerosixteen.stackconnect.feature.push.flow

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.put
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsValue
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsStepExit
import one.zerosixteen.stackconnect.core.model.providerType
import one.zerosixteen.stackconnect.core.navigation.OnboardingPushResult
import one.zerosixteen.stackconnect.core.navigation.PushPaywallResult
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.preferences.get
import one.zerosixteen.stackconnect.core.push.entitlement.PushEntitlement
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.feature.push.common.PushServices

/** Explains push, asks for the permission, sells the subscription and lets the user choose what sends alerts. */
class FlowViewModel(
    private val source: FlowSource,
    private val accounts: AccountRepository,
    private val preferences: PreferenceStore,
    private val services: PushServices,
) : ViewModel() {
    private val current = MutableStateFlow(FlowState(source = source))

    val state: StateFlow<FlowState> = combine(current, services.access.entitlement) { state, entitlement ->
        state.copy(entitlement = entitlement)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, current.value)

    init {
        services.permission.refresh()
        viewModelScope.launch {
            // After an update the examples follow what is connected, not a profile chosen long ago.
            val profile = if (source == FlowSource.UPDATE) "" else preferences.get(PreferenceKeys.onboardingProfile)
            val providers = accounts.all().map { it.providerType }.toSet()
            current.update { it.copy(profile = profile, audience = FlowAudience.of(profile, providers)) }
        }
        viewModelScope.launch { val _ = services.access.refresh() }
        viewModelScope.launch { services.access.entitlement.collect(::decideOffer) }
    }

    /** Once for each time the offer opens. */
    private fun decideOffer(entitlement: PushEntitlement) {
        if (entitlement == PushEntitlement.Loading) return
        current.update { state ->
            if (state.step == FlowStep.OFFER && state.wasSubscribed == null) state.copy(wasSubscribed = entitlement.hasAccess) else state
        }
    }

    /** @param needsQuestion the system has to be asked for the permission */
    fun onContinue(needsQuestion: Boolean) {
        val step = current.value.step
        val details = buildMap {
            step.page?.let { put(AnalyticsParameterKey.PAGE, it.analytics) }
            if (step == FlowStep.OFFER) put(AnalyticsParameterKey.SUBSCRIBED, true.analytics)
            if (step == FlowStep.PERMISSION) put(AnalyticsParameterKey.ENABLED, false.analytics)
        }
        tap(if (step == FlowStep.CONFIGURE) AnalyticsButton.DONE else AnalyticsButton.ONBOARDING_CONTINUE, details)
        when (step) {
            FlowStep.LIVE -> go(FlowStep.ALERTS)
            FlowStep.ALERTS -> go(FlowStep.PRIVACY)
            FlowStep.PRIVACY -> afterPrivacy(needsQuestion)
            FlowStep.PERMISSION -> go(FlowStep.OFFER)
            FlowStep.OFFER -> if (state.value.isSubscribed) go(FlowStep.CONFIGURE) else end()
            FlowStep.CONFIGURE -> end()
        }
    }

    private fun afterPrivacy(needsQuestion: Boolean) {
        services.permission.refresh()
        if (services.permission.isAllowed.value) {
            go(FlowStep.OFFER)
        } else {
            current.update { it.copy(isDenied = !needsQuestion) }
            go(FlowStep.PERMISSION)
        }
    }

    fun onAsk() {
        tap(AnalyticsButton.ONBOARDING_PUSH_ALLOW)
        current.update { it.copy(isAsking = true) }
    }

    fun onPermission(isAllowed: Boolean) {
        viewModelScope.launch {
            services.permission.onAnswer(isAllowed, FlowStep.PERMISSION.screen)
            val outcome = if (isAllowed) "allowed" else "denied"
            val details = mapOf(AnalyticsParameterKey.OUTCOME to outcome.analytics) + sourceDetails
            val screen = FlowStep.PERMISSION.screen
            services.tracker.track(AnalyticsEvent.action(AnalyticsAction.ONBOARDING_PUSH_PERMISSION, null, screen, details))
            current.update { it.copy(isAsking = false, isDenied = !isAllowed) }
            if (isAllowed && current.value.step == FlowStep.PERMISSION) go(FlowStep.OFFER)
        }
    }

    fun onOpenSettings() {
        tap(AnalyticsButton.OPEN_SYSTEM_SETTINGS)
        services.permission.openSettings()
    }

    /** Back from the settings of the system. */
    fun onResume() {
        services.permission.refresh()
        val shown = current.value
        if (shown.step == FlowStep.PERMISSION && shown.isDenied && services.permission.isAllowed.value) go(FlowStep.OFFER)
    }

    fun onOffer(result: PushPaywallResult) = when (result) {
        PushPaywallResult.SUBSCRIBED -> go(FlowStep.CONFIGURE)
        PushPaywallResult.DECLINED -> end(OnboardingPushResult.DECLINED)
    }

    fun onBack() {
        val previous = current.value.step.previous ?: return
        if (current.value.isAsking) return
        tap(AnalyticsButton.ONBOARDING_BACK)
        go(previous, AnalyticsStepExit.BACK)
    }

    fun onClose() {
        if (current.value.isAsking) return
        tap(AnalyticsButton.CLOSE)
        end()
    }

    private fun go(step: FlowStep, exit: AnalyticsStepExit = AnalyticsStepExit.NEXT) {
        reportExit(exit)
        current.update { it.copy(step = step, wasSubscribed = null) }
        decideOffer(services.access.current)
    }

    private fun end() = end(if (state.value.isSubscribed) OnboardingPushResult.SUBSCRIBED else OnboardingPushResult.DECLINED)

    private fun end(result: OnboardingPushResult) {
        reportExit(if (current.value.step == FlowStep.CONFIGURE) AnalyticsStepExit.COMPLETED else AnalyticsStepExit.SKIP)
        current.update { it.copy(end = result) }
    }

    private fun reportExit(exit: AnalyticsStepExit) {
        val step = current.value.step
        val details = sourceDetails + buildMap {
            put(AnalyticsParameterKey.EXIT, exit.value.analytics)
            step.page?.let { put(AnalyticsParameterKey.PAGE, it.analytics) }
        }
        services.tracker.track(AnalyticsEvent.action(AnalyticsAction.ONBOARDING_STEP_EXIT, null, step.screen, details))
    }

    private val sourceDetails: Map<String, AnalyticsValue>
        get() = source.value?.let { mapOf(AnalyticsParameterKey.SOURCE to it.analytics) }.orEmpty()

    private fun tap(button: AnalyticsButton, details: Map<String, AnalyticsValue> = emptyMap()) =
        services.tracker.track(AnalyticsEvent.buttonTap(button, current.value.step.screen, details))
}
