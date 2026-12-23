package one.zerosixteen.stackconnect.feature.authenticator

import one.zerosixteen.stackconnect.core.model.OtpAlgorithm
import one.zerosixteen.stackconnect.feature.authenticator.otp.OneTimePassword
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class OneTimePasswordTest {
    private fun ascii(length: Int) = "1234567890".repeat(7).take(length).encodeToByteArray()

    @Test
    fun theVectorsOfRfc4226() {
        val expected = listOf("755224", "287082", "359152", "969429", "338314", "254676", "287922", "162583", "399871", "520489")

        assertEquals(expected, expected.indices.map { OneTimePassword.hotp(ascii(20), it.toLong(), OtpAlgorithm.SHA1, 6) })
    }

    @Test
    fun theVectorsOfRfc6238() {
        val vectors = mapOf(
            59L to listOf("94287082", "46119246", "90693936"),
            1_111_111_109L to listOf("07081804", "68084774", "25091201"),
            1_111_111_111L to listOf("14050471", "67062674", "99943326"),
            1_234_567_890L to listOf("89005924", "91819424", "93441116"),
            2_000_000_000L to listOf("69279037", "90698825", "38618901"),
            20_000_000_000L to listOf("65353130", "77737706", "47863826"),
        )
        // The reference code of the RFC uses a longer key for each longer hash.
        val keys = mapOf(OtpAlgorithm.SHA1 to 20, OtpAlgorithm.SHA256 to 32, OtpAlgorithm.SHA512 to 64)

        vectors.forEach { (seconds, codes) ->
            val now = Instant.fromEpochSeconds(seconds)
            assertEquals(codes, keys.map { (algorithm, size) -> OneTimePassword.totp(ascii(size), now, algorithm, 8, 30) }, "$seconds")
        }
    }

    @Test
    fun aCodeKeepsItsLeadingZeros() {
        assertEquals("081804", OneTimePassword.totp(ascii(20), Instant.fromEpochSeconds(1_111_111_109), OtpAlgorithm.SHA1, 6, 30))
    }

    @Test
    fun theSecondsLeftNeverReachZero() {
        fun left(millis: Long, period: Int = 30) = OneTimePassword.secondsLeft(Instant.fromEpochMilliseconds(millis), period)

        assertEquals(30, left(0))
        assertEquals(30, left(999))
        assertEquals(29, left(1_000))
        assertEquals(1, left(29_000))
        assertEquals(1, left(29_999))
        assertEquals(30, left(30_000))
        assertEquals(31, left(29_000, period = 60))
    }

    @Test
    fun theCounterChangesWithThePeriod() {
        fun counter(millis: Long, period: Int) = OneTimePassword.counter(Instant.fromEpochMilliseconds(millis), period)

        assertEquals(0, counter(29_999, 30))
        assertEquals(1, counter(30_000, 30))
        assertEquals(0, counter(30_000, 60))
        assertEquals(0, counter(-5_000, 30))
    }
}
