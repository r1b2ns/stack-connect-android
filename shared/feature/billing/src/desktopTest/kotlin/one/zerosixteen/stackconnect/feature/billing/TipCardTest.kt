package one.zerosixteen.stackconnect.feature.billing

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.fakedata.billing.FakeStoreMode
import one.zerosixteen.stackconnect.core.fakedata.push.FakePushPlan
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.get
import one.zerosixteen.stackconnect.core.push.entitlement.PushEntitlement
import one.zerosixteen.stackconnect.core.sync.SyncMode
import one.zerosixteen.stackconnect.core.sync.SyncState
import one.zerosixteen.stackconnect.feature.billing.tips.TipCard
import one.zerosixteen.stackconnect.feature.billing.tips.TipCardOptions
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class TipCardTest {
    private val sync = MutableStateFlow(SyncState())
    private val synced = SyncState(lastRun = SyncState.LastRun(SyncMode.FULL, accountCount = 1))

    private suspend fun TestScope.card(demo: Demo, options: TipCardOptions = TipCardOptions()): TipCard {
        demo.preferences.set(PreferenceKeys.reviewPromptLaunchCount, 10)
        return TipCard(demo.jar, sync, demo.entitlements.state, demo.flags, demo.preferences, demo.analytics, options)
    }

    private fun demoTest(plan: FakePushPlan = FakePushPlan.NONE, test: suspend TestScope.(Demo) -> Unit) = runTest {
        test(Demo(FakeStoreMode.NORMAL, plan, backgroundScope))
    }

    @Test
    fun itShowsAfterTenLaunchesAndASyncThatWorked() = demoTest { demo ->
        val card = card(demo)
        assertFalse(card.isShown.first(), "nothing was loaded yet")
        sync.value = SyncState(lastRun = SyncState.LastRun(SyncMode.FULL, failedAccountCount = 1))
        assertFalse(card.isShown.first())
        sync.value = SyncState(isSyncing = true, lastRun = SyncState.LastRun(SyncMode.FULL))
        assertFalse(card.isShown.first(), "the sync has only begun")
        sync.value = SyncState(lastRun = SyncState.LastRun(SyncMode.FULL))
        assertFalse(card.isShown.first(), "there is no account")
        sync.value = synced
        assertTrue(card.isShown.first())
        sync.value = SyncState(lastRun = SyncState.LastRun(SyncMode.FULL, accountCount = 1, failedAccountCount = 1))
        assertTrue(card.isShown.first(), "it stays once it showed")
        demo.preferences.set(PreferenceKeys.reviewPromptLaunchCount, 9)
        assertFalse(card.isShown.first())
        demo.preferences.set(PreferenceKeys.reviewPromptLaunchCount, 12)
        assertFalse(card.isShown.first(), "this launch asks for a review")
    }

    @Test
    fun closingItIsForGood() = demoTest { demo ->
        sync.value = synced
        card(demo).dismiss()
        assertFalse(card(demo).isShown.first(), "also after a new start")
    }

    @Test
    fun lookingAtTheTipsIsAnAnswerToo() = demoTest { demo ->
        sync.value = synced
        val card = card(demo)
        card.retire()
        assertFalse(card.isShown.first())
        assertFalse(card(demo).isShown.first(), "also after a new start")
    }

    @Test
    fun whoTippedOrPaysIsNotAsked() {
        demoTest { demo ->
            sync.value = synced
            demo.preferences.set(PreferenceKeys.tipJarHasTipped, true)
            assertFalse(card(demo).isShown.first())
        }
        demoTest(FakePushPlan.YEARLY) { demo -> assertFalse(card(demo).isShown.first()) }
        demoTest { demo ->
            demo.entitlements.set(PushEntitlement.Loading)
            assertFalse(card(demo).isShown.first(), "not known yet")
        }
    }

    @Test
    fun theSwitchAndTheSupportSheetsKeepItAway() = demoTest { demo ->
        sync.value = synced
        val card = card(demo)
        demo.flags.set(FeatureFlag.TIP_JAR, FeatureFlag.SUPPORT_SHEETS)
        assertFalse(card.isShown.first())
        demo.flags.set()
        assertFalse(card.isShown.first())
        assertFalse(card(demo, TipCardOptions(isForced = true)).isShown.first(), "the switch counts for a forced card too")
    }

    @Test
    fun aForcedCardShowsAtOnceAndRemembersNothing() = demoTest(FakePushPlan.YEARLY) { demo ->
        val card = card(demo, TipCardOptions(isForced = true))
        assertTrue(card.isShown.first())
        card.dismiss()
        assertFalse(card.isShown.first())
        assertFalse(demo.preferences.get(PreferenceKeys.tipJarHasRetiredCard))
    }

    @Test
    fun itIsCountedOnce() = demoTest { demo ->
        val card = card(demo)
        card.onShown()
        card.onShown()
        assertEquals(1, demo.results(AnalyticsAction.TIP_CARD_SHOWN).size)
    }
}
