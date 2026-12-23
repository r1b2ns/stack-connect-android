package one.zerosixteen.stackconnect.feature.appstore.common

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import one.zerosixteen.stackconnect.core.catalog.label
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AppleCredentials
import one.zerosixteen.stackconnect.core.providers.AccountIssue
import one.zerosixteen.stackconnect.core.providers.AccountIssue.Session
import one.zerosixteen.stackconnect.core.providers.appstore.AppleSessionStatus
import one.zerosixteen.stackconnect.core.providers.appstore.normalizeAppleId
import one.zerosixteen.stackconnect.core.secrets.SecretRead
import one.zerosixteen.stackconnect.core.sync.data.AccountAttention
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.data.credentials
import kotlin.time.Clock

/** What is wrong with an App Store Connect account, for the banner over its apps. */
class AccountHealth(
    private val accounts: AccountRepository,
    private val sessions: AppleSessionStatus,
    private val clock: Clock,
    private val attention: AccountAttention?,
) {
    fun observe(
        accountId: String,
    ): Flow<List<AccountIssue>> = combine(
        accounts.observe(accountId),
        sessions.expiredAppleIds,
        attention?.issues ?: flowOf(emptyMap()),
    ) { account, expired, known ->
        // While the app signs in again by itself there is nothing for the user to do.
        val isReconnecting = known[accountId] == AccountIssue.RECONNECTING
        account?.let { AccountIssue.of(it, if (isReconnecting) Session.RECONNECTING else session(it, expired), clock.now()) }.orEmpty()
    }

    private suspend fun session(account: AccountModel, expired: Set<String>): Session =
        when (val stored = accounts.credentials<AppleCredentials>(account.id)) {
            is SecretRead.Found -> {
                val appleId = stored.value.webSession?.appleId
                if (appleId != null && normalizeAppleId(appleId) in expired) Session.EXPIRED else Session.VALID
            }

            is SecretRead.Missing -> {
                Session.MISSING
            }

            // The device may be locked: that says nothing about the account.
            else -> {
                Session.VALID
            }
        }
}
