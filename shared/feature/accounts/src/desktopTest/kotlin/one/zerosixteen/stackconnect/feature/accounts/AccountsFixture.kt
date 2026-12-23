package one.zerosixteen.stackconnect.feature.accounts

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.error
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.ktor.client.call.save
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.backup.backupModule
import one.zerosixteen.stackconnect.core.common.AppInfo
import one.zerosixteen.stackconnect.core.common.ApplicationScope
import one.zerosixteen.stackconnect.core.common.Connectivity
import one.zerosixteen.stackconnect.core.common.PrivateConfig
import one.zerosixteen.stackconnect.core.common.commonModule
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.StackDatabase
import one.zerosixteen.stackconnect.core.database.createInMemoryDatabase
import one.zerosixteen.stackconnect.core.database.toEntity
import one.zerosixteen.stackconnect.core.fakedata.FakeAppStoreRatings
import one.zerosixteen.stackconnect.core.fakedata.FakeAppleSignIn
import one.zerosixteen.stackconnect.core.fakedata.FakeCatalog
import one.zerosixteen.stackconnect.core.fakedata.FakeClock
import one.zerosixteen.stackconnect.core.fakedata.FakeCoreConnector
import one.zerosixteen.stackconnect.core.fakedata.FakeDataMode
import one.zerosixteen.stackconnect.core.fakedata.FakeDataSeeder
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.flags.FlagSnapshot
import one.zerosixteen.stackconnect.core.flags.FlagSource
import one.zerosixteen.stackconnect.core.flags.ResolvedFlag
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.navigation.AccountFileInbox
import one.zerosixteen.stackconnect.core.navigation.AppRestart
import one.zerosixteen.stackconnect.core.navigation.ConnectAccountRoute
import one.zerosixteen.stackconnect.core.network.AppStoreRatings
import one.zerosixteen.stackconnect.core.networkaudit.AuditAppIdentity
import one.zerosixteen.stackconnect.core.networkaudit.AuditEvent
import one.zerosixteen.stackconnect.core.networkaudit.AuditEventSummary
import one.zerosixteen.stackconnect.core.networkaudit.AuditStorageStats
import one.zerosixteen.stackconnect.core.networkaudit.AuditStore
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.providers.CoreConnector
import one.zerosixteen.stackconnect.core.providers.appstore.AppleAutoSignInHost
import one.zerosixteen.stackconnect.core.providers.appstore.AppleSignInFactory
import one.zerosixteen.stackconnect.core.providers.google.GoogleAccountSignIn
import one.zerosixteen.stackconnect.core.providers.google.GoogleLogin
import one.zerosixteen.stackconnect.core.providers.google.GoogleSensitiveAccess
import one.zerosixteen.stackconnect.core.providers.google.GoogleSignInResult
import one.zerosixteen.stackconnect.core.providers.providersModule
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.secrets.SecretStore
import one.zerosixteen.stackconnect.core.security.OwnerAuthenticator
import one.zerosixteen.stackconnect.core.security.OwnerCheck
import one.zerosixteen.stackconnect.core.security.SecretClipboard
import one.zerosixteen.stackconnect.core.sync.NoSyncScheduler
import one.zerosixteen.stackconnect.core.sync.SyncScheduler
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.data.ProjectPhotoStore
import one.zerosixteen.stackconnect.core.sync.syncModule
import one.zerosixteen.stackconnect.core.testing.FakeConnectivity
import one.zerosixteen.stackconnect.core.testing.FakePreferenceStore
import one.zerosixteen.stackconnect.core.testing.FakeSecretStore
import one.zerosixteen.stackconnect.core.testing.FixedClock
import one.zerosixteen.stackconnect.core.testing.testDispatchers
import one.zerosixteen.stackconnect.feature.accounts.platform.ChosenFile
import one.zerosixteen.stackconnect.feature.accounts.wizard.WizardViewModel
import org.koin.core.Koin
import org.koin.core.KoinApplication
import org.koin.core.parameter.parametersOf
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import java.security.KeyPairGenerator
import java.security.spec.ECGenParameterSpec
import java.util.Base64
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant

