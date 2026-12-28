package one.zerosixteen.stackconnect.core.billing

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.testing.FakePreferenceStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TipJarTest {
    private val calls = mutableListOf<String>()
    private val store = ScriptedStore(calls)
    private val preferences = FakePreferenceStore()
    private val flags = SwitchedFlags()
    private val analytics = ListedEvents()
    private val coffee = TipOffer(Tip.COFFEE, ScriptedStore.tip(Tip.COFFEE, 0.99))

    private fun TestScope.jar() = TipJar(store, preferences, flags, analytics, backgroundScope)

    private fun paid(receipt: String, isPending: Boolean = false) =
        StorePurchase(listOf(Tip.COFFEE.productId), "token", isPending, receipt = receipt)

    @Test
    fun theCheapestTipComesFirst() = runTest {
        assertEquals(listOf(Tip.COFFEE, Tip.LUNCH), jar().tips().orNull()?.map { it.tip })
        store.tips = StoreAnswer.Failed(StoreError.NETWORK)
        assertEquals(StoreAnswer.Failed(StoreError.NETWORK), jar().tips())
    }

    @Test
    fun theSwitchTakesEveryTipOffSale() = runTest {
        flags.set(isTipJarOpen = false)
        assertEquals(emptyList(), jar().tips().orNull())
        assertFalse(jar().isOpen.first())
    }

    @Test
    fun aTipIsRememberedAndConsumed() = runTest {
        store.onBuy = { StoreOutcome.Bought(listOf(paid("1"))) }

        assertTrue(jar().buy(coffee) is StoreOutcome.Bought)
        assertTrue(jar().hasTipped.first())
        assertEquals(listOf("buy", "consume 1"), calls)
        // The screen counts what it sold.
        assertEquals(emptyList(), analytics.events)
    }

    @Test
    fun aCanceledOrFailedTipChangesNothing() = runTest {
        assertEquals(StoreOutcome.Canceled, jar().buy(coffee))
        store.onBuy = { StoreOutcome.Failed(StoreError.NETWORK) }
        assertEquals(StoreOutcome.Failed(StoreError.NETWORK), jar().buy(coffee))
        assertFalse(jar().hasTipped.first())
        assertEquals(listOf("buy", "buy"), calls)
    }

    @Test
    fun aPendingTipIsFinishedOnceItIsPaid() = runTest {
        val jar = jar()
        store.onBuy = { StoreOutcome.Pending }
        assertEquals(StoreOutcome.Pending, jar.buy(coffee))
        assertTrue(jar.isPending.value)
        assertFalse(jar.hasTipped.first())

        jar.onUpdate(listOf(paid("1")))
        assertFalse(jar.isPending.value)
        assertTrue(jar.hasTipped.first())
        assertEquals("background".analytics, analytics.events.single().parameters["trigger"])
    }

    @Test
    fun aTipThatCouldNotBeConsumedIsTriedAgainAndCountedOnce() = runTest {
        val jar = jar()
        store.canConsume = false
        store.owned = StoreAnswer.Found(listOf(paid("1")))
        jar.recheck()
        store.canConsume = true
        // Also with the switch off: it was paid.
        flags.set(isTipJarOpen = false)
        jar.recheck()

        assertEquals(listOf("consume 1", "consume 1"), calls)
        assertEquals(1, analytics.events.size)
    }

    @Test
    fun anOldTipThatBlocksTheNextOneIsConsumed() = runTest {
        store.owned = StoreAnswer.Found(listOf(paid("1")))
        store.onBuy = { StoreOutcome.Failed(StoreError.ALREADY_OWNED) }
        val _ = jar().buy(coffee)
        assertEquals(listOf("buy", "consume 1"), calls)
    }

    @Test
    fun aCopyFromOutsideOfGooglePlaySellsNoTips() = runTest {
        val jar = TipJar(store, preferences, flags, analytics, backgroundScope, isSold = false)
        assertEquals(emptyList(), jar.tips().orNull())
        assertFalse(jar.isOpen.first())
        assertFalse(jar.isOpenNow)
    }
}
