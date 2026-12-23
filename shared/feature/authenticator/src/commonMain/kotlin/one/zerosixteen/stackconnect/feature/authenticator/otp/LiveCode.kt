package one.zerosixteen.stackconnect.feature.authenticator.otp

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import one.zerosixteen.stackconnect.core.model.AuthenticatorAccount
import one.zerosixteen.stackconnect.core.secrets.Base32
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

/** How long the codes of one period are still good for. */
@Immutable
data class Countdown(val secondsLeft: Int, val period: Int) {
    val progress: Float get() = (secondsLeft / period.toFloat()).coerceIn(0f, 1f)
    val isEnding: Boolean get() = secondsLeft <= ENDING_SECONDS

    private companion object {
        const val ENDING_SECONDS = 5
    }
}

/** What shows of a code at a moment. A hidden one is not in here at all: [text] has only its length. */
@Immutable
data class LiveCode(val text: String, val isHidden: Boolean, val countdown: Countdown) {
    override fun toString(): String = "LiveCode(…, $countdown)"
}

/** The time now, then at the start of every second. One for a whole screen, and only while that is visible. */
internal fun Clock.everySecond(): Flow<Instant> = flow {
    while (true) {
        val now = now()
        emit(now)
        delay((MILLIS - now.toEpochMilliseconds().mod(MILLIS)).milliseconds)
    }
}

internal fun AuthenticatorAccount.countdown(now: Instant) = Countdown(OneTimePassword.secondsLeft(now, period), period)

internal fun AuthenticatorAccount.counter(now: Instant): Long = OneTimePassword.counter(now, period)

/** `null` for a key that is no Base32, which only a damaged backup can bring. */
internal fun AuthenticatorAccount.code(now: Instant): String? =
    Base32.decodeOrNull(secret)?.let { OneTimePassword.totp(it, now, algorithm, digits, period) }

internal fun AuthenticatorAccount.live(now: Instant, isHidden: Boolean): LiveCode {
    val code = if (isHidden) null else code(now)
    return LiveCode(code ?: "0".repeat(digits), isHidden = code == null, countdown(now))
}

/** The service, or the login when there is no service. */
internal val AuthenticatorAccount.displayName: String get() = issuer.ifEmpty { accountName }

private const val MILLIS = 1_000L
