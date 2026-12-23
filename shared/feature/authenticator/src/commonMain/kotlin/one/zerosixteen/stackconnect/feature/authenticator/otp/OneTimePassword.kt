package one.zerosixteen.stackconnect.feature.authenticator.otp

import one.zerosixteen.stackconnect.core.model.OtpAlgorithm
import java.nio.ByteBuffer
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.time.Instant

/** The codes of RFC 6238 (from the time) and RFC 4226 (from a counter). Pure: the caller says what time it is. */
internal object OneTimePassword {
    val supportedDigits = listOf(6, 8)

    fun totp(secret: ByteArray, now: Instant, algorithm: OtpAlgorithm, digits: Int, period: Int): String =
        hotp(secret, counter(now, period), algorithm, digits)

    /** HMAC of the counter, cut down to [digits] as in RFC 4226 §5.3. */
    fun hotp(secret: ByteArray, counter: Long, algorithm: OtpAlgorithm, digits: Int): String {
        val name = when (algorithm) {
            OtpAlgorithm.SHA1 -> "HmacSHA1"
            OtpAlgorithm.SHA256 -> "HmacSHA256"
            OtpAlgorithm.SHA512 -> "HmacSHA512"
        }
        val mac = Mac.getInstance(name).run {
            init(SecretKeySpec(secret, name))
            doFinal(ByteBuffer.allocate(Long.SIZE_BYTES).putLong(counter).array())
        }
        val offset = mac.last().toInt() and 0x0F
        val number = ByteBuffer.wrap(mac, offset, Int.SIZE_BYTES).int and Int.MAX_VALUE
        var modulo = 1L
        repeat(digits) { modulo *= DECIMAL }
        return (number % modulo).toString().padStart(digits, '0')
    }

    /** Which period since 1970 [now] is in: a code lasts for as long as this does. */
    fun counter(now: Instant, period: Int): Long = now.toEpochMilliseconds().coerceAtLeast(0) / periodMillis(period)

    /** Whole seconds the code is still good for, never 0. */
    fun secondsLeft(now: Instant, period: Int): Int {
        val left = periodMillis(period) - now.toEpochMilliseconds().mod(periodMillis(period))
        return ((left + MILLIS - 1) / MILLIS).toInt()
    }

    private fun periodMillis(period: Int): Long = period.coerceAtLeast(1) * MILLIS

    private const val DECIMAL = 10L
    private const val MILLIS = 1_000L
}

internal val OtpAlgorithm.displayName: String get() = raw.replace("SHA", "SHA-")
