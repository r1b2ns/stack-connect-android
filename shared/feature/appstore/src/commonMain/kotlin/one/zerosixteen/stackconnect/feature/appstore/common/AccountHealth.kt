package one.zerosixteen.stackconnect.feature.appstore.common

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import one.zerosixteen.stackconnect.core.catalog.label
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AppleCredentials
import one.zerosixteen.stackconnect.core.providers.AccountIssue
import one.zerosixteen.stackconnect.core.providers.appstore.AppleSessionStatus
import one.zerosixteen.stackconnect.core.providers.appstore.normalizeAppleId
import one.zerosixteen.stackconnect.core.secrets.SecretRead
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.data.credentials
import kotlin.time.Clock

/** What is wrong with an App Store Connect account, for the banner over its apps. */
class AccountHealth(
    private val accounts: AccountRepository,
    private val sessions: AppleSessionStatus,
    private val clock: Clock,
) {
    fun observe(
        accountId: String,
    ): Flow<AccountIssue?> = combine(accounts.observe(accountId), sessions.expiredAppleIds) { account, expired ->
        account?.let { AccountIssue.of(it, session(it, expired), clock.now()) }
    }

    private suspend fun session(account: AccountModel, expired: Set<String>): AccountIssue.Session =
        when (val stored = accounts.credentials<AppleCredentials>(account.id)) {
            is SecretRead.Found -> {
                val appleId = stored.value.webSession?.appleId
                if (appleId != null && normalizeAppleId(appleId) in expired) AccountIssue.Session.EXPIRED else AccountIssue.Session.VALID
            }

            is SecretRead.Missing -> {
                AccountIssue.Session.MISSING
            }

            // The device may be locked: that says nothing about the account.
            else -> {
                AccountIssue.Session.VALID
            }
        }
}
