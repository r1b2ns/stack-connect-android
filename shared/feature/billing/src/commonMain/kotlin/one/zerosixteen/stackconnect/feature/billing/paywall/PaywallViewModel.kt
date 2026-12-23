package one.zerosixteen.stackconnect.feature.billing.paywall

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsResult
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.AnalyticsValue
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorPresentation
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.billing.PushPlanOffer
import one.zerosixteen.stackconnect.core.billing.PushSale
import one.zerosixteen.stackconnect.core.billing.PushShop
import one.zerosixteen.stackconnect.core.billing.StoreAnswer
import one.zerosixteen.stackconnect.core.billing.StoreError
import one.zerosixteen.stackconnect.core.navigation.PushPaywallResult
import one.zerosixteen.stackconnect.core.push.entitlement.PushEntitlement
import one.zerosixteen.stackconnect.core.push.entitlement.PushEntitlements
import one.zerosixteen.stackconnect.core.push.entitlement.PushPlan
import one.zerosixteen.stackconnect.feature.billing.common.category
import one.zerosixteen.stackconnect.feature.billing.common.details
import one.zerosixteen.stackconnect.feature.billing.common.kind
import one.zerosixteen.stackconnect.feature.billing.common.result

/** What the paywall offers. */
@Immutable
internal sealed interface PaywallOffer {
    data object Loading : PaywallOffer

    /** The yearly plan first; never empty. */
    data class Plans(val plans: List<PushPlanOffer>) : PaywallOffer

    data class Unavailable(val error: StoreError) : PaywallOffer

    /** There is a subscription, and it waits for a payment or was paused: another one would be paid twice. */
    data class Suspended(val isPaused: Boolean) : PaywallOffer

    /** It is paid for, and the push service did not say yes yet. */
    data object Paid : PaywallOffer
}

internal enum class PaywallWork { BUYING, RESTORING }

/** What the last try ended with. */
@Immutable
internal sealed interface PaywallNote {
    data object Pending : PaywallNote

    data class PurchaseFailed(val error: StoreError) : PaywallNote

    data object NothingFound : PaywallNote

    data object RestoreFailed : PaywallNote
}

@Immutable
internal data class PaywallState(
    val offer: PaywallOffer = PaywallOffer.Loading,
    val selected: PushPlan = PushPlan.YEARLY,
    val work: PaywallWork? = null,
    val note: PaywallNote? = null,
    val end: PushPaywallResult? = null,
) {
    /** The plan the button buys. */
    val chosen: PushPlanOffer?
        get() = (offer as? PaywallOffer.Plans)?.plans?.let { plans -> plans.find { it.plan == selected } ?: plans.first() }

    /** How much less a year costs, in percent. */
    val saved: Int? get() = (offer as? PaywallOffer.Plans)?.plans?.let(PushPlanOffer::savedPercent)
}

