package one.zerosixteen.stackconnect.feature.googleplay

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewModelScope
import app.cash.turbine.test
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.put
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.ApplicationScope
import one.zerosixteen.stackconnect.core.common.Connectivity
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.map
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.StackDatabase
import one.zerosixteen.stackconnect.core.database.createInMemoryDatabase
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
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import one.zerosixteen.stackconnect.core.providers.CoreConnectionDependencies
import one.zerosixteen.stackconnect.core.providers.CoreConnectionFactory
import one.zerosixteen.stackconnect.core.providers.StoredAccountConnections
import one.zerosixteen.stackconnect.core.providers.appstore.AppleSessionStatus
import one.zerosixteen.stackconnect.core.providers.google.GoogleAccessTokens
import one.zerosixteen.stackconnect.core.providers.google.GoogleAccountSignIn
import one.zerosixteen.stackconnect.core.providers.google.GoogleSignInNotConfigured
import one.zerosixteen.stackconnect.core.providers.googleplay.PlayConnection
import one.zerosixteen.stackconnect.core.rustcore.AppleSessionStore
import one.zerosixteen.stackconnect.core.secrets.SecretStore
import one.zerosixteen.stackconnect.core.sync.SyncDependencies
import one.zerosixteen.stackconnect.core.sync.SyncService
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.play.PlayAccountSync
import one.zerosixteen.stackconnect.core.sync.syncModule
import one.zerosixteen.stackconnect.core.testing.FakeConnectivity
import one.zerosixteen.stackconnect.core.testing.FakePreferenceStore
import one.zerosixteen.stackconnect.core.testing.FakeSecretStore
import org.koin.core.Koin
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds

const val NORTHWIND = "fake.play.northwind"
const val TRAILHEAD = "com.northwind.trailhead"
const val LEDGER = "com.northwind.ledger"

class RecordingTracker : AnalyticsTracker {
    val events = mutableListOf<AnalyticsEvent>()

    override fun track(event: AnalyticsEvent) {
        synchronized(events) { events += event }
    }

    fun count(action: AnalyticsAction): Int = synchronized(events) {
        events.count { it.parameters[AnalyticsParameterKey.ACTION_NAME] == action.value.analytics }
    }
}

/** Every flag on, until a test turns the releases off. */
class TestFlags : FeatureFlags {
    override val changes = MutableStateFlow(snapshot(isOn = true))

    fun allowReleases(isOn: Boolean) {
        changes.value = snapshot(isOn)
    }

    private fun snapshot(isOn: Boolean) = FlagSnapshot(
        FeatureFlag.entries.associateWith {
            ResolvedFlag(isEnabled = isOn || it != FeatureFlag.GOOGLE_PLAY_RELEASE_WRITES, FlagSource.OVERRIDE)
        },
    )
}

/** The connection of the demo, with the answers a test puts in front of it. */
class ScriptedConnections(private val real: AccountConnections) : AccountConnections by real {
    var script: (PlayConnection) -> PlayConnection = { it }

    override suspend fun play(accountId: String): Outcome<PlayConnection> = real.play(accountId).map { script(it) }
}

/** This area as the app wires it, on the services of the demo. */
class Demo(mode: FakeDataMode) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val connectivity = FakeConnectivity()
    private val models = ViewModelStore()
    private val kept = mutableListOf<ViewModel>()
    val tracker = RecordingTracker()
    val flags = TestFlags()

    val application = koinApplication {
        modules(
            syncModule,
            googlePlayModule,
            module {
                single(ApplicationScope) { scope }
                single<Clock> { Clock.System }
                single<Connectivity> { connectivity }
                single<StackDatabase> { createInMemoryDatabase(Dispatchers.Default) }
                single { CacheStore(get<StackDatabase>().cacheBlobDao(), get()) }
                single<SecretStore> { FakeSecretStore() }
                single<PreferenceStore> { FakePreferenceStore() }
                single<AnalyticsTracker> { tracker }
                single<FeatureFlags> { flags }
                single<GoogleAccountSignIn> { GoogleSignInNotConfigured }
                single { ScriptedConnections(StoredAccountConnections(get(), CoreConnectionFactory(core(mode, get())))) }
                single<AccountConnections> { get<ScriptedConnections>() }
                // Only this area: the other accounts have nothing on its screens.
                single {
                    val database: StackDatabase = get()
                    val dependencies = SyncDependencies(
                        accounts = database.accountDao(),
                        syncs = listOf(get<PlayAccountSync>()),
                        steps = emptyList(),
                        notifications = get(),
                        expiredSessions = { false },
                        connectivity = connectivity,
                        analytics = tracker,
                        firstAppsLoaded = get(),
                        clock = get(),
                    )
                    SyncService(dependencies, scope)
                }
            },
        )
    }
    val koin: Koin = application.koin

    /** What Google answers instead of the demo. */
    fun answer(script: (PlayConnection) -> PlayConnection) {
        koin.get<ScriptedConnections>().script = script
    }

    suspend fun setAccount(change: (AccountModel) -> AccountModel) {
        val accounts = koin.get<AccountRepository>()
        val _ = accounts.find(NORTHWIND)?.let { accounts.update(change(it)) }
    }

    private fun core(mode: FakeDataMode, secrets: SecretStore) = CoreConnectionDependencies(
        connector = FakeCoreConnector(FakeCatalog(mode, FakeClock(Clock.System.now())), mode, Clock.System),
        connectivity = connectivity,
        sessions = AppleSessionStore(secrets),
        sessionStatus = AppleSessionStatus(koin.get()),
        googleTokens = object : GoogleAccessTokens {
            override suspend fun accessToken(loginId: String) = "token"

            override suspend fun invalidate(loginId: String) = Unit
        },
        io = Dispatchers.IO,
    )

    suspend fun seed(mode: FakeDataMode) {
        FakeDataSeeder(koin.get(), koin.get(), mode, koin.get()).seed()
        koin.get<SyncService>().sync().join()
    }

    fun <T : ViewModel> keep(model: T): T = model.also {
        kept += it
        models.put(it.toString(), it)
    }

    fun close() {
        val work = kept.map { it.viewModelScope.coroutineContext.job } + scope.coroutineContext.job
        models.clear()
        scope.cancel()
        // SQLite crashes the whole process when the database closes under a statement that still runs.
        runBlocking { withTimeout(20.seconds) { work.joinAll() } }
        koin.get<StackDatabase>().close()
        koin.close()
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
fun demoTest(mode: FakeDataMode = FakeDataMode(isEnabled = true), test: suspend Demo.() -> Unit) {
    Dispatchers.setMain(Dispatchers.Unconfined)
    val demo = Demo(mode)
    try {
        runBlocking {
            demo.seed(mode)
            demo.test()
        }
    } finally {
        demo.close()
        Dispatchers.resetMain()
    }
}

/** Real threads work here: a state is waited for. */
suspend fun <T> Flow<T>.until(isReached: (T) -> Boolean): T = withTimeout(20.seconds) { first(isReached) }

fun offline() = Outcome.Failure(AppError.Offline())

fun lost() = Outcome.Failure(AppError.Network())
