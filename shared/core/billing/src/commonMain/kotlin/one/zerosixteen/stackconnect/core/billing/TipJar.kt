package one.zerosixteen.stackconnect.core.billing

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsResult
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.preferences.get

/** The cheapest first. The ids are the ones of iOS in lowercase, as Google Play wants them. */
enum class Tip(val productId: String, val emoji: String) {
    COFFEE("zerosixteen.stackconnect.tip.coffee", "☕"),
    SNACK("zerosixteen.stackconnect.tip.snack", "🥪"),
    LUNCH("zerosixteen.stackconnect.tip.lunch", "🍝"),
    ;

    companion object {
        fun of(productId: String): Tip? = entries.find { it.productId == productId }
    }
}

data class TipOffer(val tip: Tip, val product: StoreOneTimeProduct)

/** One-time tips. They unlock nothing. */
class TipJar(
    private val store: Store,
    private val preferences: PreferenceStore,
    private val flags: FeatureFlags,
    private val analytics: AnalyticsTracker,
    private val scope: CoroutineScope,
    /** `false` in a copy of the app that Google Play did not install: it can sell nothing there. */
    private val isSold: Boolean = true,
) {
    private val log = StackLog.tag("TipJar")
    private val settling = Mutex()
    private val pending = MutableStateFlow(false)

    /** The one switch: while it is off nothing in the app asks for a tip or takes one. */
    val isOpen: Flow<Boolean> = flags.changes.map { isSold && it.isEnabled(FeatureFlag.TIP_JAR) }.distinctUntilChanged()

    val isOpenNow: Boolean get() = isSold && flags.isEnabled(FeatureFlag.TIP_JAR)

    /** A tip waits for its payment. */
    val isPending: StateFlow<Boolean> = pending.asStateFlow()

    val hasTipped: Flow<Boolean> = preferences.observe(PreferenceKeys.tipJarHasTipped)

    /** An empty list: nothing is on sale. */
    suspend fun tips(): StoreAnswer<List<TipOffer>> {
        if (!isOpenNow) return StoreAnswer.Found(emptyList())
        return when (val answer = store.oneTimeProducts(Tip.entries.map { it.productId })) {
            is StoreAnswer.Failed -> answer

            is StoreAnswer.Found -> StoreAnswer.Found(
                answer.value
                    .mapNotNull { product ->
                        Tip.of(product.id)?.let { TipOffer(it, product) }
                    }.sortedBy { it.product.price.micros },
            )
        }
    }

    suspend fun buy(offer: TipOffer): StoreOutcome = scope
        .async {
            pending.value = false
            val order = StoreOrder(StoreProductKind.ONE_TIME, offer.tip.productId, offer.product.offerToken)
            val outcome = store.buy(order)
            when (outcome) {
                is StoreOutcome.Bought -> outcome.purchases.forEach { settle(it, isLate = false) }

                StoreOutcome.Pending -> pending.value = true

                // An earlier one was never consumed: now it is, and the next try works.
                is StoreOutcome.Failed -> if (outcome.error == StoreError.ALREADY_OWNED) recheck()

                StoreOutcome.Canceled -> Unit
            }
            log.i { "Purchase of ${offer.tip} ended: ${outcome::class.simpleName}" }
            outcome
        }.await()

    /** The store told of [purchases]. */
    internal suspend fun onUpdate(purchases: List<StorePurchase>) {
        val tips = purchases.filter { it.isTip }
        if (tips.any { it.isPending }) pending.value = true
        val paid = tips.filter { !it.isPending }
        if (paid.isNotEmpty()) pending.value = false
        paid.forEach { settle(it, isLate = true) }
    }

    /** Finishes what was paid for while no screen waited for it. Also with the switch off: Google Play refunds it otherwise. */
    internal suspend fun recheck() {
        val tips = store.purchases(StoreProductKind.ONE_TIME).orNull()?.filter { it.isTip } ?: return
        pending.value = tips.any { it.isPending }
        tips.filter { !it.isPending }.forEach { settle(it, isLate = true) }
    }

    /** Counts it once, then consumes it. A consumption that fails is tried again when the app comes back. */
    private suspend fun settle(purchase: StorePurchase, isLate: Boolean) = settling.withLock {
        val id = purchase.receipt
        val counted = preferences.get(PreferenceKeys.tipJarReportedTransactionIds)
        if (id.isEmpty() || id !in counted) {
            preferences.set(PreferenceKeys.tipJarHasTipped, true)
            if (id.isNotEmpty()) {
                preferences.set(
                    PreferenceKeys.tipJarReportedTransactionIds,
                    (counted + id).toList().takeLast(MAX_REMEMBERED).toSet(),
                )
            }
            if (isLate) trackLate(purchase)
        }
        if (!store.consume(purchase)) log.w { "A tip could not be consumed" }
    }

    private fun trackLate(purchase: StorePurchase) = analytics.track(
        AnalyticsEvent.action(
            AnalyticsAction.PURCHASE_TIP,
            AnalyticsResult.SUCCESS,
            screen = null,
            details = mapOf(
                AnalyticsParameterKey.PRODUCT_ID to purchase.productIds.first().analytics,
                AnalyticsParameterKey.TRIGGER to "background".analytics,
            ),
        ),
    )

    private val StorePurchase.isTip: Boolean get() = productIds.any { Tip.of(it) != null }

    private companion object {
        const val MAX_REMEMBERED = 50
    }
}
