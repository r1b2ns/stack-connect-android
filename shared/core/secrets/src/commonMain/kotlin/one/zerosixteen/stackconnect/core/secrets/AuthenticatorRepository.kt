package one.zerosixteen.stackconnect.core.secrets

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.outcomeOf
import one.zerosixteen.stackconnect.core.model.AuthenticatorAccount
import one.zerosixteen.stackconnect.core.model.OtpAlgorithm
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/**
 * The two-factor codes of the user. Accounts hold their setup key: never log one, nor put it in a state that is saved.
 * Shared because backups and the deletion of everything need the codes too.
 */
interface AuthenticatorRepository {
    /** Every code in the order of the list, again after each change. One that is damaged is left out. */
    val accounts: Flow<Outcome<List<AuthenticatorAccount>>>

    suspend fun all(): Outcome<List<AuthenticatorAccount>> = accounts.first()

    /** Adds new codes at the end of the list, all with the same date. */
    suspend fun add(codes: List<NewAuthenticatorCode>): Outcome<Unit>

    /** Adds or replaces each account by its id, as it is given: an edit, a new order, a restored backup. */
    suspend fun save(accounts: List<AuthenticatorAccount>): Outcome<Unit>

    suspend fun delete(id: String): Outcome<Unit>
}

/** A code that is not saved yet, from a QR code, an import or typed by hand. */
data class NewAuthenticatorCode(
    val issuer: String,
    val accountName: String,
    /** The setup key in Base32. */
    val secret: String,
    val algorithm: OtpAlgorithm = OtpAlgorithm.SHA1,
    val digits: Int = 6,
    val period: Int = 30,
    val linkedAccountId: String? = null,
) {
    // The key stays out of logs and crash reports.
    override fun toString(): String = "NewAuthenticatorCode(…)"
}

/** One secret for each code, with its names and its order in it. */
class SecretAuthenticatorRepository(private val store: SecretStore, private val clock: Clock) : AuthenticatorRepository {
    private val mutex = Mutex()

    override val accounts: Flow<Outcome<List<AuthenticatorAccount>>> = flow {
        // Opening a value takes a while on some phones: only what changed is read again.
        var known = emptyMap<String, Known>()
        store.versions(SecretKeys.AUTHENTICATOR_PREFIX).conflate().collect { versions ->
            val read = readAll(versions, known)
            if (read is Outcome.Success) known = read.value
            emit(read.sorted())
        }
    }.catch { emit(Outcome.Failure(it.asStorage())) }

    private class Known(val version: Int, val account: AuthenticatorAccount?)

    private suspend fun readAll(versions: Map<String, Int>, known: Map<String, Known>): Outcome<Map<String, Known>> {
        val result = mutableMapOf<String, Known>()
        for ((key, version) in versions) {
            result[key] = known[key]?.takeIf { it.version == version } ?: when (val read = store.readObject<AuthenticatorAccount>(key)) {
                is SecretRead.Found -> Known(version, read.value)

                SecretRead.Missing -> continue

                is SecretRead.Unreadable -> when (read.reason) {
                    // All of them would be missing: that is not an empty list.
                    SecretRead.Reason.LOCKED -> return Outcome.Failure(AppError.Storage(read.cause))

                    SecretRead.Reason.LOST -> Known(version, null)
                }
            }
        }
        return Outcome.Success(result)
    }

    private fun Outcome<Map<String, Known>>.sorted(): Outcome<List<AuthenticatorAccount>> = when (this) {
        is Outcome.Failure -> this

        is Outcome.Success -> Outcome.Success(
            value.values.mapNotNull { it.account }.sortedWith(compareBy({ it.sortOrder }, { it.createdAt }, { it.id })),
        )
    }

    @OptIn(ExperimentalUuidApi::class)
    override suspend fun add(codes: List<NewAuthenticatorCode>): Outcome<Unit> = mutex.withLock {
        val existing = when (val read = all()) {
            is Outcome.Failure -> return@withLock read
            is Outcome.Success -> read.value
        }
        val next = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1
        val now = clock.now()
        write(
            codes.mapIndexed { index, code ->
                AuthenticatorAccount(
                    id = Uuid.random().toString(),
                    issuer = code.issuer,
                    accountName = code.accountName,
                    secret = code.secret,
                    algorithm = code.algorithm,
                    digits = code.digits,
                    period = code.period,
                    sortOrder = next + index,
                    linkedAccountId = code.linkedAccountId,
                    createdAt = now,
                )
            },
        )
    }

    override suspend fun save(accounts: List<AuthenticatorAccount>): Outcome<Unit> = mutex.withLock { write(accounts) }

    private suspend fun write(accounts: List<AuthenticatorAccount>): Outcome<Unit> =
        storing { accounts.forEach { store.writeObject(SecretKeys.authenticator(it.id), it) } }

    override suspend fun delete(id: String): Outcome<Unit> = storing { store.delete(SecretKeys.authenticator(id)) }

    private suspend fun storing(block: suspend () -> Unit): Outcome<Unit> = when (val result = outcomeOf { block() }) {
        is Outcome.Failure -> Outcome.Failure(result.error.asStorage())
        is Outcome.Success -> result
    }

    private fun Throwable.asStorage(): AppError = this as? AppError.Storage ?: AppError.Storage(this)
}
