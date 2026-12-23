package one.zerosixteen.stackconnect.core.sync.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.KSerializer
import kotlinx.serialization.serializer
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.onFailure
import one.zerosixteen.stackconnect.core.database.AccountDao
import one.zerosixteen.stackconnect.core.database.AccountEntity
import one.zerosixteen.stackconnect.core.database.SyncMetadataEntity
import one.zerosixteen.stackconnect.core.database.toEntity
import one.zerosixteen.stackconnect.core.database.toModel
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.StackJson
import one.zerosixteen.stackconnect.core.model.SyncMetadata
import one.zerosixteen.stackconnect.core.model.withMissingRules
import one.zerosixteen.stackconnect.core.secrets.SecretKeys
import one.zerosixteen.stackconnect.core.secrets.SecretRead
import one.zerosixteen.stackconnect.core.secrets.SecretStore
import one.zerosixteen.stackconnect.core.secrets.readObject

/**
 * The connected accounts. To remove one use `AccountDeleter`. Those the user created always come with every permission,
 * also the ones that did not exist when they were stored.
 */
class AccountRepository(private val dao: AccountDao, private val secrets: SecretStore) {
    val accounts: Flow<List<AccountModel>> = dao.observeAll().map { rows -> rows.map { it.toCompleteModel() } }

    /** How the last sync of each account ended, by account id. */
    val syncMetadata: Flow<Map<String, SyncMetadata>> =
        dao.observeSyncMetadata().map { rows -> rows.map(SyncMetadataEntity::toModel).associateBy { it.accountId } }

    /** The Google Play accounts with "Release and rollout alerts" on. */
    val releaseAlertAccountIds: Flow<Set<String>> =
        dao
            .observeAll()
            .map { rows ->
                rows.filter { it.playReleaseAlerts }.mapTo(mutableSetOf()) { it.id } as Set<String>
            }.distinctUntilChanged()

    fun observe(id: String): Flow<AccountModel?> = dao.observe(id).map { it?.toCompleteModel() }

    suspend fun all(): List<AccountModel> = dao.all().map { it.toCompleteModel() }

    suspend fun find(id: String): AccountModel? = dao.find(id)?.toCompleteModel()

    /** Credentials first: an account must never exist without them. If the account cannot be saved they go back to what they were. */
    suspend fun <C> add(account: AccountModel, credentials: C, serializer: KSerializer<C>): Outcome<Unit> {
        val key = SecretKeys.credentials(account.id)
        val previous = (secrets.read(key) as? SecretRead.Found)?.value
        return storageOutcome {
            secrets.write(key, StackJson.encodeToString(serializer, credentials))
            dao.save(account.toEntity())
        }.onFailure { storageOutcome { if (previous == null) secrets.delete(key) else secrets.write(key, previous) } }
    }

    /** Never writes the credentials nor the release alerts. */
    suspend fun update(account: AccountModel): Outcome<Unit> = storageOutcome { dao.save(account.toEntity()) }

    suspend fun setReleaseAlerts(accountId: String, isOn: Boolean): Outcome<Unit> =
        storageOutcome { dao.setPlayReleaseAlerts(accountId, isOn) }

    suspend fun <C> credentials(accountId: String, serializer: KSerializer<C>): SecretRead<C> =
        secrets.readObject(SecretKeys.credentials(accountId), serializer)
}

suspend inline fun <reified C> AccountRepository.add(account: AccountModel, credentials: C): Outcome<Unit> =
    add(account, credentials, serializer())

suspend inline fun <reified C> AccountRepository.credentials(accountId: String): SecretRead<C> = credentials(accountId, serializer())

private fun AccountEntity.toCompleteModel(): AccountModel = toModel().withMissingRules()
