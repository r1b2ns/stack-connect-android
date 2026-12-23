package one.zerosixteen.stackconnect.feature.onboarding

import androidx.compose.runtime.Composable
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.navigation.LaunchNotice
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.NoticeLevel
import one.zerosixteen.stackconnect.core.navigation.NoticeTrigger
import one.zerosixteen.stackconnect.feature.onboarding.notices.NoticeCenter
import one.zerosixteen.stackconnect.feature.onboarding.notices.NoticeSignals
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class NoticeCenterTest {
    private class Notice(
        override val id: String,
        override val level: NoticeLevel,
        override val trigger: NoticeTrigger = NoticeTrigger.ANY_TIME,
        due: Boolean = true,
    ) : LaunchNotice {
        val due = MutableStateFlow(due)
        var onAsked: () -> Unit = {}
        override val changes: Flow<Unit> = this.due.map { }

        override suspend fun isDue(): Boolean = due.value.also { onAsked() }

        @Composable
        override fun Content(navigator: Navigator, onEnd: () -> Unit) = Unit
    }

    private class Setup(private val test: TestScope, vararg notices: Notice) {
        val isActive = MutableStateFlow(false)
        val isLocked = MutableStateFlow(false)
        val windows = MutableStateFlow(0)
        val syncs = MutableSharedFlow<Unit>()
        val center = NoticeCenter(notices.toList(), NoticeSignals(isActive, isLocked, windows, syncs), test.backgroundScope)

        init {
            center.start()
            test.runCurrent()
        }

        fun activate() {
            isActive.value = true
            test.runCurrent()
        }

        fun leave() {
            isActive.value = false
            test.advanceTimeBy(2.seconds)
        }

        /** The user answers the notice on screen, and the pause after it passes. */
        fun end() {
            val notice = checkNotNull(center.current.value)
            (notice as Notice).due.value = false
            center.onEnd(notice)
            test.advanceTimeBy(1.seconds)
        }

        val shown: String? get() = center.current.value?.id
    }

    @Test
    fun whatMattersMoreShowsFirstAndOneAtATime() = runTest {
        val setup = Setup(
            this,
            Notice("support", NoticeLevel.SUPPORT, NoticeTrigger.COLD_START),
            Notice("expiry", NoticeLevel.REQUIRED),
            Notice("onboarding", NoticeLevel.ONBOARDING),
        )
        assertNull(setup.shown)
        setup.activate()
        assertEquals("expiry", setup.shown)
        setup.end()
        assertEquals("onboarding", setup.shown)
        setup.end()
        // The onboarding leaves no room for a promotion.
        assertNull(setup.shown)
    }

    @Test
    fun aPauseSeparatesTwoNotices() = runTest {
        val first = Notice("first", NoticeLevel.REQUIRED)
        val setup = Setup(this, first, Notice("second", NoticeLevel.REQUIRED))
        setup.activate()
        first.due.value = false
        setup.center.onEnd(first)
        advanceTimeBy(700.milliseconds)
        assertNull(setup.shown)
        advanceTimeBy(200.milliseconds)
        assertEquals("second", setup.shown)
    }

    @Test
    fun nothingShowsOverTheLockNorOverAnotherWindow() = runTest {
        val setup = Setup(this, Notice("notes", NoticeLevel.WHATS_NEW))
        setup.isLocked.value = true
        setup.windows.value = 1
        setup.activate()
        assertNull(setup.shown)
        setup.isLocked.value = false
        advanceTimeBy(5.seconds)
        assertNull(setup.shown)
        setup.windows.value = 0
        advanceTimeBy(2.seconds)
        assertEquals("notes", setup.shown)
    }

    @Test
    fun aWindowThatOpensWhileTheNoticeReadsItsDataComesFirst() = runTest {
        val notice = Notice("notes", NoticeLevel.WHATS_NEW)
        val setup = Setup(this, notice)
        notice.onAsked = { if (notice.due.value) setup.windows.value = 1 }
        setup.activate()
        assertNull(setup.shown)
        notice.onAsked = {}
        setup.windows.value = 0
        advanceTimeBy(2.seconds)
        assertEquals("notes", setup.shown)
    }

    @Test
    fun aPromotionOfTheColdStartIsLostOnceTheAppWasLeft() = runTest {
        val support = Notice("support", NoticeLevel.SUPPORT, NoticeTrigger.COLD_START, due = false)
        val setup = Setup(this, support)
        setup.activate()
        setup.leave()
        support.due.value = true
        setup.activate()
        assertNull(setup.shown)
    }

    @Test
    fun turningTheDeviceDoesNotEndTheColdStart() = runTest {
        val support = Notice("support", NoticeLevel.SUPPORT, NoticeTrigger.COLD_START, due = false)
        val setup = Setup(this, support)
        setup.activate()
        setup.isActive.value = false
        advanceTimeBy(300.milliseconds)
        setup.activate()
        support.due.value = true
        runCurrent()
        assertEquals("support", setup.shown)
    }

    @Test
    fun oneThatWaitsForASyncShowsUntilTheAppIsLeft() = runTest {
        val setup = Setup(this, Notice("review", NoticeLevel.REVIEW, NoticeTrigger.AFTER_SYNC))
        setup.activate()
        assertNull(setup.shown)
        setup.syncs.emit(Unit)
        runCurrent()
        assertEquals("review", setup.shown)
        // The same one again needs another launch.
        setup.center.onEnd(checkNotNull(setup.center.current.value))
        advanceTimeBy(2.seconds)
        assertNull(setup.shown)
    }

    @Test
    fun onlyTheNoticeOnScreenCanEnd() = runTest {
        val other = Notice("other", NoticeLevel.REQUIRED, due = false)
        val setup = Setup(this, Notice("shown", NoticeLevel.REQUIRED), other)
        setup.activate()
        setup.center.onEnd(other)
        assertEquals("shown", setup.shown)
    }

    @Test
    fun eachLevelLeavesNoRoomForTheOnesBelow() {
        fun leavesRoom(shown: NoticeLevel) = NoticeLevel.entries.filter { shown !in NoticeCenter.excludedBy(it) }
        val always = listOf(NoticeLevel.REQUIRED, NoticeLevel.ONBOARDING)
        assertEquals(NoticeLevel.entries, leavesRoom(NoticeLevel.REQUIRED))
        assertEquals(always, leavesRoom(NoticeLevel.ONBOARDING))
        assertEquals(always + NoticeLevel.WHATS_NEW, leavesRoom(NoticeLevel.WHATS_NEW))
        assertEquals(always + NoticeLevel.WHATS_NEW + NoticeLevel.ANNOUNCEMENT, leavesRoom(NoticeLevel.ANNOUNCEMENT))
        assertEquals(always + NoticeLevel.WHATS_NEW + NoticeLevel.ANNOUNCEMENT, leavesRoom(NoticeLevel.SUPPORT))
    }
}
