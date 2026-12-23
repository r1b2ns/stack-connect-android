package one.zerosixteen.stackconnect.core.sync.deletion

import androidx.room3.useWriterConnection
import one.zerosixteen.stackconnect.core.database.AccountCleanupDao
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.database.toEntities
import one.zerosixteen.stackconnect.core.database.toEntity
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AppModel
import one.zerosixteen.stackconnect.core.model.AppStoreVersionModel
import one.zerosixteen.stackconnect.core.model.AppleCredentials
import one.zerosixteen.stackconnect.core.model.AppleWebSessionReference
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.GooglePlayCredentials
import one.zerosixteen.stackconnect.core.model.GooglePlayQuotaCooldown
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.ReplyTemplateModel
import one.zerosixteen.stackconnect.core.model.StackProject
import one.zerosixteen.stackconnect.core.model.StackProjectItem
import one.zerosixteen.stackconnect.core.providers.appstore.ApplePasswordStore
import one.zerosixteen.stackconnect.core.providers.appstore.AppleSessionReferences
import one.zerosixteen.stackconnect.core.providers.appstore.AppleSessionStatus
import one.zerosixteen.stackconnect.core.rustcore.AppleSessionStore
import one.zerosixteen.stackconnect.core.secrets.SecretKeys
import one.zerosixteen.stackconnect.core.secrets.writeObject
import one.zerosixteen.stackconnect.core.sync.SyncFixture
import one.zerosixteen.stackconnect.core.testing.FakePreferenceStore
import one.zerosixteen.stackconnect.core.testing.FakeSecretStore
import kotlin.coroutines.CoroutineContext

/** Accounts with something stored for each, and what deletes them. */
internal class DeletionFixture(context: CoroutineContext) : AutoCloseable {
    private val sync = SyncFixture(context)
    val database = sync.database
    val caches = sync.caches
    val secrets = FakeSecretStore()
    val preferences = FakePreferenceStore()
    val signedOut = mutableListOf<String>()
    val googleSignOut = GoogleSignOut {
        signedOut += it
        secrets.delete(SecretKeys.googleLogin(it))
    }
    val hooks = RecordingHooks()
    val sessionStatus = AppleSessionStatus(preferences)
    private val sessions = AppleSessionReferences(secrets, AppleSessionStore(secrets), ApplePasswordStore(secrets), sessionStatus)

    fun deleter(cleanup: AccountCleanupDao = database.accountCleanupDao(), hooks: List<AccountHooks> = listOf(this.hooks)) =
        AccountDeleter(AccountDeletionDependencies(database.accountDao(), cleanup, secrets, sessions, googleSignOut, hooks))

    fun reset(deleter: AccountDeleter = deleter()) = FactoryReset(deleter, database, secrets, preferences, emptyList())

    fun interrupted(deleter: AccountDeleter = deleter(), reset: FactoryReset = reset(deleter)) =
        InterruptedDeletion(database.accountDao(), secrets, preferences, deleter, reset, googleSignOut)

    suspend fun apple(id: String, appleId: String? = null): AccountModel {
        val account = sync.account(id, ProviderType.APPLE)
        database.appStoreDao().saveApps(
            listOf("1", "2").map { AppModel(it, "App $it", "com.example.app$it", accountId = id).toEntity() },
        )
        listOf("1" to "v1", "1" to "v2", "2" to "v3").forEach { (app, version) ->
            database.appStoreDao().saveVersions(listOf(AppStoreVersionModel(version, appId = app).toEntity(id)))
        }
        val now = sync.clock.now()
        database.replyTemplateDao().save(ReplyTemplateModel("template-$id", id, "Thanks", "Thank you", now, now).toEntity())
        val session = appleId?.let { AppleWebSessionReference(it, 1, "Team") }
        secrets.writeObject(SecretKeys.credentials(id), AppleCredentials("issuer", "key", "secret", session))
        return account
    }

    suspend fun play(id: String, googleLogin: String? = null): AccountModel {
        val account = sync.account(id, ProviderType.GOOGLE_PLAY)
        secrets.writeObject(SecretKeys.credentials(id), GooglePlayCredentials("{}", googleLogin))
        caches.save(
            CacheTypes.playQuotaCooldown,
            CacheIds.playQuotaCooldown(id),
            GooglePlayQuotaCooldown(id, sync.clock.now(), sync.clock.now()),
            id,
        )
        return account
    }

    suspend fun account(id: String, provider: ProviderType): AccountModel = sync.account(id, provider)

    suspend fun project(id: String, vararg accountIds: String) = database.projectDao().save(
        StackProject(
            id = id,
            name = "Project $id",
            items = accountIds.map { StackProjectItem.AppStoreApp(it, "1") },
            createdAt = sync.clock.now(),
            sortIndex = 0,
        ).toEntities(),
    )

    suspend fun refuseToDeleteAccounts() = database.useWriterConnection { connection ->
        connection.usePrepared(
            "CREATE TRIGGER refuse BEFORE DELETE ON account BEGIN SELECT RAISE(ABORT, 'disk full'); END",
        ) { it.step() }
    }

    override fun close() = sync.close()
}

internal class RecordingHooks : AccountHooks {
    var targets = 0
    var removed = RemovedHooks()
    val accounts = mutableListOf<String>()

    override suspend fun count(account: AccountModel): Int = targets

    override suspend fun removeAll(account: AccountModel, repositories: List<CodeRepository>): RemovedHooks {
        accounts += account.id
        return removed
    }
}
