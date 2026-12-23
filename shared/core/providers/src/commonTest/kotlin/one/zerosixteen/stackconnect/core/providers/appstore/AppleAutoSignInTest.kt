package one.zerosixteen.stackconnect.core.providers.appstore

import io.github.r1b2ns.stackcore.AppleCodeDelivery
import io.github.r1b2ns.stackcore.AppleCodeMethod
import io.github.r1b2ns.stackcore.AppleIdSignInInterface
import io.github.r1b2ns.stackcore.AppleSignInStep
import io.github.r1b2ns.stackcore.AppleTeam
import io.github.r1b2ns.stackcore.StackException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.rustcore.AppleSessionStore
import one.zerosixteen.stackconnect.core.testing.FakePreferenceStore
import one.zerosixteen.stackconnect.core.testing.FakeSecretStore
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class AppleAutoSignInTest {
    private val id = "dana@example.com"
    private val secrets = FakeSecretStore()
    private val preferences = FakePreferenceStore()
    private val sessions = AppleSessionStore(secrets)
    private val passwords = ApplePasswordStore(secrets)
    private val status = AppleSessionStatus(preferences)
    private val isActive = MutableStateFlow(true)
    private val renewed = mutableListOf<String>()
    private val events = mutableListOf<AnalyticsEvent>()
    private val signIn = FakeSignIn()
    private var now = Instant.parse("2026-12-01T10:00:00Z")
    private val clock = object : Clock {
        override fun now() = this@AppleAutoSignInTest.now
    }
    private val needsCode = AppleSignInStep.NeedsCode(emptyList(), emptyList(), 6u, AppleCodeDelivery.TrustedDevices)

    private fun TestScope.sut() = AppleAutoSignIn(
        renewal = AppleSessionRenewal(sessions, passwords, status) { signIn },
        status = status,
        preferences = preferences,
        analytics = object : AnalyticsTracker {
            override fun track(event: AnalyticsEvent) {
                events += event
            }
        },
        host = AppleAutoSignInHost(isActive) { renewed += it },
        clock = clock,
        scope = backgroundScope,
    )

    private suspend fun signedOut() {
        passwords.save(id, "secret")
        status.markExpired(id)
    }

    @Test
    fun aRenewedSessionIsSavedAndSynced() = runTest {
        signedOut()
        val sut = sut()
        assertTrue(sut.handlesExpiry(" DANA@example.com"))

        assertEquals(AppleAutoSignInOutcome.DONE, sut.onExpired(id))

        assertContentEquals(byteArrayOf(1), sessions.read(id))
        assertEquals("secret", passwords.read(id))
        assertFalse(status.isExpired(id))
        assertEquals(listOf(id), renewed)
        assertEquals(emptyMap(), sut.states.value)
        assertEquals("action", events.single().name)
    }

    @Test
    fun nothingHappensWithoutAReason() = runTest {
        val sut = sut()
        passwords.save(id, "secret")
        assertNull(sut.onExpired(id))
        status.markExpired(id)
        passwords.delete(id)
        assertNull(sut.onExpired(id))
        assertFalse(sut.handlesExpiry(id))
        passwords.save(id, "secret")
        isActive.value = false
        assertNull(sut.onExpired(id))
        isActive.value = true
        sut.manualSignInOpened(id)
        sut.manualSignInOpened(id)
        sut.manualSignInClosed(id)
        assertTrue(sut.handlesExpiry(id))
        assertNull(sut.onExpired(id))
        assertEquals(0, signIn.starts)
        sut.manualSignInClosed(id)
        assertEquals(AppleAutoSignInOutcome.DONE, sut.onExpired(id))
    }

    @Test
    fun aCodeIsNotAskedTwiceWhileItCanBeUsed() = runTest {
        signedOut()
        signIn.step = needsCode
        val sut = sut()

        assertEquals(AppleAutoSignInOutcome.NEEDS_CODE, sut.onExpired(id))
        assertEquals(needsCode, sut.challenge(id)?.step)
        assertIs<AppleAutoSignInState.AwaitingCode>(sut.states.value[id])
        assertNull(sut.onExpired(id))

        now += 10.minutes
        assertNull(sut.challenge(id))
        assertEquals(AppleAutoSignInOutcome.NEEDS_CODE, sut.onExpired(id))
        assertEquals(2, signIn.starts)
        assertEquals(emptyList(), renewed)
    }

    @Test
    fun aDismissedCodeWaitsAndARestartDoesNot() = runTest {
        signedOut()
        signIn.step = needsCode
        val sut = sut()
        sut.onExpired(id)
        sut.dismissChallenge(id)
        assertNull(sut.challenge(id))
        assertNull(sut.onExpired(id))
        // The code of a process that ended cannot be typed anywhere.
        assertEquals(AppleAutoSignInOutcome.NEEDS_CODE, sut().onExpired(id))
    }

    @Test
    fun onlyAWrongPasswordIsForgotten() = runTest {
        signedOut()
        val sut = sut()
        signIn.failure = StackException.Http(429u, "slow down")
        assertEquals(AppleAutoSignInOutcome.FAILED, sut.onExpired(id))
        assertEquals("secret", passwords.read(id))
        assertIs<AppError.RateLimited>(sut.lastFailure(id))

        assertNull(sut.onExpired(id))
        now += 60.seconds
        signIn.failure = StackException.InvalidCredentials("wrong")
        assertEquals(AppleAutoSignInOutcome.INVALID_CREDENTIALS, sut.onExpired(id))
        assertNull(passwords.read(id))
        assertNull(sut.onExpired(id))
    }

    @Test
    fun aFailureIsTriedAgainOnReturnToTheApp() = runTest {
        signedOut()
        val sut = sut()
        signIn.failure = StackException.Network("no")
        sut.onExpired(id)
        signIn.failure = null
        sut.onForeground()
        assertEquals(listOf(id), renewed)
    }

    @Test
    fun whatOnlyAPersonCanAcceptFails() = runTest {
        signedOut()
        signIn.step = AppleSignInStep.NeedsAcknowledgement
        val outcome = assertNotNull(sut().onExpired(id))
        assertEquals(AppleAutoSignInOutcome.FAILED, outcome)
        assertTrue(outcome.needsManualSignIn)
        assertEquals("secret", passwords.read(id))
    }

    @Test
    fun triesAtTheSameTimeAreOne() = runTest {
        signedOut()
        val gate = CompletableDeferred<Unit>()
        signIn.gate = gate
        val sut = sut()
        val first = async { sut.onExpired(id) }
        runCurrent()
        assertEquals(AppleAutoSignInState.Reconnecting, sut.states.value[id])
        val second = async { sut.onExpired(id) }
        val screen = async { sut.awaitRunning(id) }
        runCurrent()
        gate.complete(Unit)
        assertEquals(List(3) { AppleAutoSignInOutcome.DONE }, listOf(first.await(), second.await(), screen.await()))
        assertEquals(1, signIn.starts)
    }

    @Test
    fun anExpiredSessionStartsIt() = runTest {
        passwords.save(id, "secret")
        sut().start()
        runCurrent()
        status.markExpired(id)
        runCurrent()
        assertEquals(listOf(id), renewed)
    }

    @Test
    fun aSessionIsReleasedWithItsLastAccount() = runTest {
        signedOut()
        sessions.write(id, byteArrayOf(1))
        val references = AppleSessionReferences(secrets, sessions, passwords, status)
        assertEquals(id, references.suggested("a", listOf("a")))
        references.releaseIfUnused(id, emptyList())
        assertNull(sessions.read(id))
        assertNull(passwords.read(id))
        assertFalse(status.isExpired(id))
    }

    private class FakeSignIn : AppleIdSignInInterface {
        var step: AppleSignInStep = AppleSignInStep.Done(emptyList())
        var failure: Exception? = null
        var gate: CompletableDeferred<Unit>? = null
        var starts = 0

        override suspend fun start(email: String, password: String): AppleSignInStep {
            starts++
            gate?.await()
            failure?.let { throw it }
            return step
        }

        override suspend fun finish() = byteArrayOf(1)

        override suspend fun requestSms(phoneId: ULong) = step

        override suspend fun submitCode(code: String, method: AppleCodeMethod) = step

        override suspend fun teams(): List<AppleTeam> = emptyList()
    }
}
