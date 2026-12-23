package one.zerosixteen.stackconnect.core.sync.deletion

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.map
import one.zerosixteen.stackconnect.core.common.outcomeOf
import one.zerosixteen.stackconnect.core.database.AccountEntity
import one.zerosixteen.stackconnect.core.database.StackDatabase
import one.zerosixteen.stackconnect.core.database.compact
import one.zerosixteen.stackconnect.core.database.toModel
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.secrets.SecretKeys
import one.zerosixteen.stackconnect.core.secrets.SecretStore
import one.zerosixteen.stackconnect.core.sync.data.storageOutcome
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * What a feature or the app removes on "Delete All Accounts" besides the database, the secrets and the settings:
 * notifications, widgets, files, the audit log. Bind one per part.
 */
interface ResetStep {
    val phase: Phase

    suspend fun run()

    enum class Phase {
        /** Needs the network and the identity of this device: the hooks on the push service. */
        REMOTE,

        /** Everything on the device. */
        LOCAL,
    }
}

sealed interface FactoryResetEvent {
    /** The accounts, deleted one by one in this order. */
    data class AccountsListed(val accounts: List<AccountModel>) : FactoryResetEvent

    data class AccountStarted(val index: Int) : FactoryResetEvent

    data class Account(val index: Int, val event: AccountDeletionEvent) : FactoryResetEvent

    /** `null` when it failed or took too long; what is stored of it goes anyway. */
    data class AccountFinished(val index: Int, val result: AccountDeletionResult?) : FactoryResetEvent

    data object WipeStarted : FactoryResetEvent
}

data class FactoryResetResult(val accountCount: Int, val failedAccountCount: Int)

/**
 * "Delete All Accounts": leaves the app as just installed. Each account goes on its own first, while its credentials
 * can still remove its webhooks. Nothing remote is waited for longer than [remoteTimeout], and a failure never stops
 * the rest. The outcome is a failure only when the data of the device could not be deleted.
 */
class FactoryReset(
    private val deleter: AccountDeleter,
    private val database: StackDatabase,
    private val secrets: SecretStore,
    private val preferences: PreferenceStore,
    private val steps: List<ResetStep>,
    private val remoteTimeout: Duration = 10.seconds,
) {
    private val log = StackLog.tag("FactoryReset")

    suspend fun run(progress: (FactoryResetEvent) -> Unit = {}): Outcome<FactoryResetResult> {
        // Accounts that cannot be read are wiped below without their remote cleanup.
        val accounts = storageOutcome { database.accountDao().all().map(AccountEntity::toModel) }.getOrNull().orEmpty()
        progress(FactoryResetEvent.AccountsListed(accounts))
        val failed = accounts.withIndex().count { (index, account) -> !delete(account, index, progress) }

        progress(FactoryResetEvent.WipeStarted)
        steps.filter { it.phase == ResetStep.Phase.REMOTE }.forEach { step -> withTimeoutOrNull(remoteTimeout) { attempt(step::run) } }
        val wipe = listOf(
            storageOutcome { database.maintenanceDao().deleteEverything() },
            storageOutcome { secrets.clear(SecretKeys::survivesFactoryReset) },
            outcomeOf { preferences.clear(PreferenceKeys::survivesFactoryReset) },
        )
        steps.filter { it.phase == ResetStep.Phase.LOCAL }.forEach { attempt(it::run) }
        attempt { database.compact() }
        val failure = wipe.firstOrNull { it is Outcome.Failure } ?: Outcome.Success(Unit)
        return failure.map { FactoryResetResult(accounts.size, failed) }
    }

    private suspend fun delete(account: AccountModel, index: Int, progress: (FactoryResetEvent) -> Unit): Boolean {
        progress(FactoryResetEvent.AccountStarted(index))
        val result = withTimeoutOrNull(remoteTimeout) {
            deleter.delete(account) { progress(FactoryResetEvent.Account(index, it)) }.getOrNull()
        }
        progress(FactoryResetEvent.AccountFinished(index, result))
        return result != null
    }

    // Steps belong to other modules: whatever they throw must not leave data behind.
    @Suppress("TooGenericExceptionCaught")
    private suspend fun attempt(block: suspend () -> Unit) {
        try {
            block()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            log.w { "A part was not reset: ${error::class.simpleName}" }
        }
    }
}