/** The real module on the demo services, an empty database and stores in memory. */
@OptIn(ExperimentalCoroutinesApi::class)
internal class AccountsFixture(private val test: TestScope, mode: FakeDataMode = FakeDataMode(isEnabled = true)) : AutoCloseable {
    val dispatcher = UnconfinedTestDispatcher(test.testScheduler)
    val clock = FixedClock()
    val secrets = FakeSecretStore()
    val preferences = FakePreferenceStore()
    val flags = SwitchedFlags()
    val owner = ScriptedOwner()
    val clipboard = RecordingClipboard()
    val analytics = RecordingAnalytics()
    val google = ScriptedGoogle()
    val audit = RecordingAudit()

    /** Before the first sign-in. */
    var appleSignIn: AppleSignInFactory = FakeAppleSignIn.factory
    val database: StackDatabase = createInMemoryDatabase(dispatcher)

    private val fakes = module {
        single { testDispatchers(dispatcher) }
        single<Clock> { clock }
        single<CoroutineScope>(ApplicationScope) { test.backgroundScope + dispatcher }
        single { AppInfo("example.app", "1.0.0", 1, isDebug = false, osVersion = "") }
        single { PrivateConfig() }
        single<SecretStore> { secrets }
        single<PreferenceStore> { preferences }
        single { database }
        single { CacheStore(database.cacheBlobDao(), clock) }
        single<Connectivity> { FakeConnectivity() }
        single<FeatureFlags> { flags }
        single<AnalyticsTracker> { analytics }
        single<OwnerAuthenticator> { owner }
        single<SecretClipboard> { clipboard }
        single<GoogleAccountSignIn> { google }
        single { AppleAutoSignInHost(MutableStateFlow(true), onRenewed = {}) }
        single<AppleSignInFactory> { appleSignIn }
        single<SyncScheduler> { NoSyncScheduler }
        single { AppRestart() }
        single { AccountFileInbox() }
        single<AuditStore> { audit }
        single { AuditAppIdentity(applicationIds = emptyList()) }
        single { ProjectPhotoStore({ error("No photos here") }, dispatcher) }
        single<CoreConnector> { FakeCoreConnector(FakeCatalog(mode, FakeClock(clock.now())), mode, clock) }
        single<AppStoreRatings> { FakeAppStoreRatings(FakeCatalog(mode, FakeClock(clock.now()))) }
    }

    val application: KoinApplication = koinApplication {
        modules(commonModule, providersModule, syncModule, backupModule, accountsModule, fakes)
    }
    val koin: Koin = application.koin

    private val viewModels = mutableListOf<ViewModel>()

    fun <T : ViewModel> T.watched(): T = also(viewModels::add)

    val accounts: AccountRepository get() = koin.get()

    init {
        Dispatchers.setMain(dispatcher)
    }

    suspend fun seed(mode: FakeDataMode = FakeDataMode(isEnabled = true)) = FakeDataSeeder(database, secrets, mode, clock).seed()

    suspend fun add(id: String, provider: ProviderType, change: (AccountModel) -> AccountModel = { it }): AccountModel =
        change(AccountModel(id, "Account $id", provider, clock.now())).also { database.accountDao().save(it.toEntity()) }

    fun wizard(route: ConnectAccountRoute, saved: SavedStateHandle = SavedStateHandle()): WizardViewModel =
        koin.get<WizardViewModel> { parametersOf(route, saved) }.watched()

    override fun close() {
        // Before the main dispatcher and the database go: they still listen.
        viewModels.forEach { it.viewModelScope.cancel() }
        Dispatchers.resetMain()
        koin.close()
        database.close()
    }
}

