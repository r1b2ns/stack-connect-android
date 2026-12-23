package one.zerosixteen.stackconnect.core.rustcore

import io.github.r1b2ns.stackcore.BlobStore
import io.github.r1b2ns.stackcore.CredentialStore
import io.github.r1b2ns.stackcore.SessionStore
import io.github.r1b2ns.stackcore.StackException
import kotlinx.coroutines.runBlocking
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.secrets.SecretKeys
import one.zerosixteen.stackconnect.core.secrets.SecretRead
import one.zerosixteen.stackconnect.core.secrets.SecretStore
import kotlin.io.encoding.Base64

/**
 * The credentials of one connection, handed to the core when it connects. The core asks for them again when a token
 * expires. It never writes or deletes: the app owns the stored credentials.
 */
class ConnectionCredentials(private val values: Map<String, String>) : CredentialStore {
    override fun secret(accountId: String, key: String): String? = values[key]

    override fun setSecret(accountId: String, key: String, value: String) = Unit

    override fun delete(accountId: String) = Unit

    override fun toString(): String = "ConnectionCredentials(${values.keys})"
}

/**
 * The session cookies of an Apple ID, which the core renews while it works. The core calls from threads of its own
 * and waits for the answer, so these calls block.
 */
class AppleSessionStore(private val secrets: SecretStore) : SessionStore {
    override fun load(accountId: String): ByteArray? = runBlocking { read(accountId) }

    override fun save(accountId: String, blob: ByteArray) = runBlocking {
        try {
            write(accountId, blob)
        } catch (error: AppError.Storage) {
            // The session still works until the process ends; the next renewal tries to save it again.
            StackLog.tag("AppleSession").w(error) { "The renewed session could not be saved" }
        }
    }

    suspend fun read(appleId: String): ByteArray? = when (val read = secrets.read(SecretKeys.appleSession(appleId))) {
        is SecretRead.Found -> Base64.decode(read.value)
        is SecretRead.Missing, is SecretRead.Unreadable -> null
    }

    suspend fun write(appleId: String, blob: ByteArray) = secrets.write(SecretKeys.appleSession(appleId), Base64.encode(blob))

    suspend fun delete(appleId: String) = secrets.delete(SecretKeys.appleSession(appleId))
}

/** Where the records of the core's own sync service go. The suspending twin of the core's `BlobStore`. */
interface CoreRecords {
    suspend fun save(typeName: String, id: String, json: String)

    suspend fun find(typeName: String, id: String): String?

    suspend fun all(typeName: String): List<String>

    suspend fun delete(typeName: String, id: String)
}

class CoreBlobStore(private val records: CoreRecords) : BlobStore {
    override fun save(typeName: String, id: String, json: String) = runBlocking { records.save(typeName, id, json) }

    override fun fetch(typeName: String, id: String): String? = runBlocking { records.find(typeName, id) }

    override fun fetchAll(typeName: String): List<String> = runBlocking { records.all(typeName) }

    override fun delete(typeName: String, id: String) = runBlocking { records.delete(typeName, id) }
}

/** What the core must hear when a token cannot be given: any other exception reads as "refused" there too. */
fun AppError.toTokenException(marker: String): StackException = when (this) {
    is AppError.Offline, is AppError.Network -> StackException.Network(marker)
    else -> StackException.Auth(marker)
}
