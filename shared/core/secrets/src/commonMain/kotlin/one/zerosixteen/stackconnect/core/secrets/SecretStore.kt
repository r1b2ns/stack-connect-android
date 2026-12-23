package one.zerosixteen.stackconnect.core.secrets

import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.serializer
import one.zerosixteen.stackconnect.core.model.StackJson

/** Credentials, tokens and TOTP secrets. Never synced, never backed up, never logged. */
interface SecretStore {
    suspend fun read(key: String): SecretRead<String>

    /** Throws `AppError.Storage` when the value could not be saved. */
    suspend fun write(key: String, value: String, protection: SecretProtection = SecretProtection.BACKGROUND)

    suspend fun delete(key: String)

    /** The stored names that start with [prefix]; reading them needs no key. */
    suspend fun keys(prefix: String = ""): Set<String>

    /**
     * The stored names that start with [prefix], now and after each change, with a number that is another one when the
     * value was written again. It says what to read anew without opening anything.
     */
    fun versions(prefix: String = ""): Flow<Map<String, Int>>

    /** Deletes everything whose name [keep] refuses. */
    suspend fun clear(keep: (String) -> Boolean = { false })
}

/**
 * "Missing" and "cannot be read now" are different answers: a locked or damaged store must never look like a
 * deleted account.
 */
sealed interface SecretRead<out T> {
    data class Found<T>(val value: T) : SecretRead<T> {
        override fun toString(): String = "Found(…)"
    }

    data object Missing : SecretRead<Nothing>

    data class Unreadable(val reason: Reason, val cause: Throwable? = null) : SecretRead<Nothing>

    enum class Reason {
        /** The device is locked: try again after it is unlocked. */
        LOCKED,

        /** The key is gone or the value is damaged: ask for the credentials again. */
        LOST,
    }
}

enum class SecretProtection {
    /** Readable by background sync, also while the screen is locked. */
    BACKGROUND,

    /** Readable only while the device is unlocked (the saved Apple ID password). */
    WHEN_UNLOCKED,
}

suspend inline fun <reified T> SecretStore.readObject(key: String): SecretRead<T> = readObject(key, serializer())

suspend fun <T> SecretStore.readObject(key: String, serializer: KSerializer<T>): SecretRead<T> = when (val read = read(key)) {
    is SecretRead.Found -> try {
        SecretRead.Found(StackJson.decodeFromString(serializer, read.value))
    } catch (_: IllegalArgumentException) {
        // The original quotes the text it could not read, which is the secret, and causes end up in logs.
        SecretRead.Unreadable(SecretRead.Reason.LOST, SerializationException("The stored value is damaged"))
    }

    is SecretRead.Missing -> read

    is SecretRead.Unreadable -> read
}

suspend inline fun <reified T> SecretStore.writeObject(
    key: String,
    value: T,
    protection: SecretProtection = SecretProtection.BACKGROUND,
) = write(key, StackJson.encodeToString(serializer<T>(), value), protection)
