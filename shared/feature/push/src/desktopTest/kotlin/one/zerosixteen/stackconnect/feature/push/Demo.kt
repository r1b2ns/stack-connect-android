package one.zerosixteen.stackconnect.feature.push

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.UserPropertySetter
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsUserProperty
import one.zerosixteen.stackconnect.core.common.AppInfo
import one.zerosixteen.stackconnect.core.common.ApplicationScope
import one.zerosixteen.stackconnect.core.common.Connectivity
import one.zerosixteen.stackconnect.core.common.PrivateConfig
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.StackDatabase
import one.zerosixteen.stackconnect.core.database.createInMemoryDatabase
import one.zerosixteen.stackconnect.core.database.toModel
import one.zerosixteen.stackconnect.core.fakedata.FakeCatalog
import one.zerosixteen.stackconnect.core.fakedata.FakeClock
import one.zerosixteen.stackconnect.core.fakedata.FakeCoreConnector
import one.zerosixteen.stackconnect.core.fakedata.FakeDataMode
import one.zerosixteen.stackconnect.core.fakedata.FakeDataSeeder
import one.zerosixteen.stackconnect.core.fakedata.push.FAKE_PUSH_ADDRESS
import one.zerosixteen.stackconnect.core.fakedata.push.FakePushPlan
import one.zerosixteen.stackconnect.core.fakedata.push.FakePushService
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.flags.FlagSnapshot
import one.zerosixteen.stackconnect.core.flags.FlagSource
import one.zerosixteen.stackconnect.core.flags.ResolvedFlag
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.navigation.PushPaywallPage
import one.zerosixteen.stackconnect.core.navigation.PushPaywallResult
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import one.zerosixteen.stackconnect.core.providers.ConnectionFactory
import one.zerosixteen.stackconnect.core.providers.CoreConnectionDependencies
import one.zerosixteen.stackconnect.core.providers.CoreConnectionFactory
import one.zerosixteen.stackconnect.core.providers.StoredAccountConnections
import one.zerosixteen.stackconnect.core.providers.appstore.AppleSessionStatus
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostConnections
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostRules
import one.zerosixteen.stackconnect.core.providers.codehosts.StoredCodeHostConnections
import one.zerosixteen.stackconnect.core.providers.codehosts.core.CoreCodeHostRules
import one.zerosixteen.stackconnect.core.providers.google.GoogleAccessTokens
import one.zerosixteen.stackconnect.core.push.PushTokens
import one.zerosixteen.stackconnect.core.push.RelayAccess
import one.zerosixteen.stackconnect.core.push.entitlement.PushStore
import one.zerosixteen.stackconnect.core.push.hooks.NotificationAccess
import one.zerosixteen.stackconnect.core.push.live.LiveNotification
import one.zerosixteen.stackconnect.core.push.live.LiveNotifier
import one.zerosixteen.stackconnect.core.push.notify.Notifier
import one.zerosixteen.stackconnect.core.push.notify.PushChannel
import one.zerosixteen.stackconnect.core.push.notify.PushNotification
import one.zerosixteen.stackconnect.core.push.pushModule
import one.zerosixteen.stackconnect.core.push.relay.RelayRequest
import one.zerosixteen.stackconnect.core.push.relay.RelayResponse
import one.zerosixteen.stackconnect.core.push.relay.RelayTransport
import one.zerosixteen.stackconnect.core.rustcore.AppleSessionStore
import one.zerosixteen.stackconnect.core.secrets.SecretStore
import one.zerosixteen.stackconnect.core.sync.SyncScheduler
import one.zerosixteen.stackconnect.core.sync.syncModule
import one.zerosixteen.stackconnect.core.testing.FakeConnectivity
import one.zerosixteen.stackconnect.core.testing.FakePreferenceStore
import one.zerosixteen.stackconnect.core.testing.FakeSecretStore
import org.koin.core.Koin
import org.koin.dsl.binds
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

const val APP_STORE = "fake.asc.northwind"
const val PLAY = "fake.play.northwind"
const val GITHUB = "fake.github.northwind"
const val GITLAB = "fake.gitlab.northwind"
const val AZURE = "fake.azuredevops.northwind"

class RecordingNotifier : Notifier, LiveNotifier {
    val shown = mutableListOf<PushNotification>()
    val live = mutableListOf<LiveNotification>()
    val canceled = mutableListOf<String>()
    val staleAt = mutableMapOf<String, Instant>()

    override suspend fun show(notification: PushNotification) {
        shown += notification
    }

    override suspend fun show(notification: LiveNotification) {
        live += notification
    }

    override fun cancel(tag: String) {
        canceled += tag
    }

    override fun scheduleStale(key: String, at: Instant) {
        staleAt[key] = at
    }

    val blocked = mutableSetOf<PushChannel>()

    override fun isBlocked(channel: PushChannel) = channel in blocked

    override fun openSettings(channel: PushChannel) = Unit
}

class TestAccess(isAllowed: Boolean = true) : NotificationAccess {
    override val isAllowed = MutableStateFlow(isAllowed)

    override fun refresh() = Unit

    var opened = 0

    override fun openSettings() {
        opened++
    }
}

/** The push service of the demo, with what was asked of it and the answers a test puts in front. */
class WatchedPushService(private val service: FakePushService) : RelayTransport {
    val requests = mutableListOf<RelayRequest>()
    var answer: (RelayRequest) -> RelayResponse? = { null }
    val paths: List<String> get() = synchronized(requests) { requests.map { "${it.method} ${it.path}" } }

