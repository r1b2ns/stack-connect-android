package one.zerosixteen.stackconnect.core.providers

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import one.zerosixteen.stackconnect.core.database.AccountDao
import one.zerosixteen.stackconnect.core.database.AccountEntity
import one.zerosixteen.stackconnect.core.database.toModel
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AppleCredentials
import one.zerosixteen.stackconnect.core.model.GooglePlayCredentials
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.coreAccountId
import one.zerosixteen.stackconnect.core.networkaudit.AuditAccountNames
import one.zerosixteen.stackconnect.core.providers.google.ServiceAccountFile
import one.zerosixteen.stackconnect.core.secrets.SecretKeys
import one.zerosixteen.stackconnect.core.secrets.SecretRead
import one.zerosixteen.stackconnect.core.secrets.SecretStore
import one.zerosixteen.stackconnect.core.secrets.readObject

/** Who an account signs in as, to find the account of a request or an account added twice. Never a secret. */
class StoredIdentities(private val accounts: AccountDao, private val secrets: SecretStore) {
    /** The Google Play account that already uses this key file, or another key of the same service account. */
    suspend fun playAccountUsing(serviceAccountJson: String): AccountModel? {
        val email = ServiceAccountFile.parse(serviceAccountJson)?.clientEmail?.lowercase() ?: return null
        return accounts.all().map(AccountEntity::toModel).firstOrNull { account ->
            account.providerType == ProviderType.GOOGLE_PLAY && playIdentity(account.id)?.lowercase() == email
        }
    }

    /** The id the core knows the account by. */
    suspend fun coreAccountId(account: AccountModel): String? = when (account.providerType) {
        ProviderType.APPLE -> secrets.readObject<AppleCredentials>(SecretKeys.credentials(account.id)).found?.coreAccountId
        ProviderType.GOOGLE_PLAY, ProviderType.FIREBASE -> playIdentity(account.id)
        else -> account.id
    }

    // Firebase stores the same two fields.
    private suspend fun playIdentity(accountId: String): String? =
        secrets.readObject<GooglePlayCredentials>(SecretKeys.credentials(accountId)).found?.let {
            it.googleLoginId ?: ServiceAccountFile.parse(it.serviceAccountJson)?.clientEmail
        }

    private val <T> SecretRead<T>.found: T? get() = (this as? SecretRead.Found)?.value
}

/** The names the network audit shows: several accounts can share one key. */
class StoredAuditAccountNames(private val accounts: AccountDao, private val identities: StoredIdentities) : AuditAccountNames {
    private val mutex = Mutex()
    private var source: List<AccountEntity>? = null
    private var names = emptyMap<String, String>()

    override suspend fun nameOf(coreAccountId: String): String? = mutex.withLock {
        val current = accounts.observeAll().first()
        if (current != source) {
            names = namesOf(current.map(AccountEntity::toModel))
            source = current
        }
        names[coreAccountId.lowercase()]
    }

    private suspend fun namesOf(accounts: List<AccountModel>): Map<String, String> = accounts
        .flatMap { account -> setOfNotNull(identities.coreAccountId(account), account.id).map { it.lowercase() to account.name } }
        .groupBy({ it.first }, { it.second })
        .mapValues { (_, names) -> names.sorted().joinToString(", ") }
}
