package one.zerosixteen.stackconnect.feature.billing

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import one.zerosixteen.stackconnect.core.analytics.AnalyticsValue
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.billing.StoreError
import one.zerosixteen.stackconnect.core.fakedata.billing.FakeStoreMode
import one.zerosixteen.stackconnect.core.fakedata.push.FakePushPlan
import one.zerosixteen.stackconnect.core.push.entitlement.PushPlan
import one.zerosixteen.stackconnect.feature.billing.plan.ChangePlanViewModel
import one.zerosixteen.stackconnect.feature.billing.plan.PlanChange
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class ChangePlanViewModelTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun change(
        mode: FakeStoreMode = FakeStoreMode.NORMAL,
        plan: FakePushPlan = FakePushPlan.MONTHLY,
        test: suspend TestScope.(Demo, ChangePlanViewModel) -> Unit,
    ) = runTest {
        val demo = Demo(mode, plan, backgroundScope)
        val viewModel = ChangePlanViewModel(demo.shop, demo.entitlements, demo.analytics)
        advanceTimeBy(1.seconds)
        test(demo, viewModel)
    }

    @Test
    fun theOtherPlanIsOfferedAndBought() = change { demo, viewModel ->
        assertEquals(PushPlan.MONTHLY, viewModel.state.value.current)
        assertEquals(PushPlan.YEARLY, (viewModel.state.value.change as PlanChange.Ready).offer.plan)
        viewModel.onChange()
        assertTrue(viewModel.state.value.isBuying)
        advanceTimeBy(3.seconds)
        assertEquals(PlanChange.Done(PushPlan.YEARLY), viewModel.state.value.change)
        assertEquals(FakePushPlan.YEARLY, demo.service.plan)
        assertEquals(listOf<AnalyticsValue?>("success".analytics), demo.results(AnalyticsAction.ONBOARDING_PUSH_PURCHASE))
    }

    @Test
    fun aClosedSheetKeepsTheOffer() = change(FakeStoreMode.CANCELED, FakePushPlan.YEARLY) { _, viewModel ->
        val before = viewModel.state.value
        viewModel.onChange()
        advanceTimeBy(3.seconds)
        assertEquals(before, viewModel.state.value)
    }

    @Test
    fun aFailureAndAPendingChangeAreSaid() {
        change(FakeStoreMode.ERROR) { _, viewModel ->
            viewModel.onChange()
            advanceTimeBy(3.seconds)
            assertEquals(StoreError.OTHER, viewModel.state.value.error)
        }
        change(FakeStoreMode.PENDING) { _, viewModel ->
            viewModel.onChange()
            advanceTimeBy(3.seconds)
            assertTrue(viewModel.state.value.isPending)
        }
    }

    @Test
    fun aSubscriptionThatEndsOrIsNotThereCannotBeChanged() {
        listOf(FakePushPlan.CANCELED, FakePushPlan.GRACE, FakePushPlan.ON_HOLD, FakePushPlan.NONE).forEach { plan ->
            change(plan = plan) { _, viewModel -> assertEquals(PlanChange.Blocked, viewModel.state.value.change, plan.raw) }
        }
    }

    @Test
    fun withoutAConnectionItCanBeTriedAgain() = change(FakeStoreMode.OFFLINE) { _, viewModel ->
        assertEquals(PlanChange.Unavailable(StoreError.NETWORK), viewModel.state.value.change)
        viewModel.onRetry()
        assertEquals(PlanChange.Loading, viewModel.state.value.change)
    }
}
