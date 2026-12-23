package one.zerosixteen.stackconnect.feature.billing

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.fakedata.billing.FakeStoreMode
import one.zerosixteen.stackconnect.core.fakedata.push.FakePushPlan
import one.zerosixteen.stackconnect.core.navigation.PushSubscriptionPages
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.push.entitlement.PushEntitlement
import one.zerosixteen.stackconnect.feature.billing.offers.PushPlanSupportOffer
import one.zerosixteen.stackconnect.feature.billing.offers.TipSupportOffer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SupportOffersTest {
    private fun demoTest(
        mode: FakeStoreMode = FakeStoreMode.NORMAL,
        plan: FakePushPlan = FakePushPlan.NONE,
        test: suspend TestScope.(Demo) -> Unit,
    ) = runTest {
        val demo = Demo(mode, plan, backgroundScope)
        demo.preferences.set(PreferenceKeys.pushUpdatePromptShown, true)
        test(demo)
    }

    private fun Demo.pushOffer(pages: PushSubscriptionPages? = TestPages()) = PushPlanSupportOffer(shop, entitlements, preferences, pages)

    private fun Demo.tipOffer() = TipSupportOffer(jar, entitlements)

    @Test
    fun thePlansAreForWhoSawThePagesAndHasNone() {
        demoTest { demo ->
            assertTrue(demo.pushOffer().isEligible())
            assertFalse(demo.pushOffer(pages = null).isEligible())
            demo.preferences.set(PreferenceKeys.pushUpdatePromptShown, false)
            assertFalse(demo.pushOffer().isEligible())
        }
        demoTest(plan = FakePushPlan.LAPSED) { demo -> assertTrue(demo.pushOffer().isEligible()) }
        listOf(FakePushPlan.MONTHLY, FakePushPlan.ON_HOLD, FakePushPlan.NOT_CONFIGURED).forEach { plan ->
            demoTest(plan = plan) { demo -> assertFalse(demo.pushOffer().isEligible(), plan.raw) }
        }
        demoTest(FakeStoreMode.NOT_FOR_SALE) { demo -> assertFalse(demo.pushOffer().isEligible()) }
    }

    @Test
    fun aSubscriptionThatWasNotReadIsReadFirst() = demoTest(plan = FakePushPlan.YEARLY) { demo ->
        demo.entitlements.set(PushEntitlement.Loading)
        assertFalse(demo.pushOffer().isEligible())
        demo.entitlements.set(PushEntitlement.Loading)
        assertFalse(demo.tipOffer().isEligible())
    }

    @Test
    fun tipsAreForWhoNeitherTippedNorPays() {
        demoTest { demo ->
            assertTrue(demo.tipOffer().isEligible())
            demo.preferences.set(PreferenceKeys.tipJarHasTipped, true)
            assertFalse(demo.tipOffer().isEligible())
        }
        demoTest { demo ->
            demo.flags.set()
            assertFalse(demo.tipOffer().isEligible(), "switched off")
        }
        demoTest(plan = FakePushPlan.CANCELED) { demo -> assertFalse(demo.tipOffer().isEligible()) }
        demoTest(FakeStoreMode.OFFLINE) { demo -> assertFalse(demo.tipOffer().isEligible()) }
    }

    @Test
    fun thePricesHaveTheOrderOfTheTiles() {
        demoTest { demo ->
            assertEquals(listOf<String?>("$0.99", "$9.99"), demo.pushOffer().prices())
            assertEquals(listOf<String?>("$0.99", "$4.99", "$9.99"), demo.tipOffer().prices())
        }
        demoTest(FakeStoreMode.OFFLINE) { demo ->
            assertEquals(listOf(null, null), demo.pushOffer().prices())
            assertEquals(listOf(null, null, null), demo.tipOffer().prices())
        }
    }
}
