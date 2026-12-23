package one.zerosixteen.stackconnect.feature.now

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.AnalyticsValue
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.common.AppActive
import one.zerosixteen.stackconnect.core.common.ApplicationScope
import one.zerosixteen.stackconnect.core.common.Connectivity
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.StackDatabase
import one.zerosixteen.stackconnect.core.database.createInMemoryDatabase
import one.zerosixteen.stackconnect.core.deliveries.deliveriesModule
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
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import one.zerosixteen.stackconnect.core.providers.AccountIssue
import one.zerosixteen.stackconnect.core.providers.CoreConnectionDependencies
import one.zerosixteen.stackconnect.core.providers.CoreConnectionFactory
import one.zerosixteen.stackconnect.core.providers.StoredAccountConnections
import one.zerosixteen.stackconnect.core.providers.appstore.AppleAutoSignIn
import one.zerosixteen.stackconnect.core.providers.appstore.AppleAutoSignInHost
import one.zerosixteen.stackconnect.core.providers.appstore.ApplePasswordStore
import one.zerosixteen.stackconnect.core.providers.appstore.AppleSessionReferences
import one.zerosixteen.stackconnect.core.providers.appstore.AppleSessionRenewal
import one.zerosixteen.stackconnect.core.providers.appstore.AppleSessionStatus
import one.zerosixteen.stackconnect.core.providers.appstore.AppleSignInFactory
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostConnections
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostRules
import one.zerosixteen.stackconnect.core.providers.codehosts.StoredCodeHostConnections
import one.zerosixteen.stackconnect.core.providers.codehosts.core.CoreCodeHostRules
import one.zerosixteen.stackconnect.core.providers.google.GoogleAccessTokens
import one.zerosixteen.stackconnect.core.providers.reviews.CustomerReviewsProvider
import one.zerosixteen.stackconnect.core.rustcore.AppleSessionStore
import one.zerosixteen.stackconnect.core.secrets.SecretStore
import one.zerosixteen.stackconnect.core.sync.data.AccountAttention
import one.zerosixteen.stackconnect.core.sync.syncModule
import one.zerosixteen.stackconnect.core.testing.FakeConnectivity
import one.zerosixteen.stackconnect.core.testing.FakePreferenceStore
import one.zerosixteen.stackconnect.core.testing.FakeSecretStore
import org.koin.core.Koin
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds

internal class RecordingTracker : AnalyticsTracker {
    private val events = mutableListOf<AnalyticsEvent>()

    override fun track(event: AnalyticsEvent) {
        synchronized(events) { events += event }
    }

    /** The details of each event of this [action]. */
    fun of(action: AnalyticsAction): List<Map<String, AnalyticsValue>> = synchronized(events) {
        events.map { it.parameters }.filter { it[AnalyticsParameterKey.ACTION_NAME] == action.value.analytics }
    }
}

internal class TestFlags(var enabled: Set<FeatureFlag> = FeatureFlag.entries.toSet()) : FeatureFlags {
    override val changes = MutableStateFlow(FlagSnapshot(FeatureFlag.entries.associateWith { ResolvedFlag(true, FlagSource.OVERRIDE) }))

    override fun isEnabled(flag: FeatureFlag) = flag in enabled
}

/** The Now tab as the app wires it, on the services of the demo. */
internal class Demo(mode: FakeDataMode) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val models = ViewModelStore()
    private val kept = mutableListOf<ViewModel>()
    private val clock = FakeClock(Clock.System.now())
    val connectivity = FakeConnectivity()
    val issues = MutableStateFlow<Map<String, AccountIssue>>(emptyMap())
    val tracker = RecordingTracker()
    val flags = TestFlags()

    val application = koinApplication {
        modules(
            syncModule,
            deliveriesModule,
            nowModule,
            services(mode),
            module {
                single(ApplicationScope) { scope }
                single<Clock> { Clock.System }
                single<Connectivity> { connectivity }
                single<Flow<Boolean>>(AppActive) { flowOf(true) }
                single<StackDatabase> { createInMemoryDatabase(Dispatchers.Default) }
                single { CacheStore(get<StackDatabase>().cacheBlobDao(), get()) }
                single<SecretStore> { FakeSecretStore() }
                single<PreferenceStore> { FakePreferenceStore() }
                single<AnalyticsTracker> { tracker }
                single<FeatureFlags> { flags }
                single<AccountAttention> {
                    object : AccountAttention {
                        override val accountIds = this@Demo.issues.map { it.keys }
                        override val issues = this@Demo.issues
                    }
                }
            },
        )
    }
    val koin: Koin = application.koin

    private fun services(mode: FakeDataMode) = module {
        single { AppleSessionStatus(get()) }
        single { AppleSessionStore(get()) }
        single { ApplePasswordStore(get()) }
        single { AppleSessionReferences(get(), get(), get(), get()) }
        single<AppleSignInFactory> { FakeAppleSignIn.factory }
        single { AppleSessionRenewal(get(), get(), get(), get()) }
        single { AppleAutoSignInHost(MutableStateFlow(true), onRenewed = {}) }
        single { AppleAutoSignIn(get(), get(), get(), get(), get(), get(), scope) }
        single { CustomerReviewsProvider(get(), get()) }
        single<CodeHostRules> { CoreCodeHostRules(Dispatchers.Default) }
        single {
            CoreConnectionFactory(
                CoreConnectionDependencies(
                    connector = FakeCoreConnector(FakeCatalog(mode, clock), mode, Clock.System),
                    connectivity = connectivity,
                    sessions = get(),
                    sessionStatus = get(),
                    googleTokens = Tokens,
                    io = Dispatchers.IO,
                ),
            )
        }
        single<AccountConnections> { StoredAccountConnections(get(), get<CoreConnectionFactory>()) }
        single<CodeHostConnections> { StoredCodeHostConnections(get(), get<CoreConnectionFactory>(), scope) }
    }

    private object Tokens : GoogleAccessTokens {
        override suspend fun accessToken(loginId: String) = "token"

        override suspend fun invalidate(loginId: String) = Unit
    }

    suspend fun seed(mode: FakeDataMode) = FakeDataSeeder(koin.get(), koin.get(), mode, koin.get()).seed()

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
internal fun demoTest(mode: FakeDataMode = FakeDataMode(isEnabled = true), test: suspend Demo.() -> Unit) {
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
internal suspend fun <T> Flow<T>.until(isReached: (T) -> Boolean): T = withTimeout(20.seconds) { first(isReached) }
