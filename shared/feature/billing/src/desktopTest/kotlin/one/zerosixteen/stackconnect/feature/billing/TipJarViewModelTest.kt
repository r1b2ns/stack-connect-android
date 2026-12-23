package one.zerosixteen.stackconnect.feature.billing

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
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
import one.zerosixteen.stackconnect.feature.billing.tips.TipJarViewModel
import one.zerosixteen.stackconnect.feature.billing.tips.TipShelf
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class TipJarViewModelTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun tips(mode: FakeStoreMode = FakeStoreMode.NORMAL, test: suspend TestScope.(Demo, TipJarViewModel) -> Unit) =
        runTest {
            val demo = Demo(mode, FakePushPlan.NONE, backgroundScope)
            val viewModel = TipJarViewModel("support_sheet", demo.jar, demo.analytics)
            advanceTimeBy(1.seconds)
            test(demo, viewModel)
        }

    private fun TestScope.buyFirst(viewModel: TipJarViewModel) {
        val offer = (viewModel.state.value.shelf as TipShelf.Tips).tips.first()
        viewModel.onBuy(offer)
        assertEquals(offer.tip, viewModel.state.value.buying)
        advanceTimeBy(3.seconds)
        assertNull(viewModel.state.value.buying)
    }

    @Test
    fun aTipIsThankedForAndCanBeGivenAgain() = tips { demo, viewModel ->
        buyFirst(viewModel)
        assertTrue(viewModel.state.value.isThanking && viewModel.state.value.hasTipped)
        viewModel.onThanksSeen()
        assertFalse(viewModel.state.value.isThanking)
        buyFirst(viewModel)
        assertEquals(List<AnalyticsValue?>(2) { "success".analytics }, demo.results(AnalyticsAction.PURCHASE_TIP))
    }

    @Test
    fun aClosedSheetSaysNothing() = tips(FakeStoreMode.CANCELED) { demo, viewModel ->
        buyFirst(viewModel)
        assertFalse(viewModel.state.value.isThanking || viewModel.state.value.hasTipped)
        assertNull(viewModel.state.value.error)
        assertEquals(listOf<AnalyticsValue?>("cancelled".analytics), demo.results(AnalyticsAction.PURCHASE_TIP))
    }

    @Test
    fun aFailureIsShownUntilItIsRead() = tips(FakeStoreMode.ERROR) { _, viewModel ->
        buyFirst(viewModel)
        assertEquals(StoreError.OTHER, viewModel.state.value.error)
        viewModel.onErrorSeen()
        assertNull(viewModel.state.value.error)
    }

    @Test
    fun aTipThatWaitsIsNotThankedForYet() = tips(FakeStoreMode.PENDING) { _, viewModel ->
        buyFirst(viewModel)
        assertTrue(viewModel.state.value.isPending)
        assertFalse(viewModel.state.value.isThanking)
    }

    @Test
    fun nothingOnSaleAndNoConnectionAreTwoThings() {
        tips(FakeStoreMode.NOT_FOR_SALE) { _, viewModel -> assertEquals(TipShelf.Empty, viewModel.state.value.shelf) }
        tips(FakeStoreMode.OFFLINE) { _, viewModel -> assertEquals(TipShelf.Failed(StoreError.NETWORK), viewModel.state.value.shelf) }
    }

    @Test
    fun theSwitchEmptiesTheShelfWhileItIsOpen() = tips { demo, viewModel ->
        demo.flags.set()
        advanceTimeBy(1.seconds)
        assertEquals(TipShelf.Empty, viewModel.state.value.shelf)
    }
}
