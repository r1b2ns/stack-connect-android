package one.zerosixteen.stackconnect.core.security

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.testing.FakePreferenceStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class AppLockTest {
    private val preferences = FakePreferenceStore()
    private val owner = FakeOwner()
    private var time: Duration = 5.minutes

    private class FakeOwner : OwnerAuthenticator {
        override var isAvailable = true
        var answers = ArrayDeque<CompletableDeferred<OwnerCheck>>()
        val reasons = mutableListOf<UiText>()

        override suspend fun authenticate(reason: UiText): OwnerCheck {
            reasons += reason
            return answers.removeFirst().await()
        }

        override fun openScreenLockSettings() = Unit

        fun willAnswer(check: OwnerCheck) = answers.addLast(CompletableDeferred(check))

        fun willWait() = CompletableDeferred<OwnerCheck>().also(answers::addLast)
    }

    private fun lockTest(
        isEnabled: Boolean = true,
        interval: AppLockInterval = AppLockInterval.IMMEDIATELY,
        block: suspend TestScope.(AppLock) -> Unit,
    ) = runTest(UnconfinedTestDispatcher()) {
        preferences.set(PreferenceKeys.appLockEnabled, isEnabled)
        preferences.set(PreferenceKeys.appLockInterval, interval.seconds)
        block(AppLock(preferences, owner, { time }, backgroundScope))
    }

    private fun AppLock.leaveFor(duration: Duration) {
        onBackground()
        time += duration
        onForeground()
    }

    private suspend fun AppLock.open() {
        owner.willAnswer(OwnerCheck.SUCCESS)
        assertEquals(OwnerCheck.SUCCESS, unlock())
        assertFalse(isLocked.value)
    }

    @Test
    fun aNewProcessStartsLockedOnlyWithTheLockOn() {
        lockTest { assertTrue(it.isLocked.value) }
        lockTest(isEnabled = false) { assertFalse(it.isLocked.value) }
    }

    @Test
    fun itCountsAsLockedUntilTheSettingWasRead() = runTest {
        val lock = AppLock(preferences, owner, { time }, backgroundScope)
        assertTrue(lock.isLocked.value)
        assertFalse(lock.status.value.isLoaded)
        assertFalse(lock.status.first { it.isLoaded }.isLocked)
    }

    @Test
    fun immediatelyLocksWhenTheAppLeavesTheScreen() = lockTest { lock ->
        lock.open()
        lock.onBackground()
        assertTrue(lock.isLocked.value)
    }

    @Test
    fun anIntervalLocksOnReturnAfterAtLeastThatTime() = lockTest(interval = AppLockInterval.FIVE_MINUTES) { lock ->
        lock.open()
        lock.onBackground()
        assertFalse(lock.isLocked.value)
        time += 5.minutes - 1.seconds
        lock.onForeground()
        assertFalse(lock.isLocked.value)
        lock.leaveFor(5.minutes)
        assertTrue(lock.isLocked.value)
    }

    @Test
    fun withTheLockOffNothingLocks() = lockTest(isEnabled = false) { lock ->
        lock.leaveFor(10.hours)
        assertFalse(lock.isLocked.value)
    }

    @Test
    fun aCancelledOrFailedCheckStaysLocked() = lockTest { lock ->
        listOf(OwnerCheck.CANCELLED, OwnerCheck.FAILED).forEach {
            owner.willAnswer(it)
            assertEquals(it, lock.unlock())
            assertTrue(lock.isLocked.value)
        }
    }

    @Test
    fun theAutomaticPromptComesOnceForEachLock() = lockTest { lock ->
        owner.willAnswer(OwnerCheck.CANCELLED)
        lock.requestUnlockOnce()
        lock.requestUnlockOnce()
        assertEquals(1, owner.reasons.size)
        lock.open()
        lock.leaveFor(1.seconds)
        owner.willAnswer(OwnerCheck.SUCCESS)
        lock.requestUnlockOnce()
        assertEquals(3, owner.reasons.size)
        assertFalse(lock.isLocked.value)
    }

    @Test
    fun thereAreNeverTwoPrompts() = lockTest { lock ->
        val answer = owner.willWait()
        lock.requestUnlock()
        assertEquals(OwnerCheck.CANCELLED, lock.unlock())
        assertEquals(1, owner.reasons.size)
        answer.complete(OwnerCheck.SUCCESS)
        assertFalse(lock.isLocked.value)
    }

    @Test
    fun aPromptThatCoversTheAppIsNotLeavingIt() = lockTest { lock ->
        // The answer comes before the app is back on screen, then after it.
        val first = owner.willWait()
        lock.requestUnlock()
        lock.onBackground()
        first.complete(OwnerCheck.SUCCESS)
        lock.onForeground()
        assertFalse(lock.isLocked.value)

        val second = owner.willWait()
        val change = launch { lock.setEnabled(false) }
        lock.onBackground()
        lock.onForeground()
        second.complete(OwnerCheck.CANCELLED)
        change.join()
        assertFalse(lock.isLocked.value)
    }

    @Test
    fun aCancelledPromptOverAnOpenAppDoesNotLockIt() = lockTest { lock ->
        lock.open()
        val answer = owner.willWait()
        val change = launch { lock.setEnabled(false) }
        lock.onBackground()
        answer.complete(OwnerCheck.CANCELLED)
        change.join()
        lock.onForeground()
        advanceTimeBy(2.seconds)
        assertFalse(lock.isLocked.value)
        assertTrue(lock.status.value.isEnabled)
    }

    @Test
    fun aPromptLeftOpenForLongLocksUntilTheOwnerAnswers() = lockTest { lock ->
        lock.open()
        val answer = owner.willWait()
        val change = launch { lock.requestSecretAccess(UiText.Plain("Show")) }
        lock.leaveFor(6.minutes)
        assertTrue(lock.isLocked.value)
        answer.complete(OwnerCheck.SUCCESS)
        change.join()
        assertFalse(lock.isLocked.value)
    }

    @Test
    fun leavingTheAppFromAPromptLocksIt() = lockTest { lock ->
        lock.open()
        val answer = owner.willWait()
        val change = launch { lock.setEnabled(false) }
        lock.onBackground()
        answer.complete(OwnerCheck.CANCELLED)
        change.join()
        advanceTimeBy(2.seconds)
        assertTrue(lock.isLocked.value)
    }

    @Test
    fun aFilePickerDoesNotLockUnlessItStaysOpen() = lockTest { lock ->
        lock.open()
        lock.onSystemScreenOpened()
        lock.leaveFor(1.minutes)
        assertFalse(lock.isLocked.value)
        lock.onSystemScreenOpened()
        lock.leaveFor(6.minutes)
        assertTrue(lock.isLocked.value)
    }

    @Test
    fun aPickerThatNeverCoveredTheAppLeavesNothingBehind() = lockTest { lock ->
        lock.open()
        lock.onSystemScreenOpened()
        lock.onSystemScreenClosed()
        lock.onBackground()
        assertTrue(lock.isLocked.value)
    }

    @Test
    fun onlyTheOwnerChangesTheSetting() = lockTest(isEnabled = false) { lock ->
        owner.willAnswer(OwnerCheck.CANCELLED)
        lock.setEnabled(true)
        assertFalse(lock.status.value.isEnabled)

        owner.willAnswer(OwnerCheck.SUCCESS)
        lock.setEnabled(true)
        assertTrue(lock.status.value.isEnabled)
        // Open until the app next leaves the screen.
        assertFalse(lock.isLocked.value)
        lock.onBackground()
        assertTrue(lock.isLocked.value)
    }

    @Test
    fun withoutAScreenLockItCannotBeTurnedOnAndSecretsStayHidden() = lockTest(isEnabled = false) { lock ->
        owner.isAvailable = false
        assertEquals(OwnerCheck.FAILED, lock.setEnabled(true))
        assertFalse(lock.status.value.isEnabled)
        assertEquals(SecretAccess.NO_SCREEN_LOCK, lock.requestSecretAccess(UiText.Plain("Show")))
        assertTrue(owner.reasons.isEmpty())
    }

    @Test
    fun aSecretNeedsTheOwner() = lockTest(isEnabled = false) { lock ->
        owner.willAnswer(OwnerCheck.FAILED)
        assertEquals(SecretAccess.DENIED, lock.requestSecretAccess(UiText.Plain("Show")))
        owner.willAnswer(OwnerCheck.SUCCESS)
        assertEquals(SecretAccess.GRANTED, lock.requestSecretAccess(UiText.Plain("Show")))
    }

    @Test
    fun aRemovedSettingOpensTheApp() = lockTest { lock ->
        preferences.remove(PreferenceKeys.appLockEnabled)
        assertFalse(lock.isLocked.value)
    }

    @Test
    fun theIntervalIsStoredInSeconds() = lockTest { lock ->
        lock.setInterval(AppLockInterval.ONE_HOUR)
        assertEquals(AppLockInterval.ONE_HOUR, lock.status.value.interval)
        assertEquals(listOf(0, 60, 300, 900, 3_600), AppLockInterval.entries.map { it.seconds })
        assertEquals(AppLockInterval.IMMEDIATELY, AppLockInterval.fromSeconds(42))
    }
}
