package one.zerosixteen.stackconnect.feature.accounts.data

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import one.zerosixteen.stackconnect.core.model.AccountAuthMethod
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AppleCredentials
import one.zerosixteen.stackconnect.core.model.GooglePlayCredentials
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.providers.AccountIssue
import one.zerosixteen.stackconnect.core.providers.appstore.AppleAutoSignInState
import one.zerosixteen.stackconnect.core.providers.appstore.normalizeAppleId
import one.zerosixteen.stackconnect.core.secrets.SecretKeys
import one.zerosixteen.stackconnect.core.secrets.SecretRead
import one.zerosixteen.stackconnect.core.secrets.SecretStore
import one.zerosixteen.stackconnect.core.sync.data.AccountAttention
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.data.credentials
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes

@Immutable
internal data class AccountStatus(val account: AccountModel, val issues: List<AccountIssue>) {
    /** The most serious one: it decides what repairs the account. */
    val issue: AccountIssue? get() = issues.firstOrNull()
}

/** What is wrong with each account, from what is on the device: nothing is asked to the services. */
internal class AccountStatuses(
    private val accounts: AccountRepository,
    private val secrets: SecretStore,
    private val preferences: PreferenceStore,
    private val appleSignIns: StateFlow<Map<String, AppleAutoSignInState>>,
    private val clock: Clock,
) : AccountAttention {
    /** In the order the accounts were added. Again each minute: a shared account ends by itself. */
    val all: Flow<List<AccountStatus>> = combine(
        accounts.accounts,
        secrets.versions(SecretKeys.credentials("")),
        preferences.observe(PreferenceKeys.expiredAppleIds),
        preferences.observe(PreferenceKeys.expiredGoogleLoginIds),
        combine(appleSignIns, minutes()) { signIns, _ -> signIns },
    ) { accounts, _, appleIds, googleLogins, signIns ->
        accounts.map { AccountStatus(it, AccountIssue.of(it, session(it, appleIds, googleLogins, signIns), clock.now())) }
    }.distinctUntilChanged()

    fun of(accountId: String): Flow<AccountStatus?> =
        all.map { statuses -> statuses.firstOrNull { it.account.id == accountId } }.distinctUntilChanged()

    /** Not the ones the app is signing in again by itself. */
    override val accountIds: Flow<Set<String>> = all
        .map { statuses -> statuses.filter { it.issue != null && it.issue != AccountIssue.RECONNECTING }.map { it.account.id }.toSet() }
        .distinctUntilChanged()

    override val issues: Flow<Map<String, AccountIssue>> = all
        .map { statuses -> statuses.mapNotNull { status -> status.issue?.let { status.account.id to it } }.toMap() }
        .distinctUntilChanged()

    private suspend fun session(
        account: AccountModel,
        expiredAppleIds: Set<String>,
        expiredGoogleLogins: Set<String>,
        appleSignIns: Map<String, AppleAutoSignInState>,
    ): AccountIssue.Session = when (account.authMethod) {
        AccountAuthMethod.APPLE_ID_SIGN_IN -> {
            val stored = accounts.credentials<AppleCredentials>(account.id)
            val appleId = stored.found
                ?.webSession
                ?.appleId
                ?.let(::normalizeAppleId)
            when {
                stored is SecretRead.Unreadable -> stored.session()
                appleId == null -> AccountIssue.Session.MISSING
                appleSignIns[appleId] == AppleAutoSignInState.Reconnecting -> AccountIssue.Session.RECONNECTING
                appleId in expiredAppleIds -> AccountIssue.Session.EXPIRED
                else -> AccountIssue.Session.VALID
            }
        }

        AccountAuthMethod.GOOGLE_SIGN_IN -> {
            // Google Play and Firebase store the same.
            val stored = accounts.credentials<GooglePlayCredentials>(account.id)
            val login = stored.found?.googleLoginId
            when {
                stored is SecretRead.Unreadable -> stored.session()
                login == null || secrets.read(SecretKeys.googleLogin(login)) is SecretRead.Missing -> AccountIssue.Session.MISSING
                login in expiredGoogleLogins -> AccountIssue.Session.EXPIRED
                else -> AccountIssue.Session.VALID
            }
        }

        AccountAuthMethod.KEY_FILE, AccountAuthMethod.ACCESS_TOKEN -> {
            when (val stored = secrets.read(SecretKeys.credentials(account.id))) {
                is SecretRead.Found -> AccountIssue.Session.VALID
                SecretRead.Missing -> AccountIssue.Session.MISSING
                is SecretRead.Unreadable -> stored.session()
            }
        }
    }

    private fun minutes(): Flow<Unit> = flow {
        while (true) {
            emit(Unit)
            delay(1.minutes)
        }
    }

    private companion object {
        val <T> SecretRead<T>.found: T? get() = (this as? SecretRead.Found)?.value

        /** Behind the lock of the device nothing is missing: it only cannot be read right now. */
        fun SecretRead.Unreadable.session() =
            if (reason == SecretRead.Reason.LOCKED) AccountIssue.Session.VALID else AccountIssue.Session.MISSING
    }
}
