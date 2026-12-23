package one.zerosixteen.stackconnect.core.backup

import androidx.room3.useWriterConnection
import io.github.r1b2ns.stackcore.ExportFileException
import io.github.r1b2ns.stackcore.ScexportFile
import kotlinx.coroutines.Dispatchers
import one.zerosixteen.stackconnect.core.backup.transfer.AccountAvailability
import one.zerosixteen.stackconnect.core.backup.transfer.AccountExporter
import one.zerosixteen.stackconnect.core.backup.transfer.AccountImporter
import one.zerosixteen.stackconnect.core.backup.transfer.CredentialValidator
import one.zerosixteen.stackconnect.core.backup.transfer.TransferCredentialReader
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.StackDatabase
import one.zerosixteen.stackconnect.core.database.createInMemoryDatabase
import one.zerosixteen.stackconnect.core.database.toEntities
import one.zerosixteen.stackconnect.core.model.AccountAuthMethod
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AppleCredentials
import one.zerosixteen.stackconnect.core.model.CodeHostCredentials
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.GooglePlayCredentials
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.StackProject
import one.zerosixteen.stackconnect.core.model.StackProjectIcon
import one.zerosixteen.stackconnect.core.model.StackProjectItem
import one.zerosixteen.stackconnect.core.secrets.SecretAuthenticatorRepository
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.data.ProjectPhotoStore
import one.zerosixteen.stackconnect.core.sync.data.add
import one.zerosixteen.stackconnect.core.testing.FakePreferenceStore
import one.zerosixteen.stackconnect.core.testing.FakeSecretStore
import one.zerosixteen.stackconnect.core.testing.FixedClock
import java.io.File
import java.nio.file.Files
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext

/** One device: what is stored on it and what makes and opens its files. */
internal class BackupFixture(context: CoroutineContext) : AutoCloseable {
    val clock = FixedClock()
    val database: StackDatabase = createInMemoryDatabase(context[ContinuationInterceptor] ?: EmptyCoroutineContext)
    val secrets = FakeSecretStore()
    val preferences = FakePreferenceStore()
    val folder: File = Files.createTempDirectory("photos").toFile()
    val photos = ProjectPhotoStore({ folder }, Dispatchers.Unconfined)
    val accounts = AccountRepository(database.accountDao(), secrets)
    val codes = SecretAuthenticatorRepository(secrets, clock)
    val caches = CacheStore(database.cacheBlobDao(), clock)
    val stores = BackupStores(database, accounts, caches, preferences, photos, codes)
    val validator = CredentialValidator(secrets)
    val credentialReader = TransferCredentialReader(secrets)
    val restored = RestoredAccounts(preferences, clock)
    val host = RecordingHost()
    var available: (ProviderType) -> Boolean = { true }
    private val availability = AccountAvailability { available(it) }

    fun snapshots() = BackupSnapshotBuilder(stores, credentialReader, "3.0.0", clock)

    fun exporter(container: ExportContainer = PlainContainer) = BackupExporter(snapshots(), container, clock)

    fun reader(container: ExportContainer = PlainContainer) = BackupReader(accounts, validator, container, availability)

    fun restorer() = BackupRestorer(stores, validator, restored, host, clock)

    fun accountExporter(container: ExportContainer) = AccountExporter(credentialReader, container)

    fun accountImporter(container: ExportContainer) = AccountImporter(accounts, validator, container, availability, clock)

    suspend fun preview(payload: BackupPayload): BackupPreview =
        (reader().open(payload.encode()) as BackupOpening.Opened).preview

    suspend fun apple(id: String, name: String = "Northwind", key: String = "key-$id"): AccountModel {
        val account = AccountModel(id, name, ProviderType.APPLE, clock.now())
        accounts.add(account, AppleCredentials("issuer", "KEYID", key))
        return account
    }

    suspend fun play(id: String, email: String = "$id@example.com"): AccountModel {
        val account = AccountModel(id, "Play $id", ProviderType.GOOGLE_PLAY, clock.now())
        accounts.add(account, GooglePlayCredentials(serviceAccount(email)))
        return account
    }

    suspend fun gitHub(id: String, token: String = "token-$id"): AccountModel {
        val account = AccountModel(id, "GitHub $id", ProviderType.GITHUB, clock.now(), authMethod = AccountAuthMethod.ACCESS_TOKEN)
        accounts.add(account, CodeHostCredentials(CodeHostKind.GITHUB, token))
        return account
    }

    suspend fun project(id: String, vararg items: StackProjectItem, icon: StackProjectIcon? = null) =
        StackProject(id, "Trailhead", items.toList(), clock.now(), 0, favoriteItems = items.take(1), icon = icon).also {
            database.projectDao().save(it.toEntities())
        }

    suspend fun refuse(table: String) = database.useWriterConnection { connection ->
        connection.usePrepared(
            "CREATE TRIGGER refuse_$table BEFORE INSERT ON $table BEGIN SELECT RAISE(ABORT, 'disk full'); END",
        ) { it.step() }
    }

    override fun close() {
        database.close()
        folder.deleteRecursively()
    }

    companion object {
        fun serviceAccount(email: String) = """{"type":"service_account","client_email":"$email","private_key":"not a key"}"""
    }
}

internal class RecordingHost : BackupHost {
    var hasScreenLock = true
    var isAnalyticsEnabled: Boolean? = null
    var profile: String? = null

    override suspend fun canLockApp(): Boolean = hasScreenLock

    override suspend fun setAnalyticsEnabled(isEnabled: Boolean) {
        isAnalyticsEnabled = isEnabled
    }

    override suspend fun onProfileRestored(profile: String) {
        this.profile = profile
    }
}

/** No encryption, for what is not about it: the key derivation is slow on purpose. */
internal object PlainContainer : ExportContainer {
    override suspend fun open(file: ByteArray, password: String): ByteArray = file

    override suspend fun seal(content: ByteArray, password: String): ByteArray = content

    override suspend fun openAccount(file: ByteArray, password: String): ScexportFile = throw ExportFileException.InvalidJson()

    override suspend fun sealAccount(account: ScexportFile, password: String): ByteArray = throw ExportFileException.EncryptionFailed()
}
