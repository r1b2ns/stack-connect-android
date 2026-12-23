package one.zerosixteen.stackconnect.core.billing

import android.app.Activity
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.AcknowledgePurchaseResponseListener
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.ConsumeResponseListener
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.ProductDetailsResponseListener
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesResponseListener
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryProductDetailsResult
import com.android.billingclient.api.QueryPurchasesParams
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.push.entitlement.PushPlan
import one.zerosixteen.stackconnect.core.testing.testDispatchers
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Stands for Google Play. */
private class PlayClient(private val calls: MutableList<String>) : ClientBase() {
    var setup = BillingResponseCode.OK
    var products: List<ProductDetails> = emptyList()
    var purchases: List<Purchase> = emptyList()
    var launch = BillingResponseCode.OK
    var isConnected = false

    /** As the real one with the automatic reconnection. */
    override fun isReady() = true

    override fun getConnectionState() =
        if (isConnected) BillingClient.ConnectionState.CONNECTED else BillingClient.ConnectionState.DISCONNECTED

    override fun startConnection(listener: BillingClientStateListener) {
        calls += "connect"
        isConnected = setup == BillingResponseCode.OK
        listener.onBillingSetupFinished(result(setup))
    }

    override fun queryProductDetailsAsync(params: QueryProductDetailsParams, listener: ProductDetailsResponseListener) =
        listener.onProductDetailsResponse(result(BillingResponseCode.OK), QueryProductDetailsResult.create(products, emptyList()))

    override fun queryPurchasesAsync(params: QueryPurchasesParams, listener: PurchasesResponseListener) =
        listener.onQueryPurchasesResponse(result(BillingResponseCode.OK), purchases)

    override fun launchBillingFlow(activity: Activity, params: BillingFlowParams): BillingResult {
        calls += "sheet"
        return result(launch)
    }

    override fun consumeAsync(params: ConsumeParams, listener: ConsumeResponseListener) {
        calls += "consume"
        listener.onConsumeResponse(result(BillingResponseCode.OK), params.purchaseToken)
    }

    override fun acknowledgePurchase(params: AcknowledgePurchaseParams, listener: AcknowledgePurchaseResponseListener) {
        calls += "acknowledge"
    }
}

