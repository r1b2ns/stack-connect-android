package one.zerosixteen.stackconnect.feature.billing.plan

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.AnalyticsValue
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.billing.PushPlanOffer
import one.zerosixteen.stackconnect.core.billing.PushSale
import one.zerosixteen.stackconnect.core.billing.PushShop
import one.zerosixteen.stackconnect.core.billing.StoreAnswer
import one.zerosixteen.stackconnect.core.billing.StoreError
import one.zerosixteen.stackconnect.core.push.entitlement.PushEntitlement
import one.zerosixteen.stackconnect.core.push.entitlement.PushEntitlements
import one.zerosixteen.stackconnect.core.push.entitlement.PushPlan
import one.zerosixteen.stackconnect.feature.billing.common.details
import one.zerosixteen.stackconnect.feature.billing.common.kind
import one.zerosixteen.stackconnect.feature.billing.common.result

@Immutable
internal sealed interface PlanChange {
    data object Loading : PlanChange

    /** @param offer the plan there is besides the current one */
    data class Ready(val offer: PushPlanOffer) : PlanChange

    data class Unavailable(val error: StoreError) : PlanChange

    /** Google Play changes only a subscription that renews and that this account bought. */
    data object Blocked : PlanChange

    data class Done(val plan: PushPlan) : PlanChange
}

@Immutable
internal data class ChangePlanState(
    val current: PushPlan? = null,
    val change: PlanChange = PlanChange.Loading,
    val isBuying: Boolean = false,
    val isPending: Boolean = false,
    val error: StoreError? = null,
)

/** Moves the subscription from one plan to the other. */
internal class ChangePlanViewModel(
    private val shop: PushShop,
    private val entitlements: PushEntitlements,
    private val analytics: AnalyticsTracker,
) : ViewModel() {
    private val current = MutableStateFlow(ChangePlanState())
    val state: StateFlow<ChangePlanState> = current.asStateFlow()

    init {
        load()
    }

    private fun load() {
        current.value = ChangePlanState()
        viewModelScope.launch {
            val entitlement = entitlements.state.first { it != PushEntitlement.Loading }
            val plan = (entitlement as? PushEntitlement.Active)?.takeIf { it.end == null || it.end is PushEntitlement.End.Renews }?.plan
            current.value = ChangePlanState(plan, if (plan == null) PlanChange.Blocked else offerBesides(plan))
        }
    }

    private suspend fun offerBesides(plan: PushPlan): PlanChange = when (val answer = shop.plans()) {
        is StoreAnswer.Failed -> {
            PlanChange.Unavailable(answer.error)
        }

        is StoreAnswer.Found -> {
            answer.value
                .find { it.plan != plan }
                // Who changes the plan had the product already.
                ?.let { PlanChange.Ready(it.copy(product = it.product.copy(trial = null))) }
                ?: PlanChange.Unavailable(StoreError.NOT_ON_SALE)
        }
    }

    fun onRetry() {
        tap(AnalyticsButton.TRY_AGAIN)
        load()
    }

    fun onChange() {
        val offer = (current.value.change as? PlanChange.Ready)?.offer?.takeUnless { current.value.isBuying } ?: return
        val details = mapOf(AnalyticsParameterKey.KIND to offer.plan.kind.analytics, AnalyticsParameterKey.TRIAL to false.analytics)
        tap(AnalyticsButton.ONBOARDING_PUSH_SUBSCRIBE, details + SOURCE)
        current.update { it.copy(isBuying = true, isPending = false, error = null) }
        viewModelScope.launch {
            val sale = shop.change(offer)
            val event = AnalyticsEvent.action(
                AnalyticsAction.ONBOARDING_PUSH_PURCHASE,
                sale.result,
                AnalyticsScreen.PUSH_SETTINGS,
                sale.details(offer.plan.kind) + SOURCE,
            )
            analytics.track(event)
            current.update { state ->
                state.copy(
                    isBuying = false,
                    isPending = sale == PushSale.Pending,
                    error = (sale as? PushSale.Failed)?.error,
                    change = when (sale) {
                        // Google Play made the change. The push service hears of it again when it can be reached.
                        PushSale.Active, PushSale.Unconfirmed -> PlanChange.Done(offer.plan)

                        PushSale.Nothing -> PlanChange.Blocked

                        PushSale.Pending, PushSale.Canceled, is PushSale.Failed -> state.change
                    },
                )
            }
        }
    }

    fun onManage() {
        tap(AnalyticsButton.PUSH_SUBSCRIPTION_MANAGE)
        shop.openManagement()
    }

    private fun tap(button: AnalyticsButton, details: Map<String, AnalyticsValue> = emptyMap()) =
        analytics.track(AnalyticsEvent.buttonTap(button, AnalyticsScreen.PUSH_SETTINGS, details))

    private companion object {
        val SOURCE = mapOf(AnalyticsParameterKey.SOURCE to "settings".analytics)
    }
}
