package one.zerosixteen.stackconnect.core.secrets

import androidx.datastore.core.DataStore
import androidx.datastore.core.IOException
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.StackLog
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.cancellation.CancellationException
import kotlin.io.encoding.Base64

/** Seals one value. [name] is authenticated with it, so a value moved under another name does not open. */
interface SecretCipher {
    fun encrypt(name: String, plain: ByteArray): ByteArray

    fun decrypt(name: String, sealed: ByteArray): ByteArray
}

/** Thrown by a [SecretCipher] when the key cannot be used at the moment. */
class SecretLockedException(cause: Throwable?) : Exception("The device is locked", cause)

/** Ciphertext in a DataStore file of its own, the keys somewhere else ([SecretCipher]). */
class EncryptedSecretStore(
    private val dataStore: DataStore<Preferences>,
    private val context: CoroutineContext,
    private val cipher: (SecretProtection) -> SecretCipher,
) : SecretStore {
    private val log = StackLog.tag("Secrets")

    @Suppress("TooGenericExceptionCaught")
    override suspend fun read(key: String): SecretRead<String> = withContext(context) {
        try {
            val stored = dataStore.data.first()[stringPreferencesKey(key)] ?: return@withContext SecretRead.Missing
            val protection = SecretProtection.entries.firstOrNull { stored.startsWith(it.marker) }
                ?: return@withContext SecretRead.Unreadable(SecretRead.Reason.LOST)
            val plain = cipher(protection).decrypt(key, Base64.decode(stored.removePrefix(protection.marker)))
            SecretRead.Found(plain.decodeToString())
        } catch (locked: SecretLockedException) {
            SecretRead.Unreadable(SecretRead.Reason.LOCKED, locked)
        } catch (io: IOException) {
            SecretRead.Unreadable(SecretRead.Reason.LOCKED, io)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            // The class only: the name of the key can hold an e-mail address.
            log.e { "A secret could not be opened: ${error::class.simpleName}" }
            SecretRead.Unreadable(SecretRead.Reason.LOST, error)
        }
    }

    @Suppress("TooGenericExceptionCaught")
    override suspend fun write(key: String, value: String, protection: SecretProtection) = withContext(context) {
        try {
            val sealed = protection.marker + Base64.encode(cipher(protection).encrypt(key, value.encodeToByteArray()))
            dataStore.edit { it[stringPreferencesKey(key)] = sealed }
            Unit
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            throw AppError.Storage(error)
        }
    }

    override suspend fun delete(key: String) {
        withContext(context) { dataStore.edit { it.remove(stringPreferencesKey(key)) } }
    }

    override suspend fun keys(prefix: String): Set<String> = withContext(context) {
        dataStore.data
            .first()
            .asMap()
            .keys
            .map { it.name }
            .filterTo(mutableSetOf()) { it.startsWith(prefix) }
    }

    override fun versions(prefix: String): Flow<Map<String, Int>> = dataStore.data
        .map { stored ->
            // Of the sealed value, which differs each time it is written.
            stored
                .asMap()
                .entries
                .filter { it.key.name.startsWith(prefix) }
                .associate { it.key.name to it.value.hashCode() }
        }.distinctUntilChanged()
        .flowOn(context)

    override suspend fun clear(keep: (String) -> Boolean) {
        withContext(context) {
            dataStore.edit { stored ->
                stored
                    .asMap()
                    .keys
                    .filterNot { keep(it.name) }
                    .forEach { stored.remove(it) }
            }
        }
    }

    private val SecretProtection.marker: String
        get() = when (this) {
            SecretProtection.BACKGROUND -> "b1:"
            SecretProtection.WHEN_UNLOCKED -> "u1:"
        }
}
