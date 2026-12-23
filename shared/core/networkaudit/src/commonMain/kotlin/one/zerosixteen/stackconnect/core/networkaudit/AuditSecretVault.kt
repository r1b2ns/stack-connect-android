package one.zerosixteen.stackconnect.core.networkaudit

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.secrets.SecretKeys
import one.zerosixteen.stackconnect.core.secrets.SecretRead
import one.zerosixteen.stackconnect.core.secrets.SecretStore
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.io.encoding.Base64

/** Encrypts the secret headers of an event with a key of their own (AES-256-GCM), so the log's files never hold one. */
class AuditSecretVault(private val secrets: SecretStore) {
    private val mutex = Mutex()

    suspend fun seal(values: Map<String, String>): String? {
        if (values.isEmpty()) return null
        val key = key(createIfMissing = true) ?: return null
        val nonce = ByteArray(NONCE_BYTES).also(SecureRandom()::nextBytes)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, nonce))
        return Base64.encode(nonce + cipher.doFinal(Json.encodeToString(values).encodeToByteArray()))
    }

    /** `null` when the key is gone: the log was deleted, or it comes from another device. */
    suspend fun open(sealed: String): Map<String, String>? {
        val key = key(createIfMissing = false) ?: return null
        return try {
            val bytes = Base64.decode(sealed)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, bytes, 0, NONCE_BYTES))
            Json.decodeFromString(cipher.doFinal(bytes, NONCE_BYTES, bytes.size - NONCE_BYTES).decodeToString())
        } catch (_: GeneralSecurityException) {
            null
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    suspend fun destroyKey() = mutex.withLock { secrets.delete(SecretKeys.NETWORK_AUDIT_SECRETS_KEY) }

    private suspend fun key(createIfMissing: Boolean): SecretKeySpec? = mutex.withLock {
        when (val read = secrets.read(SecretKeys.NETWORK_AUDIT_SECRETS_KEY)) {
            is SecretRead.Found -> SecretKeySpec(Base64.decode(read.value), "AES")

            is SecretRead.Missing -> if (createIfMissing) create() else null

            is SecretRead.Unreadable -> when (read.reason) {
                // A locked store must not get a second key: the events of the first one would become unreadable.
                SecretRead.Reason.LOCKED -> null

                // They already are.
                SecretRead.Reason.LOST -> if (createIfMissing) create() else null
            }
        }
    }

    private suspend fun create(): SecretKeySpec? = try {
        val bytes = ByteArray(KEY_BYTES).also(SecureRandom()::nextBytes)
        secrets.write(SecretKeys.NETWORK_AUDIT_SECRETS_KEY, Base64.encode(bytes))
        SecretKeySpec(bytes, "AES")
    } catch (error: AppError.Storage) {
        StackLog.tag("NetworkAudit").w { "The key of the audit secrets could not be saved: ${error.cause?.let { it::class.simpleName }}" }
        null
    }

    private companion object {
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val KEY_BYTES = 32
        const val NONCE_BYTES = 12
        const val TAG_BITS = 128
    }
}
