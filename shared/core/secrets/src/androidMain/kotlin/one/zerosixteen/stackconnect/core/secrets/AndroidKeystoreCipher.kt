package one.zerosixteen.stackconnect.core.secrets

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.security.keystore.StrongBoxUnavailableException
import android.security.keystore.UserNotAuthenticatedException
import java.security.GeneralSecurityException
import java.security.InvalidKeyException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** AES-256-GCM with a key that never leaves the Android Keystore. Output: random IV, then ciphertext and tag. */
class AndroidKeystoreCipher(
    private val protection: SecretProtection,
    private val isDeviceLocked: () -> Boolean,
    private val alias: String = "stackconnect.secrets.${protection.name.lowercase()}",
) : SecretCipher {
    override fun encrypt(name: String, plain: ByteArray): ByteArray = translatingLock {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, existingKey() ?: createKey())
        cipher.updateAAD(name.encodeToByteArray())
        cipher.iv + cipher.doFinal(plain)
    }

    override fun decrypt(name: String, sealed: ByteArray): ByteArray = translatingLock {
        val key = existingKey() ?: throw GeneralSecurityException("The key no longer exists")
        if (sealed.size <= IV_BYTES) throw GeneralSecurityException("The value is damaged")
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, sealed, 0, IV_BYTES))
        cipher.updateAAD(name.encodeToByteArray())
        cipher.doFinal(sealed, IV_BYTES, sealed.size - IV_BYTES)
    }

    private fun <T> translatingLock(block: () -> T): T = try {
        block()
    } catch (invalidated: KeyPermanentlyInvalidatedException) {
        throw invalidated
    } catch (locked: UserNotAuthenticatedException) {
        throw SecretLockedException(locked)
    } catch (invalid: InvalidKeyException) {
        // How a key that needs an unlocked device fails while the device is locked.
        if (protection == SecretProtection.WHEN_UNLOCKED && isDeviceLocked()) throw SecretLockedException(invalid)
        throw invalid
    }

    private fun existingKey(): SecretKey? =
        KeyStore.getInstance(PROVIDER).apply { load(null) }.getKey(alias, null) as? SecretKey

    private fun createKey(): SecretKey = synchronized(lock) {
        existingKey() ?: if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                generate(strongBox = true)
            } catch (_: StrongBoxUnavailableException) {
                generate(strongBox = false)
            }
        } else {
            generate(strongBox = false)
        }
    }

    private fun generate(strongBox: Boolean): SecretKey {
        val spec = KeyGenParameterSpec
            .Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(KEY_BITS)
            .setUserAuthenticationRequired(false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            spec.setIsStrongBoxBacked(strongBox)
            spec.setUnlockedDeviceRequired(protection == SecretProtection.WHEN_UNLOCKED)
        }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER).run {
            init(spec.build())
            generateKey()
        }
    }

    private companion object {
        const val PROVIDER = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val KEY_BITS = 256
        const val TAG_BITS = 128
        const val IV_BYTES = 12
        val lock = Any()
    }
}