internal fun accountsTest(block: suspend TestScope.(AccountsFixture) -> Unit) = runTest { AccountsFixture(this).use { block(it) } }

/** What the release has, until a test changes it. */
internal class SwitchedFlags : FeatureFlags {
    override val changes =
        MutableStateFlow(FlagSnapshot(FeatureFlag.entries.associateWith { ResolvedFlag(it.releaseDefault, FlagSource.DEFAULT) }))

    operator fun set(flag: FeatureFlag, isOn: Boolean) =
        changes.update { FlagSnapshot(it.flags + (flag to ResolvedFlag(isOn, FlagSource.DEFAULT))) }
}

/** What was written in the audit of the user. */
internal class RecordingAudit : AuditStore {
    val events = mutableListOf<AuditEvent>()
    override val revision = MutableStateFlow(0L)

    override suspend fun append(event: AuditEvent) {
        events += event
    }

    override suspend fun summaries(since: Instant) = events.map { it.summary }

    override suspend fun event(summary: AuditEventSummary) = events.find { it.id == summary.id }

    override suspend fun count(before: Instant) = 0

    override suspend fun purge(before: Instant) = 0

    override suspend fun deleteAll() = events.clear()

    override suspend fun stats() = AuditStorageStats()
}

internal class ScriptedOwner(override var isAvailable: Boolean = true, var answer: OwnerCheck = OwnerCheck.SUCCESS) : OwnerAuthenticator {
    var asked = 0
    var openedSettings = 0

    override suspend fun authenticate(reason: UiText): OwnerCheck {
        asked++
        return answer
    }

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

internal class RecordingAnalytics : AnalyticsTracker {
    val events = mutableListOf<AnalyticsEvent>()

    override fun track(event: AnalyticsEvent) {
        events += event
    }
}

/** Google as a test wants it to answer. */
internal class ScriptedGoogle : GoogleAccountSignIn {
    override var isConfigured = false
    var result: GoogleSignInResult = GoogleSignInResult.Cancelled
    var expectedLogin: String? = null
    var choosesAccount = false
    val signedOut = mutableListOf<String>()

    override suspend fun signIn(provider: ProviderType, expectedLoginId: String?, choosesAccount: Boolean): GoogleSignInResult {
        expectedLogin = expectedLoginId
        this.choosesAccount = choosesAccount
        return result
    }

    override suspend fun grantMissingAccess(login: GoogleLogin, provider: ProviderType) = result

    override suspend fun hasAccess(loginId: String, access: GoogleSensitiveAccess) = true

    override suspend fun requestAccess(loginId: String, access: GoogleSensitiveAccess) = result

    override suspend fun signOut(loginId: String) {
        signedOut += loginId
    }
}

/** Keys that nobody uses, made for each run. */
internal object TestKeys {
    const val ISSUER_ID = "00000000-0000-4000-8000-000000000000"
    const val KEY_ID = "ABCDE12345"
    val appStore: String by lazy { pem(KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }) }
    private val google: String by lazy { pem(KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }) }

    fun serviceAccount(email: String = "robot@example.iam.example", projectId: String = "example-project"): String = buildJsonObject {
        put("type", "service_account")
        put("project_id", projectId)
        put("private_key_id", "0123456789abcdef")
        put("private_key", google)
        put("client_email", email)
        put("client_id", "1234567890")
        put("token_uri", "https://token.example")
    }.toString()

    private fun pem(generator: KeyPairGenerator): String {
        val body = Base64.getMimeEncoder(64, "\n".toByteArray()).encodeToString(generator.generateKeyPair().private.encoded)
        return "-----BEGIN ${"PRIVATE"} KEY-----\n$body\n-----END ${"PRIVATE"} KEY-----\n"
    }
}

internal class TextFile(private val name: String, private val content: ByteArray?) : ChosenFile {
    override suspend fun name() = name

    override suspend fun read(limit: Int) = content?.takeIf { it.size <= limit }
}
