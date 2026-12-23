package one.zerosixteen.stackconnect.core.providers.appstore

import io.github.r1b2ns.stackcore.AppleCodeDelivery
import io.github.r1b2ns.stackcore.AppleIdSignInInterface
import io.github.r1b2ns.stackcore.AppleSignInStep
import io.github.r1b2ns.stackcore.StackException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsResult
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.common.toAppError
import one.zerosixteen.stackconnect.core.model.StackJson
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.preferences.get
import one.zerosixteen.stackconnect.core.providers.errorCategory
import one.zerosixteen.stackconnect.core.rustcore.toAppError
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** What the automatic sign-in of an Apple ID is doing. */
sealed interface AppleAutoSignInState {
    data object Reconnecting : AppleAutoSignInState

    /** Apple asked for a code: the sign-in screen takes over with [challenge]. */
    data class AwaitingCode(val challenge: AppleSignInChallenge) : AppleAutoSignInState
}

/** A sign-in that waits for its code. */
class AppleSignInChallenge(
    val appleId: String,
    val signIn: AppleIdSignInInterface,
    val step: AppleSignInStep.NeedsCode,
    val createdAt: Instant,
) {
    val delivery: AppleCodeDelivery get() = step.delivery
}

enum class AppleAutoSignInOutcome(val analyticsValue: String) {
    DONE("done"),
    NEEDS_CODE("needs_code"),
    INVALID_CREDENTIALS("invalid_credentials"),
    FAILED("failed"),
    ;

    val needsManualSignIn: Boolean get() = this == INVALID_CREDENTIALS || this == FAILED
}

/** What the policy needs from outside. */
data class AppleAutoSignInHost(
    val isAppActive: StateFlow<Boolean>,
    /** The accounts of a renewed Apple ID sync now, whatever screen is open. */
    val onRenewed: (appleId: String) -> Unit,
)

/**
 * Signs an Apple ID in again with its saved password when its session ends. Apple may send a code to the user's
 * devices for each try, so tries are rare: only with the app in front, never over an open sign-in, one at a time for
 * an Apple ID, a minute after a failure (or on return to the app), and after a code was asked only when that code is
 * no longer usable.
 */
