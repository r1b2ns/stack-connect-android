package one.zerosixteen.stackconnect.core.billing

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.push.entitlement.PushPlan
import one.zerosixteen.stackconnect.core.push.entitlement.PushReport
import one.zerosixteen.stackconnect.core.push.relay.RelayError
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PushShopTest {
    private val calls = mutableListOf<String>()
    private val store = ScriptedStore(calls)
    private val entitlements = ScriptedEntitlements(calls)
    private val owned = StorePushStore(store)
    private val yearly = PushPlanOffer(PushPlan.YEARLY, ScriptedStore.yearly)
    private val monthly = PushPlanOffer(PushPlan.MONTHLY, ScriptedStore.monthly)

    private fun TestScope.shop() = PushShop(store, owned, entitlements, backgroundScope)

    private fun sells(plan: PushPlan) {
        store.onBuy = {
            val purchase = ScriptedStore.purchase(plan)
            store.owned = StoreAnswer.Found(listOf(purchase))
            StoreOutcome.Bought(listOf(purchase))
        }
    }

    @Test
    fun thePlansComeWithTheYearlyOneFirst() = runTest {
        assertEquals(listOf(PushPlan.YEARLY, PushPlan.MONTHLY), shop().plans().orNull()?.map { it.plan })
        store.plans = StoreAnswer.Found(emptyList())
        assertEquals(emptyList(), shop().plans().orNull())
        store.plans = StoreAnswer.Failed(StoreError.NETWORK)
        assertEquals(StoreAnswer.Failed(StoreError.NETWORK), shop().plans())
    }

    @Test
    fun aPurchaseIsReportedAfterItWasPaidAndNeverAcknowledgedHere() = runTest {
        sells(PushPlan.YEARLY)

        assertEquals(PushSale.Active, shop().buy(yearly))
        assertEquals(listOf("account", "buy", "report STORE"), calls)
        assertEquals("owner", store.orders.single().accountId)
        assertEquals("trial-y", store.orders.single().offerToken)
    }

    @Test
    fun withoutAnEligibleTrialTheBasePlanIsBought() = runTest {
        sells(PushPlan.MONTHLY)
        val _ = shop().buy(monthly.copy(product = ScriptedStore.monthly.copy(trial = null)))

        assertEquals("base-m", store.orders.single().offerToken)
    }

    @Test
    fun aPurchaseThePushServiceNeverHeardOfIsNotActive() = runTest {
        sells(PushPlan.YEARLY)
        entitlements.report = PushReport.Failed(RelayError.Network())
        assertEquals(PushSale.Unconfirmed, shop().buy(yearly))

        entitlements.report = PushReport.Reported(canPush = false)
        assertEquals(PushSale.Unconfirmed, shop().restore())
    }

    @Test
    fun nothingIsReportedForAPendingACanceledOrAFailedPurchase() = runTest {
        store.onBuy = {
            store.owned = StoreAnswer.Found(listOf(ScriptedStore.purchase(PushPlan.YEARLY, isPending = true)))
            StoreOutcome.Pending
        }
        assertEquals(PushSale.Pending, shop().buy(yearly))
        assertTrue(owned.isPending.first())
        assertEquals(emptyList(), owned.subscriptions())

        store.onBuy = { StoreOutcome.Canceled }
        assertEquals(PushSale.Canceled, shop().buy(yearly))
        store.onBuy = { StoreOutcome.Failed(StoreError.NOT_ALLOWED) }
        assertEquals(PushSale.Failed(StoreError.NOT_ALLOWED), shop().buy(yearly))
        assertFalse(calls.any { it.startsWith("report") })
    }

    @Test
    fun whatIsOwnedAlreadyIsReportedInsteadOfBoughtAgain() = runTest {
        store.owned = StoreAnswer.Found(listOf(ScriptedStore.purchase(PushPlan.YEARLY)))
        store.onBuy = { StoreOutcome.Failed(StoreError.ALREADY_OWNED) }

        assertEquals(PushSale.Active, shop().buy(yearly))
        assertEquals("report STORE", calls.last())
    }

    @Test
    fun restoringTellsWhatWasFound() = runTest {
        assertEquals(PushSale.Nothing, shop().restore())
        store.owned = StoreAnswer.Failed(StoreError.NETWORK)
        assertEquals(PushSale.Failed(StoreError.NETWORK), shop().restore())
        assertEquals(emptyList(), calls)

        // On hold: the push service has to hear of it too, and says no.
        store.owned = StoreAnswer.Found(listOf(ScriptedStore.purchase(PushPlan.MONTHLY, isSuspended = true)))
        entitlements.report = PushReport.Reported(canPush = false)
        assertEquals(PushSale.Unconfirmed, shop().restore())
    }

    @Test
    fun aChangeOfPlanReplacesThePurchaseWithoutATrial() = runTest {
        assertEquals(PushSale.Nothing, shop().change(yearly))
        store.owned = StoreAnswer.Found(listOf(ScriptedStore.purchase(PushPlan.MONTHLY, "old")))
        assertEquals(PushSale.Failed(StoreError.ALREADY_OWNED), shop().change(monthly))

        sells(PushPlan.YEARLY)
        assertEquals(PushSale.Active, shop().change(yearly))
        val upgrade = store.orders.last()
        assertEquals("base-y", upgrade.offerToken)
        assertEquals("old", upgrade.replaces?.token)
        assertEquals(PushPlan.MONTHLY.productId, upgrade.replaces?.productId)
        assertEquals(StoreReplacementMode.CHARGE_NOW, upgrade.replaces?.mode)

        sells(PushPlan.MONTHLY)
        assertEquals(PushSale.Active, shop().change(monthly))
        assertEquals(
            StoreReplacementMode.CHARGE_AT_RENEWAL,
            store.orders
                .last()
                .replaces
                ?.mode,
        )
        assertEquals("report STORE", calls.last())
    }

    @Test
    fun theSavingAndThePriceOfAMonthComeFromThePricesOfTheStore() {
        assertEquals(15, PushPlanOffer.savedPercent(listOf(yearly, monthly)))
        assertNull(PushPlanOffer.savedPercent(listOf(yearly)))
        val euro = yearly.copy(product = yearly.product.copy(price = StorePrice("9,99 €", 9_990_000, "EUR")))
        assertNull(PushPlanOffer.savedPercent(listOf(euro, monthly)))
        assertEquals("$0.83", yearly.pricePerMonth(Locale.US))
        assertNull(yearly.copy(product = yearly.product.copy(price = StorePrice("?", 1, "??"))).pricePerMonth(Locale.US))
    }

    @Test
    fun noLogLineCanCarryAToken() {
        val purchase = ScriptedStore.purchase(PushPlan.YEARLY, "secret-token")
        val order =
            StoreOrder(
                StoreProductKind.SUBSCRIPTION,
                "id",
                "offer",
                "owner",
                StoreReplacement("old", "secret-token", StoreReplacementMode.CHARGE_NOW),
            )
        assertFalse("secret-token" in "$purchase $order ${StoreOutcome.Bought(listOf(purchase))} ${StoreAnswer.Found(listOf(purchase))}")
    }
}
