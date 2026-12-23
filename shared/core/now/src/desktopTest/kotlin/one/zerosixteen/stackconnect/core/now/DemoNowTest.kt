package one.zerosixteen.stackconnect.core.now

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.common.AppActive
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.ApplicationScope
import one.zerosixteen.stackconnect.core.common.Connectivity
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.database.StackDatabase
import one.zerosixteen.stackconnect.core.database.createInMemoryDatabase
import one.zerosixteen.stackconnect.core.deliveries.deliveriesModule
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
import one.zerosixteen.stackconnect.core.model.AppStoreDownloadsResult
import one.zerosixteen.stackconnect.core.model.NowWidgetKind
import one.zerosixteen.stackconnect.core.model.NowWidgetTarget
import one.zerosixteen.stackconnect.core.model.RemoteConfigSummary
import one.zerosixteen.stackconnect.core.model.TestFlightSummary
import one.zerosixteen.stackconnect.core.now.NowLayouts.add
import one.zerosixteen.stackconnect.core.now.data.FirebaseNumbersRepository
import one.zerosixteen.stackconnect.core.now.data.NowLayoutStore
import one.zerosixteen.stackconnect.core.now.data.NowReadStates
import one.zerosixteen.stackconnect.core.now.data.NowRepository
import one.zerosixteen.stackconnect.core.now.data.ServiceSnapshotRefresher
import one.zerosixteen.stackconnect.core.now.data.ServiceSnapshotSource
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import one.zerosixteen.stackconnect.core.providers.AccountIssue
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
import one.zerosixteen.stackconnect.core.sync.data.AccountAttention
import one.zerosixteen.stackconnect.core.sync.syncModule
import one.zerosixteen.stackconnect.core.testing.FakeConnectivity
import one.zerosixteen.stackconnect.core.testing.FakePreferenceStore
import one.zerosixteen.stackconnect.core.testing.FakeSecretStore
import one.zerosixteen.stackconnect.core.testing.FixedClock
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import java.util.Collections
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