@Suppress("LongParameterList", "TooManyFunctions")
class AppleAutoSignIn(
    private val renewal: AppleSessionRenewal,
    private val status: AppleSessionStatus,
    private val preferences: PreferenceStore,
    private val analytics: AnalyticsTracker,
    private val host: AppleAutoSignInHost,
    private val clock: Clock,
    private val scope: CoroutineScope,
) {
    private val log = StackLog.tag("AppleSession")
    private val mutex = Mutex()
    private val running = mutableMapOf<String, Deferred<Attempt>>()
    private val dismissedChallenges = mutableSetOf<String>()
    private val openSignIns = mutableMapOf<String, Int>()
    private val failures = mutableMapOf<String, AppError>()
    private val current = MutableStateFlow<Map<String, AppleAutoSignInState>>(emptyMap())

    /** By normalized Apple ID; absent while nothing happens. */
    val states: StateFlow<Map<String, AppleAutoSignInState>> = current.asStateFlow()

    private val renewals = MutableSharedFlow<String>(extraBufferCapacity = 1)

    /** Each Apple ID the app just signed in again by itself. */
    val renewed: SharedFlow<String> = renewals.asSharedFlow()

    fun start() {
        scope.launch { status.expired.collect { launch { onExpired(it) } } }
        scope.launch {
            host.isAppActive.filter { it }.collect { launch { onForeground() } }
        }
        scope.launch { status.expiredAppleIds.collect { forgetRecovered(it) } }
    }

    /** The unexpired challenge of an Apple ID that is still signed out. */
    suspend fun challenge(appleId: String): AppleSignInChallenge? = mutex.withLock { liveChallenge(normalizeAppleId(appleId)) }

    /** The user closed the code screen: no new code is sent until this one is too old. */
    suspend fun dismissChallenge(appleId: String) = mutex.withLock {
        val id = normalizeAppleId(appleId)
        if (current.value[id] is AppleAutoSignInState.AwaitingCode) {
            current.update { it - id }
            dismissedChallenges += id
        }
    }

    /** Whether the user needs no prompt: it is being handled, or is about to be. */
    suspend fun handlesExpiry(appleId: String): Boolean {
        val id = normalizeAppleId(appleId)
        val isBusy = mutex.withLock { id in running || liveChallenge(id) != null || id in openSignIns }
        return isBusy || (isDue(id, Trigger.EXPIRY) && renewal.passwords.has(id))
    }

    /** `null` when there was no try. */
    suspend fun onExpired(appleId: String): AppleAutoSignInOutcome? = tryIfDue(normalizeAppleId(appleId), Trigger.EXPIRY)

    suspend fun onForeground() = coroutineScope {
        val expired = status.currentlyExpired()
        forgetRecovered(expired)
        expired.map { async { tryIfDue(it, Trigger.FOREGROUND) } }.awaitAll()
        Unit
    }

    /** Waits for the try that is running, so the sign-in screen does not start a second one. */
    suspend fun awaitRunning(appleId: String): AppleAutoSignInOutcome? =
        mutex.withLock { running[normalizeAppleId(appleId)] }?.await()?.outcome

    suspend fun lastFailure(appleId: String): AppError? = mutex.withLock { failures[normalizeAppleId(appleId)] }

    /** Between these two calls the sign-in screen is open for this Apple ID. */
    suspend fun manualSignInOpened(appleId: String) = mutex.withLock {
        val id = normalizeAppleId(appleId)
        openSignIns[id] = (openSignIns[id] ?: 0) + 1
    }

    suspend fun manualSignInClosed(appleId: String) = mutex.withLock {
        val id = normalizeAppleId(appleId)
        val left = (openSignIns[id] ?: 0) - 1
        if (left > 0) openSignIns[id] = left else openSignIns -= id
    }

    private suspend fun tryIfDue(id: String, trigger: Trigger): AppleAutoSignInOutcome? {
        mutex.withLock { running[id] }?.let { return it.await().outcome }
        val password = if (status.isExpired(id) && isDue(id, trigger) && host.isAppActive.value) renewal.passwords.read(id) else null
        val attempt = password?.let { start(id, it) } ?: return null
        return attempt.await().outcome
    }

    private suspend fun start(id: String, password: String): Deferred<Attempt>? = mutex.withLock {
        running[id] ?: if (id in openSignIns) {
            null
        } else {
            current.update { it + (id to AppleAutoSignInState.Reconnecting) }
            scope.async { attempt(id, password).also { finish(id, it) } }.also { running[id] = it }
        }
    }

    private suspend fun finish(id: String, attempt: Attempt) {
        record(attempt.outcome, id)
        mutex.withLock {
            running -= id
            attempt.error?.let { failures[id] = it } ?: failures.remove(id)
            current.update { states ->
                if (attempt.challenge == null) states - id else states + (id to AppleAutoSignInState.AwaitingCode(attempt.challenge))
            }
            if (attempt.challenge != null) dismissedChallenges -= id
        }
        track(attempt)
        log.i { "The automatic sign-in ended: ${attempt.outcome.analyticsValue}" }
        if (attempt.outcome == AppleAutoSignInOutcome.DONE) {
            renewals.emit(id)
            host.onRenewed(id)
        }
    }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun attempt(id: String, password: String): Attempt = try {
        val signIn = renewal.begin(reusingSessionOf = id)
        when (val step = signIn.start(id, password)) {
            is AppleSignInStep.Done -> {
                renewal.store(signIn, id, password, savesPassword = true)
                Attempt(AppleAutoSignInOutcome.DONE)
            }

            is AppleSignInStep.NeedsCode -> {
                Attempt(AppleAutoSignInOutcome.NEEDS_CODE, challenge = AppleSignInChallenge(id, signIn, step, clock.now()))
            }

            // Only a person can read and accept what Apple shows there.
            is AppleSignInStep.NeedsAcknowledgement -> {
                Attempt(AppleAutoSignInOutcome.FAILED, AnalyticsErrorCategory.FORBIDDEN)
            }
        }
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (error: Exception) {
        failed(id, error)
    }

    private suspend fun failed(id: String, error: Exception): Attempt {
        val appError = (error as? StackException)?.toAppError() ?: error.toAppError()
        // The only failure that says the saved password is of no use.
        return if (AppleSessionRenewal.failureOf(error) == AppleSessionRenewal.Failure.WRONG_PASSWORD) {
            renewal.passwords.delete(id)
            Attempt(AppleAutoSignInOutcome.INVALID_CREDENTIALS, AnalyticsErrorCategory.INVALID_CREDENTIALS, appError)
        } else {
            Attempt(AppleAutoSignInOutcome.FAILED, appError.errorCategory, appError)
        }
    }

    private suspend fun isDue(id: String, trigger: Trigger): Boolean {
        val hasChallenge = mutex.withLock { liveChallenge(id) != null }
        if (hasChallenge) return false
        val record = records()[id] ?: return true
        val age = clock.now() - Instant.fromEpochMilliseconds(record.at)
        return when (record.outcome) {
            Record.Outcome.FAILED -> trigger == Trigger.FOREGROUND || age >= failureRetry
            Record.Outcome.NEEDS_CODE -> age >= challengeLifetime || mutex.withLock { id !in dismissedChallenges }
        }
    }

    /** Call with the lock. */
    private suspend fun liveChallenge(id: String): AppleSignInChallenge? {
        val challenge = (current.value[id] as? AppleAutoSignInState.AwaitingCode)?.challenge ?: return null
        if (clock.now() - challenge.createdAt < challengeLifetime && status.isExpired(id)) return challenge
        current.update { it - id }
        return null
    }

    private suspend fun forgetRecovered(expired: Set<String>) {
        if (records().keys.any { it !in expired }) updateRecords { all -> all.filterKeys { it in expired } }
        mutex.withLock {
            current.update { states -> states.filter { (id, state) -> id in expired || state is AppleAutoSignInState.Reconnecting } }
            dismissedChallenges.retainAll(expired)
        }
    }

    private suspend fun record(outcome: AppleAutoSignInOutcome, id: String) = updateRecords { all ->
        val now = clock.now().toEpochMilliseconds()
        when (outcome) {
            AppleAutoSignInOutcome.FAILED -> all + (id to Record(Record.Outcome.FAILED, now))
            AppleAutoSignInOutcome.NEEDS_CODE -> all + (id to Record(Record.Outcome.NEEDS_CODE, now))
            AppleAutoSignInOutcome.DONE, AppleAutoSignInOutcome.INVALID_CREDENTIALS -> all - id
        }
    }

    private suspend fun records(): Map<String, Record> = decode(preferences.get(PreferenceKeys.appleAutoReauthAttempts))

    private suspend fun updateRecords(change: (Map<String, Record>) -> Map<String, Record>) =
        preferences.update(PreferenceKeys.appleAutoReauthAttempts) { StackJson.encodeToString(change(decode(it))) }

    private fun decode(json: String): Map<String, Record> = try {
        if (json.isEmpty()) emptyMap() else StackJson.decodeFromString(json)
    } catch (_: SerializationException) {
        emptyMap()
    }

    private fun track(attempt: Attempt) {
        val result = when (attempt.outcome) {
            AppleAutoSignInOutcome.DONE -> AnalyticsResult.SUCCESS
            AppleAutoSignInOutcome.NEEDS_CODE -> AnalyticsResult.PENDING
            AppleAutoSignInOutcome.INVALID_CREDENTIALS, AppleAutoSignInOutcome.FAILED -> AnalyticsResult.FAILURE
        }
        val parameters = buildMap {
            put(AnalyticsParameterKey.OUTCOME, attempt.outcome.analyticsValue.analytics)
            attempt.category?.let { put(AnalyticsParameterKey.ERROR_CATEGORY, it.value.analytics) }
        }
        analytics.track(AnalyticsEvent.action(AnalyticsAction.APPLE_SESSION_AUTO_REAUTH, result, screen = null, details = parameters))
    }

    private enum class Trigger { EXPIRY, FOREGROUND }

    private class Attempt(
        val outcome: AppleAutoSignInOutcome,
        val category: AnalyticsErrorCategory? = null,
        val error: AppError? = null,
        val challenge: AppleSignInChallenge? = null,
    )

    @Serializable
    private data class Record(val outcome: Outcome, val at: Long) {
        enum class Outcome { FAILED, NEEDS_CODE }
    }

    private companion object {
        val challengeLifetime = 10.minutes
        val failureRetry = 60.seconds
    }
}
