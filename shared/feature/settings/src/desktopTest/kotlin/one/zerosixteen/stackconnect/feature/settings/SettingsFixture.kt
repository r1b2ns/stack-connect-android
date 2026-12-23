package one.zerosixteen.stackconnect.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.UserPropertySetter
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsUserProperty
import one.zerosixteen.stackconnect.core.backup.BackupHost
import one.zerosixteen.stackconnect.core.backup.backupModule
import one.zerosixteen.stackconnect.core.common.AppActive
import one.zerosixteen.stackconnect.core.common.AppInfo
import one.zerosixteen.stackconnect.core.common.ApplicationScope
import one.zerosixteen.stackconnect.core.common.Connectivity
import one.zerosixteen.stackconnect.core.common.PrivateConfig
import one.zerosixteen.stackconnect.core.common.commonModule
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.StackDatabase
import one.zerosixteen.stackconnect.core.database.createInMemoryDatabase
import one.zerosixteen.stackconnect.core.designsystem.component.OpenWindows
import one.zerosixteen.stackconnect.core.fakedata.FakeAppStoreRatings
import one.zerosixteen.stackconnect.core.fakedata.FakeAppleSignIn
import one.zerosixteen.stackconnect.core.fakedata.FakeCatalog
import one.zerosixteen.stackconnect.core.fakedata.FakeClock
import one.zerosixteen.stackconnect.core.fakedata.FakeCoreConnector
import one.zerosixteen.stackconnect.core.fakedata.FakeDataMode
import one.zerosixteen.stackconnect.core.fakedata.FakeDataSeeder
import one.zerosixteen.stackconnect.core.files.ChosenFile
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.flags.FlagSnapshot
import one.zerosixteen.stackconnect.core.flags.FlagSource
import one.zerosixteen.stackconnect.core.flags.ResolvedFlag
import one.zerosixteen.stackconnect.core.navigation.AccountFileInbox
import one.zerosixteen.stackconnect.core.navigation.AppRestart
import one.zerosixteen.stackconnect.core.network.AppStoreRatings
import one.zerosixteen.stackconnect.core.networkaudit.AuditAppIdentity
import one.zerosixteen.stackconnect.core.networkaudit.AuditBody
import one.zerosixteen.stackconnect.core.networkaudit.AuditBodyContent
import one.zerosixteen.stackconnect.core.networkaudit.AuditCategory
import one.zerosixteen.stackconnect.core.networkaudit.AuditCredential
import one.zerosixteen.stackconnect.core.networkaudit.AuditCredentialKind
import one.zerosixteen.stackconnect.core.networkaudit.AuditDirection
import one.zerosixteen.stackconnect.core.networkaudit.AuditEvent
import one.zerosixteen.stackconnect.core.networkaudit.AuditEventKind
import one.zerosixteen.stackconnect.core.networkaudit.AuditHeader
import one.zerosixteen.stackconnect.core.networkaudit.AuditStore
import one.zerosixteen.stackconnect.core.networkaudit.FileAuditStore
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.providers.AccountIssue
import one.zerosixteen.stackconnect.core.providers.CoreConnector
import one.zerosixteen.stackconnect.core.providers.appstore.AppleAutoSignInHost
import one.zerosixteen.stackconnect.core.providers.appstore.AppleSignInFactory
import one.zerosixteen.stackconnect.core.providers.providersModule
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.secrets.AuthenticatorRepository
import one.zerosixteen.stackconnect.core.secrets.SecretAuthenticatorRepository
import one.zerosixteen.stackconnect.core.secrets.SecretStore
import one.zerosixteen.stackconnect.core.security.OwnerAuthenticator
import one.zerosixteen.stackconnect.core.security.OwnerCheck
import one.zerosixteen.stackconnect.core.security.SecretClipboard
import one.zerosixteen.stackconnect.core.sync.NoSyncScheduler
import one.zerosixteen.stackconnect.core.sync.SyncScheduler
import one.zerosixteen.stackconnect.core.sync.data.AccountAttention
import one.zerosixteen.stackconnect.core.sync.data.ProjectPhotoStore
import one.zerosixteen.stackconnect.core.sync.syncModule
import one.zerosixteen.stackconnect.core.testing.FakeConnectivity
import one.zerosixteen.stackconnect.core.testing.FakePreferenceStore
import one.zerosixteen.stackconnect.core.testing.FakeSecretStore
import one.zerosixteen.stackconnect.core.testing.FixedClock
import one.zerosixteen.stackconnect.core.testing.testDispatchers
import org.koin.core.Koin
import org.koin.core.parameter.parametersOf
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import java.nio.file.Files
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** The real modules on the demo services, an empty database and stores in memory. */
@OptIn(ExperimentalCoroutinesApi::class)
internal class SettingsFixture(test: TestScope) : AutoCloseable {
    private val dispatcher = UnconfinedTestDispatcher(test.testScheduler)
    private val mode = FakeDataMode(isEnabled = true)
    private val auditFolder = Files.createTempDirectory("audit").toFile()
    val database: StackDatabase = createInMemoryDatabase(dispatcher)
    val secrets = FakeSecretStore()
    val clock = FixedClock()
    val preferences = FakePreferenceStore()
    val flags = SwitchedFlags()
    val owner = ScriptedOwner()
    val clipboard = RecordingClipboard()
    val analytics = RecordingAnalytics()
    val attention = MutableStateFlow(emptySet<String>())
    val issues = MutableStateFlow(emptyMap<String, AccountIssue>())

