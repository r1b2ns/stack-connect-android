package one.zerosixteen.stackconnect.core.secrets

import java.security.GeneralSecurityException
import java.security.InvalidKeyException
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class KeyRingCipherTest {
    private val ring = FakeRing()
    private val cipher = KeyRingCipher(ring)
    private val plain = "value".encodeToByteArray()

    private class FakeRing : KeyRing {
        val keys = mutableListOf<SecretKey>()
        val broken = mutableMapOf<Int, KeyRing.Failure>()

        private class Broken(val number: Int) : InvalidKeyException()

        override fun newest(): Int = keys.size

        override fun key(number: Int): SecretKey? = if (number in broken) throw Broken(number) else keys.getOrNull(number - 1)

        override fun create(number: Int): SecretKey {
            assertEquals(keys.size + 1, number)
            return SecretKeySpec(Random.nextBytes(32), "AES").also(keys::add)
        }

        override fun reasonOf(failure: Exception) = (failure as? Broken)?.let { broken[it.number] } ?: KeyRing.Failure.UNUSABLE
    }

    @Test
    fun oneKeyIsEnough() {
        val first = cipher.encrypt("a", plain)
        val second = cipher.encrypt("a", plain)

        assertContentEquals(plain, cipher.decrypt("a", first))
        assertContentEquals(plain, cipher.decrypt("a", second))
        assertEquals(1, ring.keys.size)
    }

    @Test
    fun aKeyThatCannotBeUsedDoesNotStopTheNextValue() {
        val old = cipher.encrypt("a", plain)
        ring.broken[1] = KeyRing.Failure.UNUSABLE

        val new = cipher.encrypt("a", plain)

        assertContentEquals(plain, cipher.decrypt("a", new))
        assertEquals(2, ring.keys.size)
        assertFailsWith<GeneralSecurityException> { cipher.decrypt("a", old) }
        // It was only for a while: what it sealed is still there.
        ring.broken.clear()
        assertContentEquals(plain, cipher.decrypt("a", old))
    }

    @Test
    fun aKeyThatWorksLaterIsNotReplacedAndItsValuesAreNotLost() {
        val sealed = cipher.encrypt("a", plain)
        for (reason in listOf(KeyRing.Failure.LOCKED, KeyRing.Failure.TRANSIENT)) {
            ring.broken[1] = reason

            assertFailsWith<Exception> { cipher.encrypt("a", plain) }
            assertFailsWith<SecretLockedException> { cipher.decrypt("a", sealed) }
        }
        assertEquals(1, ring.keys.size)
    }

    @Test
    fun aStoreThatIsBrokenDoesNotFillUpWithKeys() {
        repeat(20) { round ->
            val _ = runCatching { cipher.encrypt("a", plain) }
            ring.broken[ring.keys.size] = KeyRing.Failure.UNUSABLE
            assertEquals(minOf(round + 1, 8), ring.keys.size)
        }
    }

    @Test
    fun withoutAKeyOrWithADamagedValueNothingOpens() {
        assertFailsWith<GeneralSecurityException> { cipher.decrypt("a", ByteArray(40)) }
        val sealed = cipher.encrypt("a", plain)
        assertFailsWith<GeneralSecurityException> { cipher.decrypt("b", sealed) }
        assertFailsWith<GeneralSecurityException> { cipher.decrypt("a", ByteArray(3)) }
    }
}