    override suspend fun send(request: RelayRequest): RelayResponse {
        synchronized(requests) { requests += request }
        return answer(request) ?: service.send(request)
    }
}

/** Google Play of the demo, where a purchase can wait for its payment. */
class WaitingStore(service: FakePushService) : PushStore by service {
    override val isPending = MutableStateFlow(false)
}

class TestFlags : FeatureFlags {
    override val changes = MutableStateFlow(FlagSnapshot(FeatureFlag.entries.associateWith { ResolvedFlag(true, FlagSource.DEFAULT) }))

    fun set(flag: FeatureFlag, isOn: Boolean) = changes.update { FlagSnapshot(it.flags + (flag to ResolvedFlag(isOn, FlagSource.DEFAULT))) }
}

/** What the billing feature gives. */
object TestPaywall : PushPaywallPage {
    @Composable
    override fun Content(source: String?, onEnd: (PushPaywallResult) -> Unit) = Text("The plans")
}

/** This module as the app wires it, on the services of the demo. */
class Demo(mode: FakeDataMode, plan: FakePushPlan, isForSale: Boolean = false) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val connectivity = FakeConnectivity()
    val notifier = RecordingNotifier()
    val service = FakePushService(plan, Clock.System, Duration.ZERO)
    val relay = WatchedPushService(service)
    val store = WaitingStore(service)
    val events = mutableListOf<AnalyticsEvent>()
    var syncRequests = 0

    val access = TestAccess()
    val flags = TestFlags()
    val properties = mutableMapOf<AnalyticsUserProperty, String>()
    private val models = ViewModelStore()
    private val kept = mutableListOf<ViewModel>()

    val application = koinApplication {
        allowOverride(true)
        modules(
            syncModule,
            pushModule,
            pushFeatureModule,
            module {
                single(ApplicationScope) { scope }
                single<Clock> { Clock.System }
                single<Connectivity> { connectivity }
                single { AppInfo("one.zerosixteen.stackconnect.test", "1.0", 1, isDebug = true, osVersion = "test") }
                single { PrivateConfig() }
                single<StackDatabase> { createInMemoryDatabase(Dispatchers.Default) }
                single { CacheStore(get<StackDatabase>().cacheBlobDao(), get()) }
                single<SecretStore> { FakeSecretStore() }
                single<PreferenceStore> { FakePreferenceStore() }
                single<AnalyticsTracker> {
                    object : AnalyticsTracker {
                        override fun track(event: AnalyticsEvent) {
                            synchronized(events) { events += event }
                        }
                    }
                }
                single { AppleSessionStatus(get()) }
                single<CodeHostRules> { CoreCodeHostRules(Dispatchers.Default) }
                single<ConnectionFactory> { CoreConnectionFactory(core(mode, get(), get())) }
                single<AccountConnections> { StoredAccountConnections(get(), get()) }
                single<CodeHostConnections> { StoredCodeHostConnections(get(), get<ConnectionFactory>(), scope) }
                single<SyncScheduler> {
                    object : SyncScheduler {
                        override fun schedulePeriodic() = Unit

                        override fun cancel() = Unit

                        override fun requestNow() {
                            syncRequests++
                        }
                    }
                }
                single { notifier } binds arrayOf(Notifier::class, LiveNotifier::class)
                single<NotificationAccess> { access }
                single<UserPropertySetter> {
                    object : UserPropertySetter {
                        override fun setUserProperties(properties: Map<AnalyticsUserProperty, String>) {
                            this@Demo.properties += properties
                        }
                    }
                }
                single<PushTokens> { service }
                single<FeatureFlags> { flags }
                single<PushStore> { store }
                if (isForSale) single<PushPaywallPage> { TestPaywall }
                single { RelayAccess(relay, FAKE_PUSH_ADDRESS) }
            },
        )
    }
    val koin: Koin = application.koin

    private fun core(mode: FakeDataMode, secrets: SecretStore, status: AppleSessionStatus) = CoreConnectionDependencies(
        connector = FakeCoreConnector(FakeCatalog(mode, FakeClock(Clock.System.now())), mode, Clock.System),
        connectivity = connectivity,
        sessions = AppleSessionStore(secrets),
        sessionStatus = status,
        googleTokens = object : GoogleAccessTokens {
            override suspend fun accessToken(loginId: String) = "token"

            override suspend fun invalidate(loginId: String) = Unit
        },
        io = Dispatchers.IO,
    )

    suspend fun seed(mode: FakeDataMode) {
        FakeDataSeeder(koin.get(), koin.get(), mode, koin.get()).seed()
        service.signIn(koin.get())
    }

    suspend fun account(id: String): AccountModel = koin
        .get<StackDatabase>()
        .accountDao()
        .find(id)!!
        .toModel()

    suspend fun repository(accountId: String, path: String): CodeRepository =
        koin
            .get<StackDatabase>()
            .codeRepositoryDao()
            .observe(accountId)
            .first()
            .map { it.toModel() }
            .first { it.fullPath == path }

    fun <T : ViewModel> keep(model: T): T = model.also {
        kept += it
        models.put(it.toString(), it)
    }

    fun count(action: AnalyticsAction): Int = synchronized(events) {
        events.count { it.parameters[AnalyticsParameterKey.ACTION_NAME] == action.value.analytics }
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
fun demoTest(
    mode: FakeDataMode = FakeDataMode(isEnabled = true),
    plan: FakePushPlan = FakePushPlan.YEARLY,
    test: suspend Demo.() -> Unit,
) {
    Dispatchers.setMain(Dispatchers.Unconfined)
    val demo = Demo(mode, plan)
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
