package one.zerosixteen.stackconnect.core.billing

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.push.entitlement.PushEntitlements
import one.zerosixteen.stackconnect.core.push.entitlement.PushPlan
import one.zerosixteen.stackconnect.core.push.entitlement.PushReport
import one.zerosixteen.stackconnect.core.push.entitlement.PushReportTrigger
import one.zerosixteen.stackconnect.core.push.entitlement.PushStore
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

/** A plan as the store sells it to this user. */
data class PushPlanOffer(val plan: PushPlan, val product: StoreSubscriptionProduct) {
    val price: String get() = product.price.text
    val trialDays: Int? get() = product.trial?.days

    /** What a yearly price is per month, `null` when its currency is not known here. */
    fun pricePerMonth(locale: Locale = Locale.getDefault()): String? {
        val currency = try {
            Currency.getInstance(product.price.currency)
        } catch (_: IllegalArgumentException) {
            return null
        }
        val format = NumberFormat.getCurrencyInstance(locale).apply { this.currency = currency }
        format.minimumFractionDigits = currency.defaultFractionDigits.coerceAtLeast(0)
        format.maximumFractionDigits = currency.defaultFractionDigits.coerceAtLeast(0)
        return format.format(product.price.micros / MONTHS / MICROS)
    }

    companion object {
        private const val MONTHS = 12.0
        private const val MICROS = 1_000_000.0
        private const val PERCENT = 100

        /** How much less a year costs than twelve months, in whole percents. `null` below 1. */
        fun savedPercent(offers: List<PushPlanOffer>): Int? {
            val monthly = offers.find { it.plan == PushPlan.MONTHLY }?.product?.price ?: return null
            val yearly = offers.find { it.plan == PushPlan.YEARLY }?.product?.price ?: return null
            if (monthly.currency != yearly.currency || monthly.micros <= 0) return null
            return ((1 - yearly.micros / (monthly.micros * MONTHS)) * PERCENT).toInt().takeIf { it >= 1 }
        }
    }
}

sealed interface PushSale {
    /** Paid for, and the push service gives access. */
    data object Active : PushSale

    /** Paid for, and the push service does not say yes yet. It is told again: see [BillingStartup]. */
    data object Unconfirmed : PushSale

    /** Waits for the payment. */
    data object Pending : PushSale

    data object Canceled : PushSale

    /** Restore: the account of the store owns none. */
    data object Nothing : PushSale

    data class Failed(val error: StoreError) : PushSale
}

/**
 * Sells StackConnect Push. A purchase is only told to the push service, which asks the store about it, acknowledges it and
 * says whether it gives access: the app does neither.
 */
class PushShop(
    private val store: Store,
    private val owned: PushStore,
    private val entitlements: PushEntitlements,
    /** What was bought is reported even when the screen is gone. */
    private val scope: CoroutineScope,
) {
    private val log = StackLog.tag("PushShop")

    /** A purchase waits for its payment, also one from an earlier visit. */
    val isPending: Flow<Boolean> = owned.isPending

    /** The yearly plan first. An empty list: nothing is on sale. */
    suspend fun plans(): StoreAnswer<List<PushPlanOffer>> =
        when (val answer = store.subscriptions(PLANS.map { it.productId })) {
            is StoreAnswer.Failed -> answer

            is StoreAnswer.Found -> StoreAnswer.Found(
                PLANS.mapNotNull { plan -> answer.value.find { it.id == plan.productId }?.let { PushPlanOffer(plan, it) } },
            )
        }

    /** With the free trial when the store offers one to this user. */
    suspend fun buy(offer: PushPlanOffer): PushSale = place(offer, offer.product.trial?.offerToken ?: offer.product.offerToken, null)

    /**
     * Moves the subscription to the other plan. Monthly to yearly is paid now, and what is left of the month is added. Yearly to
     * monthly is paid when the year is over. Never with a trial: the user has had the product already.
     */
    suspend fun change(offer: PushPlanOffer): PushSale {
        val current = owned.subscriptions()?.firstOrNull() ?: return PushSale.Nothing
        if (current.plan == offer.plan) return PushSale.Failed(StoreError.ALREADY_OWNED)
        val mode = if (offer.plan == PushPlan.YEARLY) StoreReplacementMode.CHARGE_NOW else StoreReplacementMode.CHARGE_AT_RENEWAL
        return place(offer, offer.product.offerToken, StoreReplacement(current.plan.productId, current.purchase.purchaseToken, mode))
    }

    private suspend fun place(offer: PushPlanOffer, offerToken: String, replaces: StoreReplacement?): PushSale = scope
        .async {
            val order = StoreOrder(StoreProductKind.SUBSCRIPTION, offer.plan.productId, offerToken, entitlements.accountId(), replaces)
            when (val outcome = store.buy(order)) {
                is StoreOutcome.Bought -> {
                    confirm()
                }

                StoreOutcome.Pending -> {
                    // Reads that a purchase waits, for the screens that say so.
                    val _ = owned.subscriptions()
                    PushSale.Pending
                }

                StoreOutcome.Canceled -> {
                    PushSale.Canceled
                }

                // Bought before, on this or on another device: the push service has to hear of it.
                is StoreOutcome.Failed -> {
                    if (outcome.error == StoreError.ALREADY_OWNED) restoreNow() else PushSale.Failed(outcome.error)
                }
            }.also { log.i { "Purchase of ${offer.plan} ended: ${it::class.simpleName}" } }
        }.await()

    /** What the store says the user owns is told to the push service again. */
    suspend fun restore(): PushSale = scope.async { restoreNow() }.await()

    private suspend fun restoreNow(): PushSale {
        val purchases = owned.subscriptions()
        return when {
            purchases == null -> PushSale.Failed(StoreError.NETWORK)
            purchases.isEmpty() -> PushSale.Nothing
            else -> confirm()
        }
    }

    private suspend fun confirm(): PushSale {
        val report = entitlements.report(PushReportTrigger.STORE)
        return if (report is PushReport.Reported && report.canPush) PushSale.Active else PushSale.Unconfirmed
    }

    fun openManagement() = owned.openManagement()

    fun openCodes() = store.openCodes()

    private companion object {
        val PLANS = listOf(PushPlan.YEARLY, PushPlan.MONTHLY)
    }
}
