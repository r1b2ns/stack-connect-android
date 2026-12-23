package one.zerosixteen.stackconnect.feature.billing

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import one.zerosixteen.stackconnect.core.analytics.AnalyticsValue
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.billing.StoreError
import one.zerosixteen.stackconnect.core.fakedata.billing.FakeStoreMode
import one.zerosixteen.stackconnect.core.fakedata.push.FakePushPlan
import one.zerosixteen.stackconnect.core.navigation.PushPaywallResult
import one.zerosixteen.stackconnect.core.push.entitlement.PushPlan
import one.zerosixteen.stackconnect.feature.billing.paywall.PaywallNote
import one.zerosixteen.stackconnect.feature.billing.paywall.PaywallOffer
import one.zerosixteen.stackconnect.feature.billing.paywall.PaywallViewModel
import one.zerosixteen.stackconnect.feature.billing.paywall.PaywallWork
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class PaywallViewModelTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun paywall(
        mode: FakeStoreMode = FakeStoreMode.NORMAL,
        plan: FakePushPlan = FakePushPlan.NONE,
        test: suspend TestScope.(Demo, PaywallViewModel) -> Unit,
    ) = runTest {
        val demo = Demo(mode, plan, backgroundScope)
        val viewModel = PaywallViewModel("settings", demo.shop, demo.entitlements, demo.analytics)
        advanceTimeBy(1.seconds)
        test(demo, viewModel)
    }

    private fun TestScope.buy(viewModel: PaywallViewModel) {
        viewModel.onBuy()
        assertEquals(PaywallWork.BUYING, viewModel.state.value.work)
        advanceTimeBy(3.seconds)
        assertNull(viewModel.state.value.work)
    }

    @Test
    fun theYearlyPlanComesFirstAndIsChosen() = paywall { _, viewModel ->
        val state = viewModel.state.value
        assertEquals(listOf(PushPlan.YEARLY, PushPlan.MONTHLY), (state.offer as PaywallOffer.Plans).plans.map { it.plan })
        assertEquals(PushPlan.YEARLY, state.chosen?.plan)
        assertEquals(14, state.chosen?.trialDays)
        assertEquals(15, state.saved)
    }

    @Test
    fun whoTriedItBeforeIsOfferedNoTrial() = paywall(FakeStoreMode.NO_TRIAL) { _, viewModel ->
        assertNull(
            viewModel.state.value.chosen
                ?.trialDays,
        )
    }

    @Test
    fun buyingThePickedPlanEndsThePages() = paywall { demo, viewModel ->
        viewModel.onSelect(PushPlan.MONTHLY)
        buy(viewModel)
        assertEquals(PushPaywallResult.SUBSCRIBED, viewModel.state.value.end)
        assertEquals(FakePushPlan.MONTHLY, demo.service.plan)
        assertEquals(listOf<AnalyticsValue?>("success".analytics), demo.results(AnalyticsAction.ONBOARDING_PUSH_PURCHASE))
        viewModel.onEnded()
        assertNull(viewModel.state.value.end)
    }

    @Test
    fun aPendingPurchaseSaysSoAndEndsWhenItIsPaid() = paywall(FakeStoreMode.PENDING) { demo, viewModel ->
        buy(viewModel)
        assertEquals(PaywallNote.Pending, viewModel.state.value.note)
        assertNull(viewModel.state.value.end)
        assertEquals(listOf<AnalyticsValue?>("pending".analytics), demo.results(AnalyticsAction.ONBOARDING_PUSH_PURCHASE))
        advanceTimeBy(20.seconds)
        demo.entitlements.refresh()
        runCurrent()
        assertEquals(PushPaywallResult.SUBSCRIBED, viewModel.state.value.end)
    }

    @Test
    fun aPurchaseThatWaitsSinceAnEarlierVisitIsSaid() = paywall(FakeStoreMode.PENDING) { demo, viewModel ->
        buy(viewModel)
        viewModel.onNotNow()
        val later = PaywallViewModel("settings", demo.shop, demo.entitlements, demo.analytics)
        advanceTimeBy(1.seconds)
        assertEquals(PaywallNote.Pending, later.state.value.note)
        later.onRetry()
        assertEquals(PaywallNote.Pending, later.state.value.note)
    }

    @Test
    fun aClosedSheetLeavesEverythingAsItWas() = paywall(FakeStoreMode.CANCELED) { demo, viewModel ->
        val before = viewModel.state.value
        buy(viewModel)
        assertEquals(before, viewModel.state.value)
        assertEquals(listOf<AnalyticsValue?>("cancelled".analytics), demo.results(AnalyticsAction.ONBOARDING_PUSH_PURCHASE))
        assertTrue(demo.reasons().isEmpty())
    }

    @Test
    fun aFailureIsShown() = paywall(FakeStoreMode.ERROR) { demo, viewModel ->
        buy(viewModel)
        assertEquals(PaywallNote.PurchaseFailed(StoreError.OTHER), viewModel.state.value.note)
        assertEquals(listOf<AnalyticsValue?>("purchase_failed".analytics), demo.reasons())
    }

    @Test
    fun blockedPurchasesAreCalledThat() = paywall(FakeStoreMode.NOT_ALLOWED) { demo, viewModel ->
        buy(viewModel)
        assertEquals(PaywallNote.PurchaseFailed(StoreError.NOT_ALLOWED), viewModel.state.value.note)
        assertEquals(listOf<AnalyticsValue?>("not_allowed".analytics), demo.reasons())
    }

    @Test
    fun withoutProductsThereIsNothingToBuy() = paywall(FakeStoreMode.NOT_FOR_SALE) { _, viewModel ->
        assertEquals(PaywallOffer.Unavailable(StoreError.NOT_ON_SALE), viewModel.state.value.offer)
        viewModel.onBuy()
        assertNull(viewModel.state.value.work)
        viewModel.onRetry()
        assertEquals(PaywallOffer.Loading, viewModel.state.value.offer)
    }

    @Test
    fun withoutAConnectionItIsNotCalledNotForSale() = paywall(FakeStoreMode.OFFLINE) { _, viewModel ->
        assertEquals(PaywallOffer.Unavailable(StoreError.NETWORK), viewModel.state.value.offer)
        viewModel.onRestore()
        advanceTimeBy(3.seconds)
        assertEquals(PaywallNote.RestoreFailed, viewModel.state.value.note)
    }

    @Test
    fun aPurchaseThePushServiceDidNotHearOfIsNotSoldTwice() = paywall(FakeStoreMode.SERVICE_AWAY) { _, viewModel ->
        buy(viewModel)
        assertEquals(PaywallOffer.Paid, viewModel.state.value.offer)
        viewModel.onBuy()
        assertNull(viewModel.state.value.work, "there is nothing to buy now")
        advanceTimeBy(20.seconds)
        viewModel.onRetry()
        runCurrent()
        assertEquals(PushPaywallResult.SUBSCRIBED, viewModel.state.value.end)
    }

    @Test
    fun restoreFindsWhatTheAccountOwns() = paywall(FakeStoreMode.OWNED) { _, viewModel ->
        viewModel.onRestore()
        advanceTimeBy(3.seconds)
        assertEquals(PushPaywallResult.SUBSCRIBED, viewModel.state.value.end)
    }

    @Test
    fun restoreSaysWhenThereIsNothing() = paywall { demo, viewModel ->
        viewModel.onRestore()
        advanceTimeBy(3.seconds)
        assertEquals(PaywallNote.NothingFound, viewModel.state.value.note)
        assertEquals(listOf<AnalyticsValue?>("nothing_to_restore".analytics), demo.reasons())
    }

    @Test
    fun aSubscriptionOnHoldIsNotSoldAgain() = paywall(plan = FakePushPlan.ON_HOLD) { demo, viewModel ->
        assertEquals(PaywallOffer.Suspended(isPaused = false), viewModel.state.value.offer)
        demo.service.plan = FakePushPlan.PAUSED
        demo.entitlements.refresh()
        runCurrent()
        assertEquals(PaywallOffer.Suspended(isPaused = true), viewModel.state.value.offer)
        demo.service.plan = FakePushPlan.LAPSED
        demo.entitlements.refresh()
        advanceTimeBy(1.seconds)
        assertIs<PaywallOffer.Plans>(viewModel.state.value.offer)
    }

    @Test
    fun notNowEndsWithoutAPurchase() = paywall { _, viewModel ->
        viewModel.onNotNow()
        assertEquals(PushPaywallResult.DECLINED, viewModel.state.value.end)
    }
}
