package one.zerosixteen.stackconnect.core.sync

import one.zerosixteen.stackconnect.core.model.AccountAuthMethod
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AppleCredentials
import one.zerosixteen.stackconnect.core.model.GooglePlayCredentials
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.isAppleIdSession
import one.zerosixteen.stackconnect.core.providers.appstore.AppleSessionStatus
import one.zerosixteen.stackconnect.core.providers.google.GoogleLoginStatus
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
enum class PostSyncPhase { WIDGET_ICONS, WIDGETS, DELIVERIES, PUSH }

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

class ExpiredSignIns(
    private val secrets: SecretStore,
    private val appleIds: AppleSessionStatus,
    private val googleLogins: GoogleLoginStatus,
) : ExpiredSessions {
    override suspend fun isExpired(account: AccountModel): Boolean = when {
        account.isAppleIdSession -> {
            stored<AppleCredentials>(account)?.webSession?.appleId?.let { appleIds.isExpired(it) } == true
        }

        account.authMethod == AccountAuthMethod.GOOGLE_SIGN_IN -> {
            // Google Play and Firebase store the same.
            stored<GooglePlayCredentials>(account)?.googleLoginId?.let { googleLogins.isExpired(it) } == true
        }

        else -> {
            false
        }
    }

    private suspend inline fun <reified T> stored(account: AccountModel): T? =
        (secrets.readObject<T>(SecretKeys.credentials(account.id)) as? SecretRead.Found)?.value
}
