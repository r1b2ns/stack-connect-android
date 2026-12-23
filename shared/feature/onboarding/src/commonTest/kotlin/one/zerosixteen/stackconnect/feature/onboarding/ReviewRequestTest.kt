package one.zerosixteen.stackconnect.feature.onboarding

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.sync.SyncMode
import one.zerosixteen.stackconnect.core.sync.SyncState
import one.zerosixteen.stackconnect.core.testing.FakePreferenceStore
import one.zerosixteen.stackconnect.core.testing.FixedClock
import one.zerosixteen.stackconnect.feature.onboarding.notices.LaunchHistory
import one.zerosixteen.stackconnect.feature.onboarding.notices.NoticeCenter
import one.zerosixteen.stackconnect.feature.onboarding.notices.NoticeOptions
import one.zerosixteen.stackconnect.feature.onboarding.notices.NoticeSignals
import one.zerosixteen.stackconnect.feature.onboarding.notices.ReviewRequestNotice
import one.zerosixteen.stackconnect.feature.onboarding.notices.successfulEnds
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class ReviewRequestTest {
    private val flags = SwitchedFlags().apply { set(FeatureFlag.SUPPORT_SHEETS, false) }
    private val analytics = RecordingAnalytics()

    /** The notice in the launch number [launch] of the app. */
    private suspend fun notice(launch: Int, options: NoticeOptions = NoticeOptions()): ReviewRequestNotice {
        val preferences = FakePreferenceStore()
        preferences.set(PreferenceKeys.reviewPromptLaunchCount, launch - 1)
        return ReviewRequestNotice(LaunchHistory(preferences, FixedClock()), flags, options, analytics)
    }

    @Test
    fun everyThirdLaunchAsks() = runTest {
        assertEquals(listOf(3, 6, 9, 12), (1..12).filter { notice(it).isDue() })
    }

    @Test
    fun theSupportSheetsAndTheDemoKeepItAway() = runTest {
        assertFalse(notice(3, NoticeOptions(isDemo = true)).isDue())
        flags.set(FeatureFlag.SUPPORT_SHEETS, true)
        assertFalse(notice(3).isDue())
    }

    @Test
    fun itWaitsForAGoodSyncAndAsksOnce() = runTest {
        val sync = MutableStateFlow(SyncState())
        val signals = NoticeSignals(MutableStateFlow(true), MutableStateFlow(false), MutableStateFlow(0), sync.successfulEnds())
        val center = NoticeCenter(listOf(notice(3)), signals, backgroundScope)

        fun run(last: SyncState.LastRun) {
            sync.value = SyncState(isSyncing = true)
            runCurrent()
            sync.value = SyncState(lastRun = last)
            advanceTimeBy(2.seconds)
        }
        center.start()
        run(SyncState.LastRun(SyncMode.FULL))
        assertNull(center.current.value, "no account")
        run(SyncState.LastRun(SyncMode.FULL, accountCount = 2, failedAccountCount = 1))
        assertNull(center.current.value, "a failure")
        run(SyncState.LastRun(SyncMode.LIGHTWEIGHT, accountCount = 2))
        assertNull(center.current.value, "in the background")

        run(SyncState.LastRun(SyncMode.FULL, accountCount = 2))
        val shown = checkNotNull(center.current.value)
        assertEquals("reviewRequest", shown.id)
        center.onEnd(shown)
        run(SyncState.LastRun(SyncMode.FULL, accountCount = 2))
        assertNull(center.current.value, "once in a launch")
    }

    @Test
    fun askingIsTold() = runTest {
        notice(3).onAsk()
        assertTrue("review_prompt_requested" in analytics.events.single().toString())
    }
}
