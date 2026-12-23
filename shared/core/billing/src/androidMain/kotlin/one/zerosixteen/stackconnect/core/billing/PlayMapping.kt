package one.zerosixteen.stackconnect.core.billing

import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase

@Suppress("DEPRECATION")
internal fun Int.toStoreError(): StoreError = when (this) {
    BillingResponseCode.ITEM_UNAVAILABLE -> StoreError.NOT_ON_SALE

    BillingResponseCode.BILLING_UNAVAILABLE,
    BillingResponseCode.FEATURE_NOT_SUPPORTED,
    -> StoreError.NOT_ALLOWED

    BillingResponseCode.SERVICE_UNAVAILABLE,
    BillingResponseCode.SERVICE_DISCONNECTED,
    BillingResponseCode.NETWORK_ERROR,
    BillingResponseCode.SERVICE_TIMEOUT,
    -> StoreError.NETWORK

    BillingResponseCode.ITEM_ALREADY_OWNED -> StoreError.ALREADY_OWNED

    else -> StoreError.OTHER
}

/** @param purchases `null` when the sheet did not open */
internal fun BillingResult.outcome(purchases: List<StorePurchase>?): StoreOutcome = when (responseCode) {
    BillingResponseCode.OK -> {
        val paid = purchases.orEmpty().filter { !it.isPending }
        when {
            paid.isNotEmpty() -> StoreOutcome.Bought(paid)
            purchases.isNullOrEmpty() -> StoreOutcome.Failed(StoreError.OTHER)
            else -> StoreOutcome.Pending
        }
    }

    BillingResponseCode.USER_CANCELED -> {
        StoreOutcome.Canceled
    }

    else -> {
        StoreOutcome.Failed(responseCode.toStoreError())
    }
}

internal fun Purchase.toStorePurchase() = StorePurchase(
    productIds = productsList.map { it.productId },
    token = purchaseToken,
    // Only this state is paid for. An unspecified one waits too.
    isPending = purchaseState != Purchase.PurchaseState.PURCHASED,
    isSuspended = isSuspended,
    willRenew = productsList.any { it.isAutoRenewing == true },
    receipt = orderId ?: purchaseTime.toString(),
)

/**
 * The base plan and, when Google Play lists one, the offer that starts with a free time in whole days. Google Play lists only
 * the offers this user can have. `null` without a plan that renews.
 */
internal fun ProductDetails.toSubscription(): StoreSubscriptionProduct? {
    val offers = subscriptionOfferDetails.orEmpty()
    val base = offers.find { it.offerId == null } ?: return null
    val price = base.pricingPhases.pricingPhaseList.lastOrNull() ?: return null
    val trial = offers.filter { it.basePlanId == base.basePlanId && it.offerId != null }.firstNotNullOfOrNull { offer ->
        val phases = offer.pricingPhases.pricingPhaseList
        val first = phases.firstOrNull()?.takeIf { it.priceAmountMicros == 0L } ?: return@firstNotNullOfOrNull null
        // A second phase at a lower price would need words of its own.
        if (phases.drop(1).any { it.priceAmountMicros != price.priceAmountMicros }) return@firstNotNullOfOrNull null
        daysOf(first.billingPeriod)?.let { StoreTrial(it * first.billingCycleCount.coerceAtLeast(1), offer.offerToken) }
    }
    return StoreSubscriptionProduct(
        productId,
        StorePrice(price.formattedPrice, price.priceAmountMicros, price.priceCurrencyCode),
        base.offerToken,
        trial,
    )
}

internal fun ProductDetails.toOneTime(): StoreOneTimeProduct? {
    val offer = oneTimePurchaseOfferDetailsList?.firstOrNull() ?: oneTimePurchaseOfferDetails ?: return null
    return StoreOneTimeProduct(
        productId,
        name,
        description,
        StorePrice(offer.formattedPrice, offer.priceAmountMicros, offer.priceCurrencyCode),
        offer.offerToken,
    )
}

/** `P2W` and `P14D` are 14. A month has no number of days: `null`. */
internal fun daysOf(period: String): Int? {
    val (weeks, days) = PERIOD.matchEntire(period)?.destructured ?: return null
    return ((weeks.toIntOrNull() ?: 0) * DAYS_OF_A_WEEK + (days.toIntOrNull() ?: 0)).takeIf { it > 0 }
}

private val PERIOD = Regex("P(?:(\\d+)W)?(?:(\\d+)D)?")
private const val DAYS_OF_A_WEEK = 7
