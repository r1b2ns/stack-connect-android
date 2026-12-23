package one.zerosixteen.stackconnect.core.sync.deletion

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.common.outcomeOf
import one.zerosixteen.stackconnect.core.database.AccountDao
import one.zerosixteen.stackconnect.core.database.toModel
import one.zerosixteen.stackconnect.core.model.AppleCredentials
import one.zerosixteen.stackconnect.core.model.GooglePlayCredentials
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.preferences.get
import one.zerosixteen.stackconnect.core.secrets.SecretKeys
import one.zerosixteen.stackconnect.core.secrets.SecretRead
import one.zerosixteen.stackconnect.core.secrets.SecretStore
import one.zerosixteen.stackconnect.core.secrets.readObject
import one.zerosixteen.stackconnect.core.sync.data.storageOutcome

/**
 * Remembers the deletion that runs, so that the next launch can finish the one the system killed. A deletion that
 * *failed* is not remembered: its account is still there and works, and the user was told.
 */
class InterruptedDeletion(
    private val accounts: AccountDao,
    private val secrets: SecretStore,
    private val preferences: PreferenceStore,
    private val deleter: AccountDeleter,
    private val reset: FactoryReset,
    private val googleSignOut: GoogleSignOut,
) {
    private val log = StackLog.tag("AccountDeletion")

    /** Runs [block] with a record of [target], an account or [ALL], that only a dead process leaves behind. */
    internal suspend fun <T> guard(target: String, block: suspend () -> Outcome<T>): Outcome<T> {
        // Without the record it is still better to delete.
        val _ = outcomeOf { preferences.set(PreferenceKeys.pendingAccountDeletion, target) }
        return try {
            block()
        } finally {
            val _ = withContext(NonCancellable) { outcomeOf { preferences.remove(PreferenceKeys.pendingAccountDeletion) } }
        }
    }

    /** Call it on each start, before anything uses the accounts. Without a screen: the user has already said yes. */
    suspend fun finish() {
        val target = preferences.get(PreferenceKeys.pendingAccountDeletion).ifEmpty { return }
        log.i { "Finishing a deletion that was interrupted" }
        val outcome = guard(target) { if (target == ALL) reset.run() else deleteAccount(target) }
        if (outcome is Outcome.Failure) log.w { "It could not be finished: ${outcome.error::class.simpleName}" }
    }

    private suspend fun deleteAccount(id: String): Outcome<Unit> = storageOutcome {
        val account = accounts.find(id)?.toModel()
        if (account != null) {
            val outcome = deleter.delete(account)
            if (outcome is Outcome.Failure) throw outcome.error
        } else {
            // The account was gone already, so nothing says any more which login it had.
            secrets.delete(SecretKeys.credentials(id))
            deleteUnusedLogins()
        }
    }

    private suspend fun deleteUnusedLogins() {
        val used = mutableSetOf<String>()
        accounts.all().forEach { account ->
            val key = SecretKeys.credentials(account.id)
            // One that cannot be read may use any of them.
            if (secrets.read(key) is SecretRead.Unreadable) return
            // Firebase stores the same field as Google Play.
            (secrets.readObject<GooglePlayCredentials>(key) as? SecretRead.Found)
                ?.value
                ?.googleLoginId
                ?.let { used += SecretKeys.googleLogin(it) }
            (secrets.readObject<AppleCredentials>(key) as? SecretRead.Found)?.value?.webSession?.appleId?.let {
                used += SecretKeys.appleSession(it)
                used += SecretKeys.applePassword(it)
            }
        }
        SecretKeys.loginPrefixes
            .flatMap { secrets.keys(it) }
            .filterNot(used::contains)
            .forEach { key -> SecretKeys.googleLoginId(key)?.let { googleSignOut.signOut(it) } ?: secrets.delete(key) }
    }

    internal companion object {
        /** Every account and the rest of the app. The id of an account is never this. */
        const val ALL = "*"
    }
}