/** Now as the app wires it, on the stored data of the demo. */
class DemoNowTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mode = FakeDataMode(isEnabled = true)
    private val clock = FixedClock(Clock.System.now())
    private val preferences = FakePreferenceStore()
    private val source = CountingSource()

    /** Counts the questions, and answers them only while told so. */
    private class CountingSource : ServiceSnapshotSource {
        val asked: MutableList<String> = Collections.synchronizedList(mutableListOf())
        var fails = false

        private fun <T> answer(name: String, value: T): Outcome<T> {
            asked += name
            return if (fails) Outcome.Failure(AppError.Network()) else Outcome.Success(value)
        }

        override suspend fun testFlight(accountId: String, appId: String) = answer("testflight.$appId", TestFlightSummary(null, 1, 0))

        override suspend fun downloads(accountId: String, appId: String): Outcome<AppStoreDownloadsResult> =
            answer("downloads.$appId", AppStoreDownloadsResult.AwaitingData)

        override suspend fun remoteConfig(accountId: String, projectId: String) =
            answer("remoteconfig.$projectId", RemoteConfigSummary(parameterCount = 1, conditionCount = 0))
    }

    private object AllFlags : FeatureFlags {
        override val changes = MutableStateFlow(FlagSnapshot(FeatureFlag.entries.associateWith { ResolvedFlag(true, FlagSource.OVERRIDE) }))
    }

    private val koin = koinApplication {
        modules(
            syncModule,
            deliveriesModule,
            nowDataModule,
            module {
                single(ApplicationScope) { scope }
                single<Clock> { clock }
                single<Connectivity> { FakeConnectivity() }
                single<Flow<Boolean>>(AppActive) { flowOf(true) }
                single<StackDatabase> { createInMemoryDatabase(Dispatchers.Default) }
                single { CacheStore(get<StackDatabase>().cacheBlobDao(), get()) }
                single<SecretStore> { FakeSecretStore() }
                single<PreferenceStore> { preferences }
                single<AnalyticsTracker> {
                    object : AnalyticsTracker {
                        override fun track(event: AnalyticsEvent) = Unit
                    }
                }
                single<AccountAttention> {
                    object : AccountAttention {
                        override val accountIds = flowOf(emptySet<String>())
                        override val issues = flowOf(emptyMap<String, AccountIssue>())
                    }
                }
                single { AppleSessionStatus(get()) }
                single { CustomerReviewsProvider(get(), get()) }
                single<FeatureFlags> { AllFlags }
                single<CodeHostRules> { CoreCodeHostRules(Dispatchers.Default) }
                single { CoreConnectionFactory(core(get(), get(), get())) }
                single<AccountConnections> { StoredAccountConnections(get(), get<CoreConnectionFactory>()) }
                single<CodeHostConnections> { StoredCodeHostConnections(get(), get<CoreConnectionFactory>(), scope) }
                single<ServiceSnapshotSource> { source }
            },
        )
    }.koin

    private fun core(secrets: SecretStore, status: AppleSessionStatus, connectivity: Connectivity) = CoreConnectionDependencies(
        connector = FakeCoreConnector(FakeCatalog(mode, FakeClock(clock.now())), mode, clock),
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
    private val repository get() = koin.get<NowRepository>()
    private val project = NowWidgetTarget.FirebaseProject(FakeAccountIds.FIREBASE, "trailhead-prod-4f2a1")

    @AfterTest
    fun close() {
        scope.cancel()
        koin.close()
    }

    private fun demo(test: suspend CoroutineScope.() -> Unit) = runBlocking {
        FakeDataSeeder(koin.get(), koin.get(), mode, clock).seed()
        test()
    }

    @Test
    fun everyWidgetHasSomethingToShow() = demo {
        val board = repository.snapshots.first().board
        val empty = NowWidgetGroup.entries.flatMap { it.kinds }.filter { board.preview(it)?.isEmpty != false }
        assertEquals(emptyList(), empty)
        assertEquals(
            NowMetric.Kind.entries.toSet(),
            board.feed
                .cards(NowSection.NUMBERS)
                .map {
                    (it.content as NowCardContent.Metric).metric.kind
                }.toSet(),
        )
    }

    @Test
    fun aDismissedCardLeavesTheFeedAndCanComeBack() = demo {
        val states = koin.get<NowReadStates>()
        val card = repository.snapshots
            .first()
            .board.feed
            .cards(NowSection.LIVE)
            .first()
        states.dismiss(card.id)
        assertFalse(
            card in repository.snapshots
                .first { card !in it.board.feed.cards(NowSection.LIVE) }
                .board.feed
                .cards(NowSection.LIVE),
        )
        states.restore(card.id)
        assertTrue(
            repository.snapshots
                .first { snapshot ->
                    snapshot.board.feed
                        .cards(NowSection.LIVE)
                        .any { it.id == card.id }
                }.board.feed
                .cards(NowSection.LIVE)
                .isNotEmpty(),
        )
    }

    @Test
    fun theLastOpeningMovesOnceForEachStart() = demo {
        val states = koin.get<NowReadStates>()
        preferences.set(PreferenceKeys.nowLastOpenedAt, 5)
        states.opened()
        val first = preferences.observe(PreferenceKeys.nowLastOpenedAt).first()
        clock.advanceBy(1.hours)
        states.opened()
        assertEquals(first, preferences.observe(PreferenceKeys.nowLastOpenedAt).first())
        assertEquals(
            5L,
            states.state
                .first()
                .previousOpening
                ?.toEpochMilliseconds(),
        )
    }

    @Test
    fun onlyOldSnapshotsAreAskedAgain() = demo {
        val refresher = koin.get<ServiceSnapshotRefresher>()
        refresher.refreshStale()
        val missing = source.asked.toList()
        assertTrue(missing.isNotEmpty() && missing.none { it.startsWith("testflight.6479201101") }, "The demo has just read it: $missing")
        source.asked.clear()
        refresher.refreshStale()
        assertEquals(emptyList(), source.asked.toList())
        clock.advanceBy(16.minutes)
        refresher.refreshStale(setOf(project))
        assertTrue(source.asked.any { it == "testflight.6479201101" } && source.asked.none { it.startsWith("downloads") })
        assertEquals("remoteconfig.${project.projectId}", source.asked.first { it.startsWith("remoteconfig") })
    }

    @Test
    fun aFailureKeepsWhatIsStoredAndWaits() = demo {
        val refresher = koin.get<ServiceSnapshotRefresher>()
        val before = caches.observeAll(CacheTypes.serviceSnapshot).first().toSet()
        clock.advanceBy(16.minutes)
        source.fails = true
        refresher.refreshStale()
        assertEquals(before, caches.observeAll(CacheTypes.serviceSnapshot).first().toSet())
        source.asked.clear()
        clock.advanceBy(14.minutes)
        refresher.refreshStale()
        assertEquals(emptyList(), source.asked.toList())
        clock.advanceBy(2.minutes)
        refresher.refreshStale()
        assertTrue(source.asked.isNotEmpty())
    }

    @Test
    fun theNumbersOfAProjectAreReadEvery15Minutes() = demo {
        val numbers = koin.get<FirebaseNumbersRepository>()

        suspend fun stored() = assertNotNull(
            caches.find(CacheTypes.firebaseNumbers, CacheIds.firebaseNumbers(project.accountId, project.projectId)),
        )
        val before = stored()
        clock.advanceBy(10.minutes)
        numbers.refreshStale(setOf(project))
        assertEquals(before, stored())
        clock.advanceBy(10.minutes)
        numbers.refreshStale(setOf(project))
        assertEquals(clock.now().toEpochMilliseconds(), stored().metrics?.updatedAt?.toEpochMilliseconds())
        assertEquals(before.versionStability, stored().versionStability, "The versions wait 6 hours")
    }

    @Test
    fun theLayoutSurvivesWithoutTheKindsOfANewerVersion() = demo {
        val store = koin.get<NowLayoutStore>()
        store.update { it.add(NowWidgetKind.REALTIME, project) }
        val widgets = store.layout.first().widgets
        assertEquals(NowWidgetKind.REALTIME to project, widgets.last().kind to widgets.last().target)
        val hologram = """{"id":"1","kind":"hologram"}"""
        val planet = """{"id":"2","kind":"realtime","target":{"type":"planet"}}"""
        val live = """{"id":"3","kind":"live"}"""
        preferences.set(PreferenceKeys.nowWidgetLayout, """{"version":2,"widgets":[$hologram,$planet,$live]}""")
        assertEquals(
            listOf("3"),
            store.layout
                .first()
                .widgets
                .map { it.id },
        )
    }
}
