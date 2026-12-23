package one.zerosixteen.stackconnect.core.secrets

import java.security.GeneralSecurityException
import java.security.ProviderException
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Where the keys are. They have numbers from 1: a new one is only made when the newest cannot be used any more. */
internal interface KeyRing {
    /** 0 without any key. */
    fun newest(): Int

    fun key(number: Int): SecretKey?

    fun create(number: Int): SecretKey

    /** What it means that a key did not work. */
    fun reasonOf(failure: Exception): Failure

    enum class Failure {
        /** The device is locked, which it soon will not be. */
        LOCKED,

        /** The system is busy: the same key works later. */
        TRANSIENT,

        UNUSABLE,
    }

    companion object {
        /** A store that is broken for good must not fill up with keys. */
        const val MAX_KEYS = 8
    }
}

/**
 * AES-256-GCM. Output: random IV, then ciphertext and tag. A key that the system no longer lets the app use (it happens
 * after changes to the screen lock and on some updates) must not keep the user from saving credentials again: the next
 * value gets a new key. The old ones stay, for values that they may still open.
 */
internal class KeyRingCipher(private val keys: KeyRing) : SecretCipher {
    override fun encrypt(name: String, plain: ByteArray): ByteArray = synchronized(lock) {
        val newest = keys.newest()
        if (newest == 0) return@synchronized seal(keys.create(1), name, plain)
        val failure = try {
            return@synchronized seal(keys.key(newest) ?: throw GeneralSecurityException(NO_KEY), name, plain)
        } catch (error: GeneralSecurityException) {
            error
        } catch (error: ProviderException) {
            error
        }
        when (keys.reasonOf(failure)) {
            KeyRing.Failure.LOCKED -> throw SecretLockedException(failure)
            KeyRing.Failure.TRANSIENT -> throw failure
            KeyRing.Failure.UNUSABLE -> if (newest < KeyRing.MAX_KEYS) seal(keys.create(newest + 1), name, plain) else throw failure
        }
    }

    private fun seal(key: SecretKey, name: String, plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        cipher.updateAAD(name.encodeToByteArray())
        return cipher.iv + cipher.doFinal(plain)
    }

    override fun decrypt(name: String, sealed: ByteArray): ByteArray {
        if (sealed.size <= IV_BYTES) throw GeneralSecurityException("The value is damaged")
        val failures = mutableListOf<Exception>()
        for (number in keys.newest() downTo 1) {
            try {
                return open(keys.key(number) ?: continue, name, sealed)
            } catch (error: GeneralSecurityException) {
                failures += error
            } catch (error: ProviderException) {
                failures += error
            }
        }
        // As long as one key may still open it, the value is not lost.
        val notNow = failures.firstOrNull { keys.reasonOf(it) != KeyRing.Failure.UNUSABLE }
        if (notNow != null) throw SecretLockedException(notNow)
        throw failures.firstOrNull() ?: GeneralSecurityException(NO_KEY)
    }

    private fun open(key: SecretKey, name: String, sealed: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, sealed, 0, IV_BYTES))
        cipher.updateAAD(name.encodeToByteArray())
        return cipher.doFinal(sealed, IV_BYTES, sealed.size - IV_BYTES)
    }

    private companion object {
        const val NO_KEY = "The key no longer exists"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val TAG_BITS = 128
        const val IV_BYTES = 12
        val lock = Any()
    }
}
