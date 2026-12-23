package one.zerosixteen.stackconnect.core.secrets

import android.os.Build
import android.security.KeyStoreException
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.security.keystore.UserNotAuthenticatedException
import java.security.InvalidKeyException
import java.security.KeyStore
import java.security.ProviderException
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/** Encrypts with keys that never leave the Android Keystore. */
class AndroidKeystoreCipher(
    protection: SecretProtection,
    isDeviceLocked: () -> Boolean,
    alias: String = "stackconnect.secrets.${protection.name.lowercase()}",
) : SecretCipher by KeyRingCipher(AndroidKeyRing(alias, protection, isDeviceLocked))

private class AndroidKeyRing(
    private val alias: String,
    private val protection: SecretProtection,
    private val isDeviceLocked: () -> Boolean,
) : KeyRing {
    private fun store() = KeyStore.getInstance(PROVIDER).apply { load(null) }

    private fun alias(number: Int) = if (number == 1) alias else "$alias.$number"

    override fun newest(): Int {
        val store = store()
        return generateSequence(1) { it + 1 }.takeWhile { store.containsAlias(alias(it)) }.lastOrNull() ?: 0
    }

    override fun key(number: Int): SecretKey? = store().getKey(alias(number), null) as? SecretKey

    override fun reasonOf(failure: Exception): KeyRing.Failure = when {
        failure is KeyPermanentlyInvalidatedException -> KeyRing.Failure.UNUSABLE

        failure is UserNotAuthenticatedException -> KeyRing.Failure.LOCKED

        // How a key that needs an unlocked device fails while the device is locked.
        failure is InvalidKeyException && protection == SecretProtection.WHEN_UNLOCKED && isDeviceLocked() -> KeyRing.Failure.LOCKED

        failure.isTransient() -> KeyRing.Failure.TRANSIENT

        else -> KeyRing.Failure.UNUSABLE
    }

    private fun Exception.isTransient(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        generateSequence<Throwable>(this) { it.cause }.take(MAX_CAUSES).any { it is KeyStoreException && it.isTransientFailure }

    override fun create(number: Int): SecretKey = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        try {
            generate(number, strongBox = true)
        } catch (_: ProviderException) {
            // Without the chip a `StrongBoxUnavailableException`. Some chips fail in their own way.
            generate(number, strongBox = false)
        }
    } else {
        generate(number, strongBox = false)
    }

    private fun generate(number: Int, strongBox: Boolean): SecretKey {
        val spec = KeyGenParameterSpec
            .Builder(alias(number), KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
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
        const val KEY_BITS = 256
        const val MAX_CAUSES = 8
    }
}
