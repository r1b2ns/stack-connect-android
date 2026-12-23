package one.zerosixteen.stackconnect.core.sync

import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AppleCredentials
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.isAppleIdSession
import one.zerosixteen.stackconnect.core.providers.appstore.AppleSessionStatus
import one.zerosixteen.stackconnect.core.secrets.SecretKeys
import one.zerosixteen.stackconnect.core.secrets.SecretRead
import one.zerosixteen.stackconnect.core.secrets.SecretStore
import one.zerosixteen.stackconnect.core.secrets.readObject

/**
 * Brings everything of one account of a service. It saves what it reads, records how it went in the account's
 * `SyncMetadata` and never throws because a service failed.
 */
interface AccountSync {
    fun supports(provider: ProviderType): Boolean

    suspend fun sync(account: AccountModel, mode: SyncMode): SyncChange
}

/** What follows the accounts, in this order. A feature adds its own [PostSyncStep]. */
enum class PostSyncPhase { WIDGET_ICONS, WIDGETS, DELIVERIES, PENDING_FLAGS, PUSH }

interface PostSyncStep {
    val phase: PostSyncPhase

    suspend fun run(mode: SyncMode, changes: SyncChange)
}

/** Tells the user what a background sync found. */
interface SyncNotifications {
    /** The changes to show: a service that sends a push for some of them leaves only the rest. */
    suspend fun withoutPushed(changes: List<SyncChange.StatusChange>): List<SyncChange.StatusChange> = changes

    suspend fun show(changes: SyncChange)
}

object NoSyncNotifications : SyncNotifications {
    override suspend fun show(changes: SyncChange) = Unit
}

/** Accounts a background sync leaves alone, because only the user can sign them in again. */
fun interface ExpiredSessions {
    suspend fun isExpired(account: AccountModel): Boolean
}

class ExpiredAppleSessions(private val secrets: SecretStore, private val status: AppleSessionStatus) : ExpiredSessions {
    override suspend fun isExpired(account: AccountModel): Boolean {
        if (!account.isAppleIdSession) return false
        val read = secrets.readObject<AppleCredentials>(SecretKeys.credentials(account.id))
        val appleId = (read as? SecretRead.Found)?.value?.webSession?.appleId
        return appleId != null && status.isExpired(appleId)
    }
}
