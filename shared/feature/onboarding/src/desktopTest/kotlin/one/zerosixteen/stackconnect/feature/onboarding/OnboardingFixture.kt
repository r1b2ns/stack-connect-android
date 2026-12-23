package one.zerosixteen.stackconnect.feature.onboarding

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.UserPropertySetter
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
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.network.AppStoreRatings
import one.zerosixteen.stackconnect.core.networkaudit.AuditAppIdentity
import one.zerosixteen.stackconnect.core.networkaudit.AuditStore
import one.zerosixteen.stackconnect.core.networkaudit.FileAuditStore
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.providers.CoreConnector
import one.zerosixteen.stackconnect.core.providers.appstore.AppleAutoSignInHost
import one.zerosixteen.stackconnect.core.providers.appstore.AppleSignInFactory
import one.zerosixteen.stackconnect.core.providers.providersModule
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.secrets.SecretStore
import one.zerosixteen.stackconnect.core.security.OwnerAuthenticator
import one.zerosixteen.stackconnect.core.security.OwnerCheck
import one.zerosixteen.stackconnect.core.sync.NoSyncScheduler
import one.zerosixteen.stackconnect.core.sync.SyncScheduler
import one.zerosixteen.stackconnect.core.sync.data.ProjectPhotoStore
import one.zerosixteen.stackconnect.core.sync.syncModule
import one.zerosixteen.stackconnect.core.testing.FakeConnectivity
import one.zerosixteen.stackconnect.core.testing.FakePreferenceStore
import one.zerosixteen.stackconnect.core.testing.FakeSecretStore
import one.zerosixteen.stackconnect.core.testing.FixedClock
import one.zerosixteen.stackconnect.core.testing.testDispatchers
import one.zerosixteen.stackconnect.feature.onboarding.flow.OnboardingViewModel
import org.koin.core.Koin
import org.koin.core.parameter.parametersOf
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.time.Clock

/** The real modules on the demo services, an empty database and stores in memory. */
@OptIn(ExperimentalCoroutinesApi::class)
internal class OnboardingFixture(test: TestScope) : AutoCloseable {
    private val dispatcher = UnconfinedTestDispatcher(test.testScheduler)
    private val mode = FakeDataMode(isEnabled = true)
    private val secrets = FakeSecretStore()
    private val database: StackDatabase = createInMemoryDatabase(dispatcher)
    val clock = FixedClock()
    val preferences = FakePreferenceStore()
    val flags = SwitchedFlags()
    val owner = ScriptedOwner()
    val analytics = RecordingAnalytics()
    val isActive = MutableStateFlow(true)

    private val fakes = module {
        single { testDispatchers(dispatcher) }
        single<Clock> { clock }
        single<CoroutineScope>(ApplicationScope) { test.backgroundScope + dispatcher }
        single<Flow<Boolean>>(AppActive) { isActive }
        single { AppInfo("example.app", "1.0.0", 1, isDebug = false, osVersion = "") }
        single { PrivateConfig() }
        single<SecretStore> { secrets }
        single<PreferenceStore> { preferences }
        single { database }
        single { CacheStore(database.cacheBlobDao(), clock) }
        single<Connectivity> { FakeConnectivity() }
        single<FeatureFlags> { flags }
        single<AnalyticsTracker> { analytics }
        single<UserPropertySetter> { analytics }
        single<OwnerAuthenticator> { owner }
        single { AppleAutoSignInHost(MutableStateFlow(true), onRenewed = {}) }
        single<AppleSignInFactory> { FakeAppleSignIn.factory }
        single<SyncScheduler> { NoSyncScheduler }
        single { OpenWindows() }
        single<AuditStore> { FileAuditStore({ error("No audit here") }, dispatcher) }
        single { AuditAppIdentity(applicationIds = emptyList()) }
        single { ProjectPhotoStore({ error("No photos here") }, dispatcher) }
        single<CoreConnector> { FakeCoreConnector(FakeCatalog(mode, FakeClock(clock.now())), mode, clock) }
        single<AppStoreRatings> { FakeAppStoreRatings(FakeCatalog(mode, FakeClock(clock.now()))) }
    }

    val koin: Koin = koinApplication {
        modules(commonModule, providersModule, syncModule, backupModule, onboardingModule, fakes)
    }.koin

    private val viewModels = mutableListOf<OnboardingViewModel>()

    init {
        Dispatchers.setMain(dispatcher)
    }

    /** What the wizard does when the user connects accounts: the demo ones, all at once. */
    suspend fun connectAccounts() = FakeDataSeeder(database, secrets, mode, clock).seed()

    fun onboarding(saved: SavedStateHandle = SavedStateHandle()): OnboardingViewModel =
        koin.get<OnboardingViewModel> { parametersOf(saved) }.also(viewModels::add)

    /** The parameters of the last action, button or, without those, screen with this name. */
    fun event(name: String): Map<String, String>? {
        val events = analytics.events.map { event ->
            event.parameters.mapValues { (_, value) -> value.toString().substringAfter("value=").removeSuffix(")") }
        }
        return listOf("action_name", "button_name", "screen_name").firstNotNullOfOrNull { key -> events.lastOrNull { it[key] == name } }
    }

    override fun close() {
        // Before the main dispatcher and the database go: they still listen.
        viewModels.forEach { it.viewModelScope.cancel() }
        Dispatchers.resetMain()
        koin.close()
        database.close()
    }
}

internal fun onboardingTest(block: suspend TestScope.(OnboardingFixture) -> Unit) = runTest { OnboardingFixture(this).use { block(it) } }

internal class ScriptedOwner(override var isAvailable: Boolean = false, var answer: OwnerCheck = OwnerCheck.SUCCESS) : OwnerAuthenticator {
    override suspend fun authenticate(reason: UiText): OwnerCheck = answer

    override fun openScreenLockSettings() = Unit
}
