package one.zerosixteen.stackconnect.core.billing

import android.app.Activity
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClient.ProductType
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingFlowParams.ProductDetailsParams
import com.android.billingclient.api.BillingFlowParams.ProductDetailsParams.SubscriptionProductReplacementParams
import com.android.billingclient.api.BillingFlowParams.ProductDetailsParams.SubscriptionProductReplacementParams.ReplacementMode
import com.android.billingclient.api.BillingFlowParams.SubscriptionUpdateParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import one.zerosixteen.stackconnect.core.common.AppDispatchers
import one.zerosixteen.stackconnect.core.common.StackLog
import java.util.concurrent.atomic.AtomicReference
import kotlin.time.Duration.Companion.seconds

/** What Google Play needs from the app. */
interface PlayScreen {
    /** The one in front: the purchase sheet opens over it. */
    val activity: Activity?

    /** The sheet takes the app off the screen: buying is not leaving it. */
    fun onSheetOpened()

    fun onSheetClosed()

    fun open(url: String)
}

/**
 * Google Play. One client for the process, connected with the first call and kept: Google Play tells it of purchases made
 * elsewhere.
 *
 * It never acknowledges a subscription: the push service does, once it has checked it.
 *
 * @param client makes the client with the listener for what is bought
 */
class PlayStore(
    private val screen: PlayScreen,
    private val packageName: String,
    private val dispatchers: AppDispatchers,
    client: (PurchasesUpdatedListener) -> BillingClient,
) : Store {
    private class Sale(val productIds: Set<String>, val outcome: CompletableDeferred<StoreOutcome> = CompletableDeferred())

    private val log = StackLog.tag("PlayStore")
    private val told = MutableSharedFlow<List<StorePurchase>>(extraBufferCapacity = 16, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    private val sale = AtomicReference<Sale?>()
    private val connecting = Mutex()
    private val selling = Mutex()
    private val client: BillingClient by lazy { client(PurchasesUpdatedListener(::onPurchases)) }

    override val updates: Flow<List<StorePurchase>> = told.asSharedFlow()

    override suspend fun subscriptions(ids: List<String>): StoreAnswer<List<StoreSubscriptionProduct>> =
        details(ids, ProductType.SUBS).map { found -> found.mapNotNull { it.toSubscription() } }

    override suspend fun oneTimeProducts(ids: List<String>): StoreAnswer<List<StoreOneTimeProduct>> =
        details(ids, ProductType.INAPP).map { found -> found.mapNotNull { it.toOneTime() } }

    override suspend fun purchases(kind: StoreProductKind): StoreAnswer<List<StorePurchase>> {
        connect()?.let { return StoreAnswer.Failed(it) }
        val params = QueryPurchasesParams.newBuilder().setProductType(kind.type)
        if (kind == StoreProductKind.SUBSCRIPTION) params.includeSuspendedSubscriptions(true)
        val answer = CompletableDeferred<StoreAnswer<List<StorePurchase>>>()
        client.queryPurchasesAsync(params.build()) { result, purchases ->
            answer.complete(result.answer("purchases") { purchases.map { it.toStorePurchase() } })
        }
        return answer.await()
    }

    override suspend fun buy(order: StoreOrder): StoreOutcome = selling.withLock {
        // Asked again: details that are old make the sheet fail.
        val product = when (val answer = details(listOf(order.productId), order.kind.type)) {
            is StoreAnswer.Failed -> return StoreOutcome.Failed(answer.error)
            is StoreAnswer.Found -> answer.value.firstOrNull() ?: return StoreOutcome.Failed(StoreError.NOT_ON_SALE)
        }
        val current = Sale(setOfNotNull(order.productId, order.replaces?.productId))
        sale.set(current)
        try {
            withContext(dispatchers.main) {
                val activity = screen.activity ?: return@withContext StoreOutcome.Failed(StoreError.OTHER)
                screen.onSheetOpened()
                val result = client.launchBillingFlow(activity, order.params(product))
                if (result.responseCode == BillingResponseCode.OK) null else result.outcome(null)
            } ?: current.outcome.await()
        } finally {
            // Nobody waits any more: what still comes goes to [updates].
            sale.compareAndSet(current, null)
            screen.onSheetClosed()
        }
    }

    override suspend fun consume(purchase: StorePurchase): Boolean {
        if (connect() != null) return false
        val answer = CompletableDeferred<Boolean>()
        client.consumeAsync(ConsumeParams.newBuilder().setPurchaseToken(purchase.token).build()) { result, _ ->
            if (result.responseCode != BillingResponseCode.OK) log.w { "Not consumed: ${result.responseCode}" }
            // Another answer of the same purchase was first.
            answer.complete(result.responseCode in setOf(BillingResponseCode.OK, BillingResponseCode.ITEM_NOT_OWNED))
        }
        return answer.await()
    }

    override fun openSubscriptions(productId: String?) =
        screen.open(if (productId == null) SUBSCRIPTIONS else "$SUBSCRIPTIONS?sku=$productId&package=$packageName")

    override fun openCodes() = screen.open(CODES)

    private fun onPurchases(result: BillingResult, purchases: List<Purchase>?) {
        val found = purchases.orEmpty().map { it.toStorePurchase() }
        val current = sale.get()
        val isAnswer =
            current != null && (found.isEmpty() || found.any { purchase -> purchase.productIds.any { it in current.productIds } })
        if (isAnswer && current.outcome.complete(result.outcome(found))) return
        if (found.isNotEmpty()) told.tryEmit(found)
    }

    private suspend fun details(ids: List<String>, type: String): StoreAnswer<List<ProductDetails>> {
        connect()?.let { return StoreAnswer.Failed(it) }
        val products = ids.map {
            QueryProductDetailsParams.Product
                .newBuilder()
                .setProductId(it)
                .setProductType(type)
                .build()
        }
        val answer = CompletableDeferred<StoreAnswer<List<ProductDetails>>>()
        client.queryProductDetailsAsync(QueryProductDetailsParams.newBuilder().setProductList(products).build()) { result, found ->
            found.unfetchedProductList.forEach { log.w { "Not for sale: ${it.productId} (${it.statusCode})" } }
            answer.complete(
                result.answer("products") { ids.mapNotNull { id -> found.productDetailsList.find { it.productId == id } } },
            )
        }
        return answer.await()
    }

    /** What stands in the way, `null` once connected. */
    private suspend fun connect(): StoreError? = connecting.withLock {
        // Asked again when the connection was lost: the library would do it too, but its answer does not say what is wrong.
        // Not `isReady`: with the automatic reconnection it is always true.
        if (client.connectionState == BillingClient.ConnectionState.CONNECTED) return null
        val setup = CompletableDeferred<BillingResult>()
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                setup.complete(result)
            }

            /** The library connects again with the next call. */
            override fun onBillingServiceDisconnected() = Unit
        })
        val result = withTimeoutOrNull(MAX_WAIT) { setup.await() } ?: return StoreError.NETWORK
        // DEVELOPER_ERROR: the library is at it already, and the call waits for that.
        if (result.responseCode in setOf(BillingResponseCode.OK, BillingResponseCode.DEVELOPER_ERROR)) return null
        log.w { "Not connected: ${result.responseCode}" }
        result.responseCode.toStoreError()
    }

    private inline fun <T> BillingResult.answer(what: String, value: () -> T): StoreAnswer<T> {
        if (responseCode == BillingResponseCode.OK) return StoreAnswer.Found(value())
        log.w { "No $what: $responseCode" }
        return StoreAnswer.Failed(responseCode.toStoreError())
    }

    private fun StoreOrder.params(product: ProductDetails): BillingFlowParams {
        val item = ProductDetailsParams.newBuilder().setProductDetails(product)
        offerToken?.let(item::setOfferToken)
        val flow = BillingFlowParams.newBuilder()
        accountId?.let(flow::setObfuscatedAccountId)
        replaces?.let { old ->
            item.setSubscriptionProductReplacementParams(
                SubscriptionProductReplacementParams
                    .newBuilder()
                    .setOldProductId(old.productId)
                    .setReplacementMode(old.mode.value)
                    .build(),
            )
            flow.setSubscriptionUpdateParams(SubscriptionUpdateParams.newBuilder().setOldPurchaseToken(old.token).build())
        }
        return flow.setProductDetailsParamsList(listOf(item.build())).build()
    }

    private companion object {
        const val SUBSCRIPTIONS = "https://play.google.com/store/account/subscriptions"
        const val CODES = "https://play.google.com/redeem"
        val MAX_WAIT = 15.seconds

        val StoreProductKind.type: String get() = if (this == StoreProductKind.SUBSCRIPTION) ProductType.SUBS else ProductType.INAPP

        val StoreReplacementMode.value: Int
            get() = when (this) {
                StoreReplacementMode.CHARGE_NOW -> ReplacementMode.CHARGE_FULL_PRICE
                StoreReplacementMode.CHARGE_AT_RENEWAL -> ReplacementMode.WITHOUT_PRORATION
            }
    }
}

private inline fun <T, R> StoreAnswer<T>.map(change: (T) -> R): StoreAnswer<R> = when (this) {
    is StoreAnswer.Found -> StoreAnswer.Found(change(value))
    is StoreAnswer.Failed -> this
}
