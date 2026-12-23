package one.zerosixteen.stackconnect.core.deliveries

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.ApplicationScope
import one.zerosixteen.stackconnect.core.common.Connectivity
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.database.StackDatabase
import one.zerosixteen.stackconnect.core.database.createInMemoryDatabase
import one.zerosixteen.stackconnect.core.fakedata.FakeAccountIds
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
import one.zerosixteen.stackconnect.core.model.AppDistributionRelease
import one.zerosixteen.stackconnect.core.model.BuildModel
import one.zerosixteen.stackconnect.core.model.DeliveryMemory
import one.zerosixteen.stackconnect.core.model.DeliveryTestFlightBuilds
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import one.zerosixteen.stackconnect.core.providers.CoreConnectionDependencies
import one.zerosixteen.stackconnect.core.providers.CoreConnectionFactory
import one.zerosixteen.stackconnect.core.providers.StoredAccountConnections
import one.zerosixteen.stackconnect.core.providers.appstore.AppleSessionStatus
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostConnections
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostRules
import one.zerosixteen.stackconnect.core.providers.codehosts.StoredCodeHostConnections
import one.zerosixteen.stackconnect.core.providers.codehosts.core.CoreCodeHostRules
import one.zerosixteen.stackconnect.core.providers.google.GoogleAccessTokens
import one.zerosixteen.stackconnect.core.providers.reviews.CustomerReviewsProvider
import one.zerosixteen.stackconnect.core.rustcore.AppleSessionStore
import one.zerosixteen.stackconnect.core.secrets.SecretStore
import one.zerosixteen.stackconnect.core.sync.SyncChange
import one.zerosixteen.stackconnect.core.sync.SyncMode
import one.zerosixteen.stackconnect.core.sync.SyncService
import one.zerosixteen.stackconnect.core.sync.syncModule
import one.zerosixteen.stackconnect.core.testing.FakeConnectivity
import one.zerosixteen.stackconnect.core.testing.FakePreferenceStore
import one.zerosixteen.stackconnect.core.testing.FakeSecretStore
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** The step after the sync as the app wires it, on the services of the demo. */
class DemoDeliveriesTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mode = FakeDataMode(isEnabled = true)
    private val told = mutableListOf<Delivery>()

    private object AllFlags : FeatureFlags {
        override val changes = MutableStateFlow(FlagSnapshot(FeatureFlag.entries.associateWith { ResolvedFlag(true, FlagSource.OVERRIDE) }))
    }

    private object NoAnalytics : AnalyticsTracker {
        override fun track(event: AnalyticsEvent) = Unit
    }

    private val koin = koinApplication {
        modules(
            syncModule,
            deliveriesModule,
            module {
                single(ApplicationScope) { scope }
                single<Clock> { Clock.System }
                single<Connectivity> { FakeConnectivity() }
                single<StackDatabase> { createInMemoryDatabase(Dispatchers.Default) }
                single { CacheStore(get<StackDatabase>().cacheBlobDao(), get()) }
                single<SecretStore> { FakeSecretStore() }
                single<PreferenceStore> { FakePreferenceStore() }
                single<AnalyticsTracker> { NoAnalytics }
                single { AppleSessionStatus(get()) }
                single { CustomerReviewsProvider(get(), get()) }
                single<FeatureFlags> { AllFlags }
                single<CodeHostRules> { CoreCodeHostRules(Dispatchers.Default) }
                single { CoreConnectionFactory(core(get(), get(), get())) }
                single<AccountConnections> { StoredAccountConnections(get(), get<CoreConnectionFactory>()) }
                single<CodeHostConnections> { StoredCodeHostConnections(get(), get<CoreConnectionFactory>(), scope) }
                single { DeliveryNotifier { told += it } }
            },
        )
    }.koin

    private fun core(secrets: SecretStore, status: AppleSessionStatus, connectivity: Connectivity) = CoreConnectionDependencies(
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

    private val caches get() = koin.get<CacheStore>()

    private suspend fun memory() = caches.find(CacheTypes.deliveryMemory, CacheIds.DELIVERY_MEMORY)

    private suspend fun deliveries() = koin.get<DeliverySource>().deliveries(Clock.System.now())

    @AfterTest
    fun close() {
        scope.cancel()
        koin.close()
    }

    private fun demo(test: suspend () -> Unit) = runBlocking {
        FakeDataSeeder(koin.get(), koin.get(), mode, koin.get()).seed()
        koin.get<SyncService>().sync().join()
        test()
    }

    @Test
    fun theDemoHasOneOfEachKind() = demo {
        val byRun = deliveries().associateBy { it.run.id }
        assertEquals(DeliveryState.RUNNING, byRun.getValue("8123").state)
        val ready = byRun.getValue("8119")
        assertEquals(DeliveryState.READY, ready.state)
        assertEquals(listOf("Amperia QA 3.6.0 (2041)"), ready.targets.map { "${it.app.name} ${it.versionLabel}" })
        assertEquals(DeliveryState.FAILED, byRun.getValue("8102").state)
        val play = byRun.getValue("42001-run-internal")
        assertEquals(DeliveryStore.GOOGLE_PLAY, play.store)
        assertEquals(
            "internal",
            play.targets
                .single()
                .build.track,
        )

        val memory = assertNotNull(memory())
        assertNotNull(memory.initializedAt)
        assertTrue(ready.id in memory.endedDeliveries && "8123" !in memory.endedDeliveries.keys.joinToString())
        assertTrue(ready.targets.all { it.app.key in memory.matchedApps })
        assertTrue(told.isEmpty(), "What had ended before the first look is no news")
    }

    @Test
    fun anEndIsToldOnceAndOnlyWhenTheAppIsAway() = demo {
        val ready = deliveries().first { it.run.id == "8119" }
        val before = assertNotNull(memory())

        suspend fun runAgain(mode: SyncMode, memory: DeliveryMemory) {
            caches.save(CacheTypes.deliveryMemory, CacheIds.DELIVERY_MEMORY, memory, accountId = null)
            koin.get<DeliveryTargetsSync>().run(mode, SyncChange())
        }
        runAgain(SyncMode.FULL, before.copy(endedDeliveries = before.endedDeliveries - ready.id))
        assertTrue(told.isEmpty())
        runAgain(SyncMode.LIGHTWEIGHT, before.copy(endedDeliveries = before.endedDeliveries - ready.id))
        assertEquals(listOf(ready.id), told.map { it.id })
        koin.get<DeliveryTargetsSync>().run(SyncMode.LIGHTWEIGHT, SyncChange())
        assertEquals(1, told.size)
    }

    @Test
    fun aBuildIsPolledWhileItProcesses() = demo {
        val asked = mutableListOf<String>()
        var answer: Outcome<List<BuildModel>> = Outcome.Failure(AppError.Offline())
        val source = object : DeliveryBuildSource {
            override suspend fun testFlight(accountId: String, appId: String) = answer.also { asked += appId }

            override suspend fun appDistribution(accountId: String, firebaseAppId: String): Outcome<List<AppDistributionRelease>> =
                Outcome.Success(emptyList())
        }
        val polling: DeliveryBuildPolling = DeliveryTargetsSync(koin.get(), source, caches, koin.get(), Clock.System)
        val now = Clock.System.now()
        assertFalse(polling.processing(now), "Every build of the demo is processed")

        fun build(state: String) = BuildModel("b", "7", "1.0", state, uploadedDate = now - 20.minutes)
        val id = CacheIds.deliveryTestFlight(FakeAccountIds.APP_STORE, "6479201106")
        val waiting: DeliveryTestFlightBuilds = null.merged(listOf(build("PROCESSING")), FakeAccountIds.APP_STORE, "6479201106", now)
        caches.save(CacheTypes.deliveryTestFlight, id, waiting, FakeAccountIds.APP_STORE)
        assertTrue(polling.processing(now))
        assertFalse(polling.processing(now + 400.minutes), "Stuck")
        assertFalse(polling.poll(now), "No connection: the known build stays")
        answer = Outcome.Success(listOf(build("PROCESSING")))
        assertFalse(polling.poll(now))
        answer = Outcome.Success(listOf(build("VALID")))
        assertTrue(polling.poll(now))
        assertFalse(polling.processing(now))
        assertEquals(List(3) { "6479201106" }, asked)
        val processed: Instant? = caches
            .find(CacheTypes.deliveryTestFlight, id)
            ?.builds
            ?.single()
            ?.processedAt
        assertNotNull(processed)
        assertNull(told.firstOrNull())
    }
}