/** @param source where the pages were opened from, for analytics */
internal class PaywallViewModel(
    private val source: String?,
    private val shop: PushShop,
    private val entitlements: PushEntitlements,
    private val analytics: AnalyticsTracker,
) : ViewModel() {
    private val current = MutableStateFlow(PaywallState())
    private var loading: Job? = null
    val state: StateFlow<PaywallState> = current.asStateFlow()

    init {
        load()
        viewModelScope.launch { entitlements.state.collect(::onEntitlement) }
        viewModelScope.launch {
            shop.isPending.collect { isPending ->
                current.update { state ->
                    when {
                        isPending -> state.copy(note = state.note ?: PaywallNote.Pending)
                        state.note == PaywallNote.Pending -> state.copy(note = null)
                        else -> state
                    }
                }
            }
        }
    }

    /** Also when a payment arrives late, or a code was entered in the Play Store. */
    private fun onEntitlement(entitlement: PushEntitlement) {
        when {
            entitlement.hasAccess -> {
                current.update { it.copy(work = null, end = PushPaywallResult.SUBSCRIBED) }
            }

            entitlement is PushEntitlement.Suspended -> {
                current.update { it.copy(offer = PaywallOffer.Suspended(entitlement.isPaused), note = null) }
            }

            current.value.offer is PaywallOffer.Suspended -> {
                load()
            }
        }
    }

    private fun load() {
        loading?.cancel()
        current.update { state -> state.copy(offer = PaywallOffer.Loading, note = state.note.takeIf { it == PaywallNote.Pending }) }
        loading = viewModelScope.launch {
            val answer = shop.plans()
            trackProducts(answer)
            current.update { state ->
                if (state.offer != PaywallOffer.Loading) return@update state
                val offer = when (answer) {
                    is StoreAnswer.Failed -> {
                        PaywallOffer.Unavailable(answer.error)
                    }

                    is StoreAnswer.Found -> {
                        if (answer.value.isEmpty()) PaywallOffer.Unavailable(StoreError.NOT_ON_SALE) else PaywallOffer.Plans(answer.value)
                    }
                }
                state.copy(offer = offer)
            }
        }
    }

    /** The plans again or, after a purchase, the push service again. */
    fun onRetry() {
        if (current.value.work != null) return
        tap(AnalyticsButton.TRY_AGAIN)
        if (current.value.offer == PaywallOffer.Paid) restore() else load()
    }

    fun onSelect(plan: PushPlan) {
        if (current.value.work != null) return
        tap(AnalyticsButton.ONBOARDING_PUSH_PLAN, mapOf(AnalyticsParameterKey.KIND to plan.kind.analytics))
        current.update { it.copy(selected = plan) }
    }

    fun onBuy() {
        val offer = current.value.chosen?.takeIf { current.value.work == null } ?: return
        val details = mapOf(
            AnalyticsParameterKey.KIND to offer.plan.kind.analytics,
            AnalyticsParameterKey.TRIAL to (offer.trialDays != null).analytics,
        )
        tap(AnalyticsButton.ONBOARDING_PUSH_SUBSCRIBE, details + sourceDetails)
        current.update { it.copy(work = PaywallWork.BUYING, note = null) }
        viewModelScope.launch { onSale(shop.buy(offer), offer.plan.kind) }
    }

    fun onRestore() {
        if (current.value.work != null) return
        tap(AnalyticsButton.ONBOARDING_PUSH_RESTORE)
        restore()
    }

    private fun restore() {
        current.update { it.copy(work = PaywallWork.RESTORING, note = null) }
        viewModelScope.launch { onSale(shop.restore(), RESTORE) }
    }

    /** The code is entered in the Play Store, which then tells of the purchase. */
    fun onRedeem() {
        tap(AnalyticsButton.ONBOARDING_PUSH_REDEEM)
        shop.openCodes()
    }

    fun onManage() {
        tap(AnalyticsButton.PUSH_SUBSCRIPTION_MANAGE)
        shop.openManagement()
    }

    fun onNotNow() {
        if (current.value.work != null) return
        tap(AnalyticsButton.ONBOARDING_PUSH_NOT_NOW)
        current.update { it.copy(end = PushPaywallResult.DECLINED) }
    }

    /** The end was told. The pages may open again on the same model. */
    fun onEnded() = current.update { it.copy(end = null, note = null) }

    private fun onSale(sale: PushSale, kind: String) {
        val note = when (sale) {
            PushSale.Active, PushSale.Unconfirmed, PushSale.Canceled -> null
            PushSale.Pending -> PaywallNote.Pending
            PushSale.Nothing -> PaywallNote.NothingFound
            is PushSale.Failed -> if (kind == RESTORE) PaywallNote.RestoreFailed else PaywallNote.PurchaseFailed(sale.error)
        }
        trackSale(sale, kind)
        if (note != null) trackNote(note, (sale as? PushSale.Failed)?.error ?: StoreError.OTHER)
        current.update { state ->
            state.copy(
                work = null,
                note = note,
                // The state of a suspended one is known: paying again there turns it on.
                offer = if (sale == PushSale.Unconfirmed && state.offer !is PaywallOffer.Suspended) PaywallOffer.Paid else state.offer,
                end = if (sale == PushSale.Active) PushPaywallResult.SUBSCRIBED else state.end,
            )
        }
    }

    private val sourceDetails: Map<String, AnalyticsValue>
        get() = source?.let { mapOf(AnalyticsParameterKey.SOURCE to it.analytics) }.orEmpty()

    private fun tap(button: AnalyticsButton, details: Map<String, AnalyticsValue> = emptyMap()) =
        analytics.track(AnalyticsEvent.buttonTap(button, SCREEN, details))

    private fun trackProducts(answer: StoreAnswer<List<PushPlanOffer>>) {
        val (result, details) = when (answer) {
            is StoreAnswer.Found -> {
                AnalyticsResult.SUCCESS to mapOf(AnalyticsParameterKey.COUNT to answer.value.size.analytics)
            }

            is StoreAnswer.Failed -> {
                AnalyticsResult.FAILURE to mapOf(AnalyticsParameterKey.ERROR_CATEGORY to answer.error.category.value.analytics)
            }
        }
        analytics.track(AnalyticsEvent.action(AnalyticsAction.ONBOARDING_PUSH_PRODUCTS, result, SCREEN, details))
    }

    private fun trackSale(sale: PushSale, kind: String) =
        analytics.track(
            AnalyticsEvent.action(
                AnalyticsAction.ONBOARDING_PUSH_PURCHASE,
                sale.result,
                SCREEN,
                sale.details(kind) + sourceDetails,
            ),
        )

    private fun trackNote(note: PaywallNote, error: StoreError) {
        val reason = when (note) {
            PaywallNote.Pending -> "pending"
            is PaywallNote.PurchaseFailed -> if (note.error == StoreError.NOT_ALLOWED) "not_allowed" else "purchase_failed"
            PaywallNote.NothingFound -> "nothing_to_restore"
            PaywallNote.RestoreFailed -> "restore_failed"
        }
        val details = mapOf(AnalyticsParameterKey.REASON to reason.analytics)
        analytics.track(AnalyticsEvent.errorShown(AnalyticsErrorPresentation.INLINE, error.category, SCREEN, details))
    }

    private companion object {
        val SCREEN = AnalyticsScreen.ONBOARDING_PUSH_PAYWALL
        const val RESTORE = "restore"
    }
}