    private val fakes = module {
        single { testDispatchers(dispatcher) }
        single<Clock> { clock }
        single<CoroutineScope>(ApplicationScope) { test.backgroundScope + dispatcher }
        single { AppInfo("example.app", "1.0.0", 1, isDebug = false, osVersion = "") }
        single { PrivateConfig() }
        single<SecretStore> { secrets }
        single<PreferenceStore> { preferences }
        single<AuthenticatorRepository> { SecretAuthenticatorRepository(get(), get()) }
        single { database }
        single { CacheStore(database.cacheBlobDao(), clock) }
        single<Connectivity> { FakeConnectivity() }
        single<FeatureFlags> { flags }
        single<AnalyticsTracker> { analytics }
        single<UserPropertySetter> { analytics }
        single<OwnerAuthenticator> { owner }
        single<SecretClipboard> { clipboard }
        single { AppleAutoSignInHost(MutableStateFlow(true), onRenewed = {}) }
        single<AppleSignInFactory> { FakeAppleSignIn.factory }
        single<SyncScheduler> { NoSyncScheduler }
        single { AppRestart() }
        single { AccountFileInbox() }
        single { OpenWindows() }
        single<BackupHost> { QuietBackupHost }
        single<AccountAttention> {
            object : AccountAttention {
                override val accountIds = attention
                override val issues = this@SettingsFixture.issues
            }
        }
        single<AuditStore> { FileAuditStore({ auditFolder }, dispatcher) }
        single { AuditAppIdentity(applicationIds = emptyList()) }
        single { ProjectPhotoStore({ error("No photos here") }, dispatcher) }
        single<CoreConnector> { FakeCoreConnector(FakeCatalog(mode, FakeClock(clock.now())), mode, clock) }
        single<AppStoreRatings> { FakeAppStoreRatings(FakeCatalog(mode, FakeClock(clock.now()))) }
    }

    val koin: Koin = koinApplication {
        modules(commonModule, providersModule, syncModule, backupModule, settingsModule, fakes)
    }.koin

    private val viewModels = mutableListOf<ViewModel>()

    init {
        Dispatchers.setMain(dispatcher)
    }

    fun <T : ViewModel> T.watched(): T = also(viewModels::add)

    inline fun <reified T : ViewModel> viewModel(vararg parameters: Any): T = koin.get<T> { parametersOf(*parameters) }.watched()

    suspend fun seed() = FakeDataSeeder(database, secrets, mode, clock).seed()

