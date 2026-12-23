package one.zerosixteen.stackconnect.core.push.relay

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.security.GeneralSecurityException
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.ProviderException
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.UUID
import kotlin.io.encoding.Base64

/** P-256 keys that only sign, and never leave the Android Keystore. */
internal class KeystoreDeviceKeys(private val io: CoroutineDispatcher) : DeviceKeys {
    override suspend fun create(): DevicePublicKey = withContext(io) {
        val alias = PREFIX + UUID.randomUUID()
        try {
            DevicePublicKey(alias, Base64.encode(generate(alias).public.encoded))
        } catch (error: GeneralSecurityException) {
            throw DeviceKeyLost(error)
        } catch (error: ProviderException) {
            throw DeviceKeyLost(error)
        }
    }

    /** The separate security chip is slower and not on every phone: the secure area of the processor is enough. */
    private fun generate(alias: String): KeyPair {
        val generator = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, KEYSTORE)
        generator.initialize(
            KeyGenParameterSpec
                .Builder(alias, KeyProperties.PURPOSE_SIGN)
                .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
                .setDigests(KeyProperties.DIGEST_SHA256)
                .build(),
        )
        return generator.generateKeyPair()
    }

    override suspend fun sign(alias: String, data: ByteArray): ByteArray = withContext(io) {
        try {
            val key = keyStore().getKey(alias, null) as? PrivateKey ?: throw DeviceKeyLost()
            Signature.getInstance("SHA256withECDSA").run {
                initSign(key)
                update(data)
                sign()
            }
        } catch (error: GeneralSecurityException) {
            throw DeviceKeyLost(error)
        } catch (error: ProviderException) {
            throw DeviceKeyLost(error)
        }
    }

    override suspend fun delete(alias: String) = withContext(io) {
        try {
            keyStore().deleteEntry(alias)
        } catch (_: GeneralSecurityException) {
            // Nothing uses it any more.
        }
    }

    private fun keyStore(): KeyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val PREFIX = "push-relay."
    }
}
