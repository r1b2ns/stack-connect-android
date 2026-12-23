package one.zerosixteen.stackconnect.core.billing

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.push.entitlement.PushPlan
import one.zerosixteen.stackconnect.core.testing.FakeConnectivity
import one.zerosixteen.stackconnect.core.testing.FakePreferenceStore
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class BillingStartupTest {
    private val calls = mutableListOf<String>()
    private val store = ScriptedStore(calls)
    private val owned = StorePushStore(store)
    private val preferences = FakePreferenceStore()
    private val connectivity = FakeConnectivity()
    private val isActive = MutableStateFlow(true)
    private var changes = 0

    private fun TestScope.start() {
        val tips = TipJar(store, preferences, SwitchedFlags(), ListedEvents(), backgroundScope)
        backgroundScope.launch { owned.changes.collect { changes++ } }
        BillingStartup(store, owned, tips, ScriptedEntitlements(calls), preferences, connectivity, backgroundScope).start(isActive)
        runCurrent()
    }

    private fun TestScope.comeBack() {
        isActive.value = false
        runCurrent()
        isActive.value = true
        runCurrent()
    }

    @Test
    fun whatIsBoughtInThePlayStoreIsToldOnce() = runTest {
        start()
        assertEquals(0, changes)

        store.owned = StoreAnswer.Found(listOf(ScriptedStore.purchase(PushPlan.YEARLY)))
        comeBack()
        assertEquals(1, changes)
        comeBack()
        assertEquals(1, changes)
    }

    @Test
    fun aPendingPurchaseIsToldWhenItIsPaid() = runTest {
        start()
        store.updates.emit(listOf(ScriptedStore.purchase(PushPlan.YEARLY, isPending = true)))
        runCurrent()
        assertEquals(0, changes)

        store.updates.emit(listOf(ScriptedStore.purchase(PushPlan.YEARLY)))
        runCurrent()
        assertEquals(1, changes)
    }

    @Test
    fun aReportThatFailedGoesAgainWithTheConnection() = runTest {
        connectivity.isOnline.value = false
        preferences.set(PreferenceKeys.pushEntitlementReportPending, true)
        start()
        assertEquals(emptyList(), calls)

        connectivity.isOnline.value = true
        runCurrent()
        assertEquals(listOf("report LAUNCH"), calls)
    }
}
