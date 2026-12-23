package one.zerosixteen.stackconnect.core.sync

import app.cash.turbine.test
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.serializer
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.ApplicationScope
import one.zerosixteen.stackconnect.core.common.Connectivity
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrThrow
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
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseChange
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseStatus
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.id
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
import one.zerosixteen.stackconnect.core.secrets.SecretRead
import one.zerosixteen.stackconnect.core.secrets.SecretStore
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.data.AppStoreAppRepository
import one.zerosixteen.stackconnect.core.sync.data.CodeRepositoryRepository
import one.zerosixteen.stackconnect.core.sync.data.CustomerReviewRepository
import one.zerosixteen.stackconnect.core.sync.data.PlayAppRepository
import one.zerosixteen.stackconnect.core.sync.data.PlayUserRepository
import one.zerosixteen.stackconnect.core.sync.play.PlayReleaseSummaries.Trigger
import one.zerosixteen.stackconnect.core.sync.play.PlayReleaseWriter
import one.zerosixteen.stackconnect.core.testing.FakeConnectivity
import one.zerosixteen.stackconnect.core.testing.FakePreferenceStore
import one.zerosixteen.stackconnect.core.testing.FakeSecretStore
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** The whole data layer as the app wires it, on the services of the demo. */
class DemoSyncTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val connectivity = FakeConnectivity()
    private val mode = FakeDataMode(isEnabled = true)
    private var releaseWrites = true
    private var start = Instant.DISTANT_PAST

    private val koin = koinApplication {
        modules(
            syncModule,
            module {
                single(ApplicationScope) { scope }
                single<Clock> { Clock.System }
                single<Connectivity> { connectivity }
                single<StackDatabase> { createInMemoryDatabase(Dispatchers.Default) }
                single { CacheStore(get<StackDatabase>().cacheBlobDao(), get()) }
                single<SecretStore> { FakeSecretStore() }
                single<PreferenceStore> { FakePreferenceStore() }
                single<AnalyticsTracker> { RecordingAnalytics() }
                single { AppleSessionStatus(get()) }
                single { CustomerReviewsProvider(get(), get()) }
                single<FeatureFlags> { TestFlags { releaseWrites } }
                single { CoreConnectionFactory(core(get(), get())) }
                single<AccountConnections> { StoredAccountConnections(get(), get<CoreConnectionFactory>()) }
                single<CodeHostConnections> { StoredCodeHostConnections(get(), get<CoreConnectionFactory>(), scope) }
                single<CodeHostRules> { CoreCodeHostRules(Dispatchers.Default) }
            },
        )
    }.koin

    private class TestFlags(private val isOn: () -> Boolean) : FeatureFlags {
        override val changes
            get() = MutableStateFlow(
                FlagSnapshot(FeatureFlag.entries.associateWith { ResolvedFlag(isOn(), FlagSource.OVERRIDE) }),
            )
    }

    private fun core(secrets: SecretStore, status: AppleSessionStatus) = CoreConnectionDependencies(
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

    @AfterTest
    fun close() {
        scope.cancel()
        // SQLite crashes the whole process when the database closes under a statement that still runs.
        runBlocking { withTimeout(20.seconds) { scope.coroutineContext.job.join() } }
        koin.get<StackDatabase>().close()
        // A module keeps its instances: without this the next test would get the closed database.
        koin.close()
    }

    private fun demo(test: suspend () -> Unit) = runBlocking {
        FakeDataSeeder(koin.get(), koin.get(), mode, koin.get()).seed()
        start = Clock.System.now()
        koin.get<SyncService>().sync().join()
        test()
    }

    private suspend fun account(provider: ProviderType): AccountModel =
        koin.get<AccountRepository>().all().first { it.providerType == provider }

    @Test
    fun everyStoreAccountSyncs() = demo {
        val lastRun = assertNotNull(
            koin
                .get<SyncService>()
                .state.value.lastRun,
        )
        assertTrue(lastRun.hasSucceeded, "$lastRun")
        val metadata = koin.get<AccountRepository>().syncMetadata.first()
        assertTrue(metadata.values.all { it.lastError == null && it.appsSynced > 0 })
        val apps = koin.get<AppStoreAppRepository>().observeApps().first()
        assertTrue(apps.isNotEmpty() && apps.all { it.appStoreState != null })
        assertTrue(
            koin
                .get<PlayAppRepository>()
                .observeApps()
                .first()
                .isNotEmpty(),
        )
        val reviews = koin.get<CustomerReviewRepository>().observeNewest(100).first()
        val play = account(ProviderType.GOOGLE_PLAY).id
        assertTrue(reviews.any { it.accountId == play } && reviews.any { it.accountId != play }, "Both stores")
    }

    @Test
    fun everyCodeHostAccountSyncs() = demo {
        val repositories = koin.get<CodeRepositoryRepository>()
        val hosts = listOf(ProviderType.GITHUB, ProviderType.GITLAB, ProviderType.AZURE_DEV_OPS)
        for (host in hosts) {
            val account = account(host)
            val items = repositories.observe(account.id).first()
            assertTrue(items.isNotEmpty(), "$host")
            assertEquals(items.map { it.repository.id }, repositories.refresh(account).getOrThrow().map { it.id })
            repositories.loadSummary(account.id, items.first().repository, isForced = true).getOrThrow()
        }
        val snapshots = repositories.observeSnapshots().first()
        assertEquals(repositories.observeAll().first().size, snapshots.size)
        assertTrue(snapshots.all { it.fetchedAt > start }, "Read by the sync, not only seeded")
        assertTrue(snapshots.any { !it.runProgress.isNullOrEmpty() })
    }

    @Test
    fun anAppStoreAppIsShownAndRefreshed() = demo {
        val repository = koin.get<AppStoreAppRepository>()
        val app = repository.observeApps().first().first { !it.isArchived && !it.isFavorite }
        repository.observeApp(app.accountId, app.id).test {
            assertEquals(app, awaitItem())
            assertTrue(repository.setFavorite(app, true))
            assertEquals(true, awaitItem()?.isFavorite)
            cancelAndIgnoreRemainingEvents()
        }
        repository.refreshVersions(app.accountId, app.id).getOrThrow()
        val version = repository.observeVersions(app.accountId, app.id).first().first()
        assertEquals(app.versionString, version.versionString)
        val build = repository.refreshBuild(app.accountId, version.id).getOrThrow()
        assertEquals(build, repository.observeBuild(app.accountId, version.id).first())
        val phased = repository.refreshPhasedRelease(app.accountId, version.id).getOrThrow()
        assertEquals(phased, repository.observePhasedRelease(app.accountId, version.id).first())
    }

    @Test
    fun aPlayAppIsReadAndChanged() = demo {
        val account = account(ProviderType.GOOGLE_PLAY)
        val repository = koin.get<PlayAppRepository>()
        val writer = koin.get<PlayReleaseWriter>()
        val packages = repository.observeApps(account.id).first().map { it.packageName }
        val packageName = packages.first { name ->
            repository.refreshTracks(account, name).getOrThrow()
            stagedRelease(name) != null
        }
        repository.refreshDetails(account, packageName).getOrThrow()
        repository.refreshListings(account, packageName).getOrThrow()
        val details = assertNotNull(repository.observeDetails(account.id, packageName).first())
        assertTrue(
            repository
                .observeListings(account.id, packageName)
                .first()
                .orEmpty()
                .isNotEmpty(),
        )
        assertEquals(details.defaultLanguage, writer.listingLanguages(account.id, packageName).first())

        val (track, codes) = assertNotNull(stagedRelease(packageName))
        val change = GooglePlayReleaseChange.Halt(codes)
        writer.apply(account, packageName, track, change).getOrThrow()
        assertNull(stagedRelease(packageName), "The stored track follows the change")
        releaseWrites = false
        val refused = writer.apply(account, packageName, track, GooglePlayReleaseChange.Resume(codes))
        assertEquals(AppError.Refused.Reason.NOT_ALLOWED_BY_ACCOUNT, assertIs<AppError.Refused>(refused.errorOrNull()).reason)

        assertEquals(0, repository.refreshReleases(account, packages, Trigger.AUTOMATIC).getOrThrow().requestCount, "The sync just asked")
        repository.addApp(account.id, "com.example.manual", "Manual").getOrThrow()
        repository.refreshApps(account).getOrThrow()
        assertTrue("com.example.manual" in repository.observeApps(account.id).first().map { it.packageName })
        repository.removeApp(account.id, "com.example.manual").getOrThrow()
        assertEquals(packages, repository.observeApps(account.id).first().map { it.packageName })
    }

    private suspend fun stagedRelease(packageName: String): Pair<String, List<String>>? {
        val tracks = koin.get<PlayAppRepository>().observeTracks(account(ProviderType.GOOGLE_PLAY).id, packageName).first()
        return tracks?.tracks.orEmpty().firstNotNullOfOrNull { track ->
            track.releases.firstOrNull { it.status == GooglePlayReleaseStatus.IN_PROGRESS }?.let { track.track to it.versionCodes }
        }
    }

    @Test
    fun aSectionOutOfScopeIsNeverAsked() = demo {
        val account = account(ProviderType.GOOGLE_PLAY).copy(appsBundles = listOf("com.example.other"))
        val answer = koin.get<PlayAppRepository>().refreshDetails(account, "com.example.none")
        assertIs<AppError.Refused>(answer.errorOrNull())
    }

    @Test
    fun peopleOfThePlayConsole() = demo {
        val account = account(ProviderType.GOOGLE_PLAY)
        val repository = koin.get<PlayUserRepository>()
        repository.refresh(account).getOrThrow()
        val users = assertNotNull(repository.observe(account.id).first()).users
        val first = users.first()
        repository.upsert(account.id, first.copy(email = first.email.uppercase(), partial = true))
        assertEquals(
            users.size,
            repository
                .observe(account.id)
                .first()
                ?.users
                ?.size,
        )
        repository.remove(account.id, first.email)
        assertEquals(
            users.size - 1,
            repository
                .observe(account.id)
                .first()
                ?.users
                ?.size,
        )
        assertIs<AppError.Validation>(repository.refresh(account.copy(googlePlayDeveloperId = null)).errorOrNull())
    }

    @Test
    fun aReplyIsStoredWithItsReview() = demo {
        val repository = koin.get<CustomerReviewRepository>()
        val account = account(ProviderType.APPLE)
        val review = repository
            .observeNewest(100)
            .first()
            .first { it.accountId == account.id && it.review.responseId == null }
            .review
        val answered = repository.reply(account, review, "Thank you").getOrThrow()
        assertEquals("Thank you", answered.responseBody)
        val appId = assertNotNull(review.appId)
        assertEquals(
            "Thank you",
            repository
                .observe(account.id, appId)
                .first()
                .first { it.id == review.id }
                .responseBody,
        )
        assertNull(repository.deleteReply(account, answered).getOrThrow().responseBody)
        val page = repository.load(account, appId, rating = 5).getOrThrow()
        assertTrue(page.items.all { it.rating == 5 && it.appId == appId })
    }

    @Test
    fun anAccountIsNeverStoredWithoutItsCredentials() = runBlocking {
        val repository = koin.get<AccountRepository>()
        val secrets = assertIs<FakeSecretStore>(koin.get<SecretStore>())
        val account = AccountModel("n", "New", ProviderType.APPLE, Clock.System.now())
        secrets.unreadable = SecretRead.Reason.LOCKED
        assertIs<AppError.Storage>(repository.add(account, "secret", serializer<String>()).errorOrNull())
        assertNull(repository.find("n"))
        secrets.unreadable = null
        assertIs<Outcome.Success<Unit>>(repository.add(account, "secret", serializer<String>()))
        assertEquals("New", repository.find("n")?.name)
        assertTrue("n" in repository.releaseAlertAccountIds.first(), "On until the user turns them off")
        repository.setReleaseAlerts("n", false).getOrThrow()
        repository.update(account.copy(name = "Renamed")).getOrThrow()
        assertTrue("n" !in repository.releaseAlertAccountIds.first())
    }
}
