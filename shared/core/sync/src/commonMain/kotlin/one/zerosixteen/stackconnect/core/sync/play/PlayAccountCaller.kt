package one.zerosixteen.stackconnect.core.sync.play

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.GoogleLoginGrant
import one.zerosixteen.stackconnect.core.model.GooglePlayCredentials
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.providers.AccountIssue
import one.zerosixteen.stackconnect.core.providers.errors.PlayCaller
import one.zerosixteen.stackconnect.core.providers.google.ServiceAccountFile
import one.zerosixteen.stackconnect.core.providers.googleplay.PlayUsersAccess
import one.zerosixteen.stackconnect.core.secrets.SecretKeys
import one.zerosixteen.stackconnect.core.secrets.SecretRead
import one.zerosixteen.stackconnect.core.secrets.SecretStore
import one.zerosixteen.stackconnect.core.secrets.readObject
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.data.credentials
import kotlin.time.Clock

/** Who a Google Play account asks Google as, and what is wrong with it. */
class PlayAccountCaller(
    private val accounts: AccountRepository,
    private val secrets: SecretStore,
    private val preferences: PreferenceStore,
    private val clock: Clock,
) {
    /** The address Google knows the account by, `null` when it cannot be read. */
    suspend fun ownEmail(accountId: String): String? {
        val credentials = (accounts.credentials<GooglePlayCredentials>(accountId) as? SecretRead.Found)?.value ?: return null
        val login = credentials.googleLoginId ?: return ServiceAccountFile.parse(credentials.serviceAccountJson)?.clientEmail
        return (secrets.readObject<GoogleLoginGrant>(SecretKeys.googleLogin(login)) as? SecretRead.Found)?.value?.email
    }

    /** For the words of an error. */
    suspend fun of(account: AccountModel): PlayCaller = PlayCaller.of(account.authMethod, ownEmail(account.id))

    /** What it may do with the people of its developer account. */
    suspend fun usersAccess(account: AccountModel): PlayUsersAccess = PlayUsersAccess(account, ownEmail(account.id))

    /** The banner over the screens of the account. */
    fun observeIssues(accountId: String): Flow<List<AccountIssue>> = combine(
        accounts.observe(accountId),
        secrets.versions(SecretKeys.credentials(accountId)),
        preferences.observe(PreferenceKeys.expiredGoogleLoginIds),
    ) { account, _, expired -> account?.let { AccountIssue.of(it, session(it.id, expired), clock.now()) }.orEmpty() }.distinctUntilChanged()

    private suspend fun session(accountId: String, expired: Set<String>): AccountIssue.Session =
        when (val stored = accounts.credentials<GooglePlayCredentials>(accountId)) {
            is SecretRead.Found -> {
                val login = stored.value.googleLoginId
                when {
                    login == null -> AccountIssue.Session.VALID
                    login in expired -> AccountIssue.Session.EXPIRED
                    secrets.read(SecretKeys.googleLogin(login)) is SecretRead.Missing -> AccountIssue.Session.MISSING
                    else -> AccountIssue.Session.VALID
                }
            }

            is SecretRead.Missing -> {
                AccountIssue.Session.MISSING
            }

            // The device may be locked: that says nothing about the account.
            is SecretRead.Unreadable -> {
                if (stored.reason == SecretRead.Reason.LOCKED) AccountIssue.Session.VALID else AccountIssue.Session.MISSING
            }
        }
}