    /** The parameters of the last action or button with this name. */
    fun event(name: String): Map<String, String>? {
        val events = analytics.events.map { event ->
            event.parameters.mapValues { (_, value) -> value.toString().substringAfter("value=").removeSuffix(")") }
        }
        return listOf("action_name", "button_name").firstNotNullOfOrNull { key -> events.lastOrNull { it[key] == name } }
    }

    override fun close() {
        // Before the main dispatcher and the database go: they still listen.
        viewModels.forEach { it.viewModelScope.cancel() }
        Dispatchers.resetMain()
        koin.close()
        database.close()
        auditFolder.deleteRecursively()
    }
}

internal fun settingsTest(block: suspend TestScope.(SettingsFixture) -> Unit) = runTest { SettingsFixture(this).use { block(it) } }

/** What the release has, until a test changes it. */
internal class SwitchedFlags : FeatureFlags {
    override val changes =
        MutableStateFlow(FlagSnapshot(FeatureFlag.entries.associateWith { ResolvedFlag(it.releaseDefault, FlagSource.DEFAULT) }))

    operator fun set(flag: FeatureFlag, isOn: Boolean) =
        changes.update { FlagSnapshot(it.flags + (flag to ResolvedFlag(isOn, FlagSource.DEFAULT))) }
}

internal class ScriptedOwner(override var isAvailable: Boolean = true, var answer: OwnerCheck = OwnerCheck.SUCCESS) : OwnerAuthenticator {
    var openedSettings = 0

    override suspend fun authenticate(reason: UiText): OwnerCheck = answer

    override fun openScreenLockSettings() {
        openedSettings++
    }
}

internal class RecordingClipboard : SecretClipboard {
    val copied = mutableListOf<Pair<String, Duration>>()
    override var confirmsCopies = false

    override fun copy(text: String, clearAfter: Duration) {
        copied += text to clearAfter
    }
}

internal class RecordingAnalytics : AnalyticsTracker, UserPropertySetter {
    val events = mutableListOf<AnalyticsEvent>()
    val properties = mutableMapOf<AnalyticsUserProperty, String>()

    override fun track(event: AnalyticsEvent) {
        events += event
    }

    override fun setUserProperties(properties: Map<AnalyticsUserProperty, String>) {
        this.properties += properties
    }
}

private object QuietBackupHost : BackupHost {
    override suspend fun canLockApp(): Boolean = true

    override suspend fun setAnalyticsEnabled(isEnabled: Boolean) = Unit

    override suspend fun onProfileRestored(profile: String) = Unit
}

internal class TextFile(private val name: String, private val content: ByteArray?) : ChosenFile {
    override suspend fun name() = name

    override suspend fun read(limit: Int, onTooLarge: () -> Unit) =
        content?.takeIf { it.size <= limit } ?: null.also { if (content != null) onTooLarge() }
}

/** A request to a service, with a token that nobody can use. */
internal fun auditEvent(
    id: String,
    now: Instant,
    age: Duration = 1.minutes,
    category: AuditCategory = AuditCategory.APPLE,
    host: String = "api.example.com",
    status: Int = 200,
    sealedSecrets: String? = null,
    tokenLasts: Duration = 1.hours,
) = AuditEvent(
    id = id,
    kind = AuditEventKind.HTTP,
    direction = AuditDirection.OUTBOUND,
    category = category,
    date = now - age,
    durationMillis = 120,
    method = "GET",
    url = "https://$host/v1/apps",
    host = host,
    path = "/v1/apps",
    statusCode = status,
    bytesSent = 100,
    bytesReceived = 900,
    requestHeaders = listOf(AuditHeader("Accept", "json"), AuditHeader("Authorization", "Bearer [MASKED]", isSecret = true)),
    responseBody = AuditBody(AuditBodyContent.TEXT, """{"data":[]}""", 11, "application/json"),
    credential = AuditCredential(AuditCredentialKind.APP_STORE_CONNECT_JWT, now + tokenLasts),
    sealedSecrets = sealedSecrets,
)
