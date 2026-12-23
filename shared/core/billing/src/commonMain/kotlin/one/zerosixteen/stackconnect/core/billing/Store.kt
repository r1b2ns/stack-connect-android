package one.zerosixteen.stackconnect.core.billing

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * What the app needs from the store of the platform. Google Play on Android, [NoStore] on the desktop, an invented one in the
 * demo. Nothing here throws, and nothing here decides whether a purchase counts.
 */
interface Store {
    /**
     * Purchases the store tells of on its own: a pending one was paid, or it was bought outside of the app. The answer to
     * [buy] does not come here.
     */
    val updates: Flow<List<StorePurchase>>

    /** What of [ids] is on sale, in the order of [ids]. An empty list: nothing is. */
    suspend fun subscriptions(ids: List<String>): StoreAnswer<List<StoreSubscriptionProduct>>

    suspend fun oneTimeProducts(ids: List<String>): StoreAnswer<List<StoreOneTimeProduct>>

    /** What the account of the store owns, pending and suspended purchases included. */
    suspend fun purchases(kind: StoreProductKind): StoreAnswer<List<StorePurchase>>

    /** Shows the purchase sheet of the store and waits until the user left it. */
    suspend fun buy(order: StoreOrder): StoreOutcome

    /** Tells the store that a one-time purchase was delivered, so that it can be bought again. */
    suspend fun consume(purchase: StorePurchase): Boolean

    /** @param productId the subscription to show, `null` for the list of all */
    fun openSubscriptions(productId: String?)

    /** Where a code of the store is entered. */
    fun openCodes()
}

enum class StoreProductKind { SUBSCRIPTION, ONE_TIME }

sealed interface StoreAnswer<out T> {
    data class Found<T>(val value: T) : StoreAnswer<T>

    data class Failed(val error: StoreError) : StoreAnswer<Nothing>
}

fun <T> StoreAnswer<T>.orNull(): T? = (this as? StoreAnswer.Found)?.value

enum class StoreError {
    /** It is not on sale here, or was never set up. */
    NOT_ON_SALE,

    /** No store, an old one, no account, or purchases are blocked on this device. */
    NOT_ALLOWED,
    NETWORK,
    ALREADY_OWNED,
    OTHER,
}

/** @param text as the store writes it, in the currency of the user */
data class StorePrice(val text: String, val micros: Long, val currency: String)

/**
 * A subscription with its plain price and, only when the store offers it to this user, its free trial.
 *
 * @param offerToken what the store wants to know the plain price by
 */
data class StoreSubscriptionProduct(
    val id: String,
    val price: StorePrice,
    val offerToken: String,
    val trial: StoreTrial? = null,
)

data class StoreTrial(val days: Int, val offerToken: String)

data class StoreOneTimeProduct(
    val id: String,
    val name: String,
    val description: String,
    val price: StorePrice,
    val offerToken: String?,
)

/** `toString` hides the token. */
class StorePurchase(
    val productIds: List<String>,
    val token: String,
    val isPending: Boolean = false,
    /** A subscription without access: on hold or paused. */
    val isSuspended: Boolean = false,
    val willRenew: Boolean = true,
    /** The same for each delivery of one purchase, and no secret. */
    val receipt: String = "",
) {
    override fun toString(): String = "StorePurchase($productIds, isPending=$isPending, isSuspended=$isSuspended)"
}

/** @param replaces the subscription that ends with this purchase */
data class StoreOrder(
    val kind: StoreProductKind,
    val productId: String,
    val offerToken: String?,
    /** An opaque id of the buyer for the store: at most 64 characters and nothing personal. */
    val accountId: String? = null,
    val replaces: StoreReplacement? = null,
) {
    override fun toString(): String = "StoreOrder($productId, replaces=${replaces?.productId})"
}

class StoreReplacement(val productId: String, val token: String, val mode: StoreReplacementMode)

enum class StoreReplacementMode {
    /** Pay the new plan now; what is left of the old one is added to it. */
    CHARGE_NOW,

    /** Pay the new plan when the time that was paid for is over. */
    CHARGE_AT_RENEWAL,
}

sealed interface StoreOutcome {
    data class Bought(val purchases: List<StorePurchase>) : StoreOutcome

    /** Waits for a payment or for somebody who allows it. */
    data object Pending : StoreOutcome

    data object Canceled : StoreOutcome

    data class Failed(val error: StoreError) : StoreOutcome
}

/** A platform without a store. */
object NoStore : Store {
    private val unavailable = StoreAnswer.Failed(StoreError.NOT_ALLOWED)

    override val updates: Flow<List<StorePurchase>> = emptyFlow()

    override suspend fun subscriptions(ids: List<String>) = unavailable

    override suspend fun oneTimeProducts(ids: List<String>) = unavailable

    override suspend fun purchases(kind: StoreProductKind) = unavailable

    override suspend fun buy(order: StoreOrder) = StoreOutcome.Failed(StoreError.NOT_ALLOWED)

    override suspend fun consume(purchase: StorePurchase): Boolean = false

    override fun openSubscriptions(productId: String?) = Unit

    override fun openCodes() = Unit
}