private fun result(code: Int): BillingResult = BillingResult.newBuilder().setResponseCode(code).build()

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PlayStoreTest {
    private val calls = mutableListOf<String>()
    private lateinit var listener: PurchasesUpdatedListener
    private val opened = mutableListOf<String>()
    private val screen = object : PlayScreen {
        override val activity: Activity? = Robolectric.buildActivity(Activity::class.java).setup().get()

        override fun onSheetOpened() = Unit

        override fun onSheetClosed() {
            calls += "closed"
        }

        override fun open(url: String) {
            opened += url
        }
    }
    private val client = PlayClient(calls)
    private val store = PlayStore(screen, "one.example", testDispatchers(UnconfinedTestDispatcher())) {
        listener = it
        client
    }
    private val yearly = PushPlan.YEARLY.productId
    private val order = StoreOrder(StoreProductKind.SUBSCRIPTION, yearly, "base", "owner")

    @Test
    fun theSubscriptionHasThePriceAndTheTrialOfGooglePlay() = runTest {
        client.products = listOf(subscription(yearly, BASE, TRIAL))
        val product = store.subscriptions(listOf("other", yearly)).orNull()?.single()

        assertEquals(StorePrice("€9,99", 9_990_000, "EUR"), product?.price)
        assertEquals("base", product?.offerToken)
        assertEquals(StoreTrial(14, "trial"), product?.trial)

        client.products = listOf(subscription(yearly, BASE))
        assertNull(
            store
                .subscriptions(listOf(yearly))
                .orNull()
                ?.single()
                ?.trial,
        )
    }

    @Test
    fun theConnectionIsMadeOnceAndAgainAfterAFailure() = runTest {
        client.setup = BillingResponseCode.BILLING_UNAVAILABLE
        assertEquals(StoreAnswer.Failed(StoreError.NOT_ALLOWED), store.subscriptions(listOf(yearly)))
        client.setup = BillingResponseCode.OK
        assertEquals(emptyList(), store.subscriptions(listOf(yearly)).orNull())
        assertEquals(emptyList(), store.purchases(StoreProductKind.SUBSCRIPTION).orNull())
        assertEquals(listOf("connect", "connect"), calls)
    }

    @Test
    fun aLostConnectionSaysWhatIsWrong() = runTest {
        val _ = store.purchases(StoreProductKind.SUBSCRIPTION)
        client.isConnected = false
        client.setup = BillingResponseCode.BILLING_UNAVAILABLE
        assertEquals(StoreAnswer.Failed(StoreError.NOT_ALLOWED), store.purchases(StoreProductKind.SUBSCRIPTION))
        // The library connects at the same moment.
        client.setup = BillingResponseCode.DEVELOPER_ERROR
        assertEquals(emptyList(), store.purchases(StoreProductKind.SUBSCRIPTION).orNull())
    }

    @Test
    fun everyEndOfTheSheet() = runTest {
        client.products = listOf(subscription(yearly, BASE))

        suspend fun ending(code: Int, vararg purchases: Purchase): StoreOutcome {
            val sale = async(UnconfinedTestDispatcher(testScheduler)) { store.buy(order) }
            assertFalse(sale.isCompleted)
            listener.onPurchasesUpdated(result(code), purchases.toList().takeIf { it.isNotEmpty() })
            return sale.await()
        }

        val bought = ending(BillingResponseCode.OK, purchase(yearly, state = PAID)) as StoreOutcome.Bought
        assertEquals("token", bought.purchases.single().token)
        assertTrue(bought.purchases.single().willRenew)
        assertEquals(StoreOutcome.Pending, ending(BillingResponseCode.OK, purchase(yearly, state = PENDING)))
        assertEquals(StoreOutcome.Canceled, ending(BillingResponseCode.USER_CANCELED))
        assertEquals(StoreOutcome.Failed(StoreError.ALREADY_OWNED), ending(BillingResponseCode.ITEM_ALREADY_OWNED))
        assertEquals(StoreOutcome.Failed(StoreError.NETWORK), ending(BillingResponseCode.NETWORK_ERROR))
        assertFalse("acknowledge" in calls)
        assertEquals(5, calls.count { it == "closed" })
    }

    @Test
    fun aSheetThatDoesNotOpenAndAProductThatIsNotThere() = runTest {
        assertEquals(StoreOutcome.Failed(StoreError.NOT_ON_SALE), store.buy(order))
        client.products = listOf(subscription(yearly, BASE))
        client.launch = BillingResponseCode.ITEM_UNAVAILABLE
        assertEquals(StoreOutcome.Failed(StoreError.NOT_ON_SALE), store.buy(order))
    }

    @Test
    fun aPurchaseNobodyWaitsForIsAnUpdate() = runTest {
        val update = async(UnconfinedTestDispatcher(testScheduler)) { store.updates.first() }
        val _ = store.purchases(StoreProductKind.SUBSCRIPTION)
        client.products = listOf(subscription(yearly, BASE))
        val sale = async(UnconfinedTestDispatcher(testScheduler)) { store.buy(order) }
        // Somebody pays for a tip in the meantime.
        listener.onPurchasesUpdated(result(BillingResponseCode.OK), listOf(purchase(Tip.COFFEE.productId, PAID)))

        assertEquals(listOf(Tip.COFFEE.productId), update.await().single().productIds)
        assertFalse(sale.isCompleted)
        listener.onPurchasesUpdated(result(BillingResponseCode.USER_CANCELED), null)
        assertEquals(StoreOutcome.Canceled, sale.await())
    }

    @Test
    fun thePagesOfGooglePlay() {
        store.openSubscriptions(yearly)
        store.openSubscriptions(null)
        assertEquals("https://play.google.com/store/account/subscriptions?sku=$yearly&package=one.example", opened[0])
        assertEquals("https://play.google.com/store/account/subscriptions", opened[1])
    }

    @Test
    fun onlyWholeDaysAreATrial() {
        assertEquals(14, daysOf("P2W"))
        assertEquals(14, daysOf("P14D"))
        assertEquals(10, daysOf("P1W3D"))
        assertNull(daysOf("P1M"))
        assertNull(daysOf("P"))
    }

    private companion object {
        const val PAID = 0
        const val PENDING = 4
        const val PRICE =
            """{"priceAmountMicros":9990000,"priceCurrencyCode":"EUR","formattedPrice":"€9,99",""" +
                """"billingPeriod":"P1Y","recurrenceMode":1}"""
        const val FREE =
            """{"priceAmountMicros":0,"priceCurrencyCode":"EUR","formattedPrice":"Free",""" +
                """"billingPeriod":"P2W","recurrenceMode":2,"billingCycleCount":1}"""
        const val BASE = """{"offerIdToken":"base","basePlanId":"yearly","pricingPhases":[$PRICE],"offerTags":[]}"""
        const val TRIAL =
            """{"offerIdToken":"trial","basePlanId":"yearly","offerId":"free",""" +
                """"pricingPhases":[$FREE,$PRICE],"offerTags":[]}"""

        /** Google Play answers in this form; the library has no other way to make one. */
        fun subscription(id: String, vararg offers: String): ProductDetails = ProductDetails::class.java
            .getDeclaredConstructor(String::class.java)
            .apply { isAccessible = true }
            .newInstance(
                """{"productId":"$id","type":"subs","title":"Push","name":"Push","description":"",
                "skuDetailsToken":"t","subscriptionOfferDetails":[${offers.joinToString()}]}""",
            )

        fun purchase(id: String, state: Int) = Purchase(
            """{"orderId":"order","packageName":"one.example","productId":"$id","purchaseTime":1,"purchaseState":$state,
            "purchaseToken":"token","autoRenewing":true}""",
            "",
        )
    }
}
