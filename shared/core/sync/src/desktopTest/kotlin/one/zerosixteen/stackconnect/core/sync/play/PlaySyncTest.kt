package one.zerosixteen.stackconnect.core.sync.play

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.database.toEntity
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountOrigin
import one.zerosixteen.stackconnect.core.model.AccountPermission
import one.zerosixteen.stackconnect.core.model.AccountRules
import one.zerosixteen.stackconnect.core.model.CustomerReviewModel
import one.zerosixteen.stackconnect.core.model.GooglePlayAppItem
import one.zerosixteen.stackconnect.core.model.GooglePlayQuotaCooldown
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseAlert
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseLifecycleState
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseModel
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseStatus
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseSummaryModel
import one.zerosixteen.stackconnect.core.model.GooglePlayTrackModel
import one.zerosixteen.stackconnect.core.model.GooglePlayTracksCache
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.newSightings
import one.zerosixteen.stackconnect.core.sync.SyncFixture
import one.zerosixteen.stackconnect.core.sync.SyncMode
import one.zerosixteen.stackconnect.core.sync.failure
import one.zerosixteen.stackconnect.core.sync.play.PlayReleaseSummaries.Trigger
import one.zerosixteen.stackconnect.core.sync.success
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class PlaySyncTest {
    private class ScriptedSource : PlaySource {
        var apps: Outcome<List<GooglePlayAppItem>> = success(emptyList())
        var summaries: suspend (packageName: String, track: String) -> Outcome<List<GooglePlayReleaseSummaryModel>> =
            { _, _ -> success(emptyList()) }
        var tracks: Outcome<List<GooglePlayTrackModel>> = success(emptyList())
        var reviews: List<CustomerReviewModel> = emptyList()
        val summaryCalls = mutableListOf<Pair<String, String>>()
        val trackCalls = mutableListOf<String>()
        val reviewCalls = mutableListOf<String>()

        override suspend fun apps() = apps

        override suspend fun iconUrl(packageName: String) = success("https://icons.example/$packageName")

        override suspend fun releaseSummaries(packageName: String, track: String): Outcome<List<GooglePlayReleaseSummaryModel>> {
            summaryCalls += packageName to track
            return summaries(packageName, track)
        }

        override suspend fun tracks(packageName: String): Outcome<List<GooglePlayTrackModel>> {
            trackCalls += packageName
            return tracks
        }

        override suspend fun newestReviews(packageName: String, limit: Int): Outcome<List<CustomerReviewModel>> {
            reviewCalls += packageName
            return success(reviews)
        }

        fun production(state: GooglePlayReleaseLifecycleState, code: String = "10") {
            summaries = { _, track ->
                val release = GooglePlayReleaseSummaryModel(track, "1.0 ($code)", state, listOf(code))
                success(if (track == "production") listOf(release) else emptyList())
            }
        }
    }

    private class Bench(test: TestScope) {
        val fixture = SyncFixture(test.coroutineContext)
        val source = ScriptedSource()
        val dao = fixture.database.playAppDao()
        val summaries = PlayReleaseSummaries(fixture.caches, fixture.clock, test.backgroundScope)
        val sync = PlayAccountSync(
            PlaySyncDependencies(
                sources = { success(source) },
                apps = PlayAppList(dao),
                summaries = summaries,
                accounts = fixture.database.accountDao(),
                caches = fixture.caches,
                records = fixture.records,
                annotations = fixture.annotations,
                clock = fixture.clock,
            ),
        )
        lateinit var account: AccountModel

        suspend fun run(mode: SyncMode = SyncMode.FULL) = sync.sync(account, mode)

        suspend fun refresh(trigger: Trigger = Trigger.AUTOMATIC, vararg packages: String = arrayOf("com.a")) =
            summaries.refresh("p", packages.toList(), trigger, source)

        suspend fun cooldown() = fixture.caches.find(CacheTypes.playQuotaCooldown, CacheIds.playQuotaCooldown("p"))

        fun skipInterval() = fixture.clock.advanceBy(PlayReleaseSummaries.minimumInterval + 1.minutes)
    }

    private fun item(packageName: String, title: String? = null) = GooglePlayAppItem(packageName, packageName, title)

    private fun bench(change: (AccountModel) -> AccountModel = { it }, test: suspend TestScope.(Bench) -> Unit) = runTest {
        val bench = Bench(this)
        bench.fixture.use {
            bench.account = it.account("p", ProviderType.GOOGLE_PLAY, change)
            bench.source.apps = success(listOf(item("com.a", "Alpha")))
            test(bench)
        }
    }

    private val published = GooglePlayReleaseLifecycleState.Published
    private val inReview = GooglePlayReleaseLifecycleState.InReview

    // The account

    @Test
    fun appsAddedByHandStayAndIconsAreReadOnce() = bench { bench ->
        bench.dao.save(
            listOf(item("com.manual").copy(isManuallyAdded = true, iconUrl = "own").toEntity("p"), item("com.gone").toEntity("p")),
        )
        bench.run()
        val stored = bench.dao.apps("p").associate { it.packageName to it.iconUrl }
        assertEquals(mapOf("com.a" to "https://icons.example/com.a", "com.manual" to "own"), stored)
        val metadata = assertNotNull(
            bench.fixture.database
                .accountDao()
                .syncMetadata("p"),
        )
        assertEquals(2 to null, metadata.appsSynced to metadata.lastError)
        assertTrue(bench.source.trackCalls.isEmpty(), "Nothing opened an edit")
    }

    @Test
    fun onlyAppsInScopeAreKept() = bench({ it.copy(appsBundles = listOf("com.shared")) }) { bench ->
        bench.source.apps = success(listOf(item("com.shared"), item("com.private")))
        bench.run()
        assertEquals(listOf("com.shared"), bench.dao.apps("p").map { it.packageName })
        assertEquals(listOf("com.shared"), bench.source.reviewCalls)
        assertTrue(bench.source.summaryCalls.none { it.first == "com.private" })
    }

    @Test
    fun aFailedListKeepsTheStoredOne() = bench { bench ->
        bench.run()
        bench.source.reviewCalls.clear()
        bench.source.apps = failure(AppError.Network())
        assertEquals(mapOf("p" to AnalyticsErrorCategory.NETWORK), bench.run().failures)
        assertEquals("Network", bench.fixture.lastError("p"))
        assertEquals(1, bench.dao.apps("p").size)
        assertTrue(bench.source.reviewCalls.isEmpty())
    }

    @Test
    fun releasesNeedThePermission() = bench(
        { it.copy(origin = AccountOrigin.IMPORTED, rules = AccountRules(review = listOf(AccountPermission.VIEW))) },
    ) { bench ->
        bench.run()
        assertTrue(bench.source.summaryCalls.isEmpty())
        assertEquals(listOf("com.a"), bench.source.reviewCalls)
    }

    @Test
    fun aQuotaErrorDoesNotFailTheAccount() = bench { bench ->
        bench.source.apps = success(List(5) { item("com.app$it") })
        bench.source.summaries = { _, _ -> failure(AppError.RateLimited()) }
        assertTrue(bench.run().failures.isEmpty())
        assertTrue(bench.source.summaryCalls.size <= 2)
        assertEquals(bench.fixture.clock.now() + 15.minutes, bench.cooldown()?.until)
        assertEquals(5, bench.source.reviewCalls.size)
    }

    @Test
    fun changesOfReleasesAreAlertsAfterTheFirstSync() = bench { bench ->
        bench.source.production(inReview)
        assertTrue(bench.run().releaseAlerts.isEmpty())
        bench.skipInterval()
        bench.source.production(published)
        val alert = bench.run().releaseAlerts.single()
        assertEquals(GooglePlayReleaseAlert.Kind.Lifecycle(published), alert.kind)
        assertEquals("Alpha" to "1.0", alert.appName to alert.releaseName)
        bench.skipInterval()
        bench.source.production(published, code = "11")
        assertEquals(
            GooglePlayReleaseAlert.Kind.NewRelease,
            bench
                .run()
                .releaseAlerts
                .single()
                .kind,
        )
        val seen = bench.fixture.caches.find(CacheTypes.playVersionCodesSeen, CacheIds.playVersionCodesSeen("p", "com.a"))
        assertEquals(listOf("11"), assertNotNull(seen).newSightings().map { it.second.versionCode })
    }

    @Test
    fun rolloutsAreReadInTheBackgroundWhileThereIsOneToFollow() = bench { bench ->
        fun rollout(fraction: Double?, status: GooglePlayReleaseStatus = GooglePlayReleaseStatus.IN_PROGRESS) {
            val release = GooglePlayReleaseModel("1.0", status, listOf("10"), fraction)
            bench.source.tracks = success(listOf(GooglePlayTrackModel("production", listOf(release))))
        }
        bench.source.production(published)
        rollout(0.1)
        bench.run()
        assertTrue(bench.source.trackCalls.isEmpty(), "Not while the user looks: a read cancels other edits")
        assertTrue(bench.run(SyncMode.LIGHTWEIGHT).releaseAlerts.isEmpty(), "The first read is the baseline")
        assertNotNull(bench.fixture.caches.find(CacheTypes.playTracks, CacheIds.playTracks("p", "com.a")))
        rollout(0.5)
        bench.run(SyncMode.LIGHTWEIGHT)
        assertEquals(1, bench.source.trackCalls.size, "At most every 30 minutes")
        bench.fixture.clock.advanceBy(31.minutes)
        assertEquals(
            listOf(GooglePlayReleaseAlert.Kind.RolloutChanged(0.1, 0.5)),
            bench.run(SyncMode.LIGHTWEIGHT).releaseAlerts.map { it.kind },
        )
        bench.fixture.clock.advanceBy(31.minutes)
        rollout(null, GooglePlayReleaseStatus.COMPLETED)
        assertEquals(
            listOf(GooglePlayReleaseAlert.Kind.RolloutCompleted),
            bench.run(SyncMode.LIGHTWEIGHT).releaseAlerts.map { it.kind },
        )
        bench.fixture.clock.advanceBy(31.minutes)
        bench.run(SyncMode.LIGHTWEIGHT)
        assertEquals(3, bench.source.trackCalls.size, "Nothing is left to follow")
    }

    @Test
    fun rolloutReadsStopAtAQuotaError() = bench { bench ->
        bench.source.apps = success(List(8) { item("com.app$it") })
        bench.source.production(published)
        bench.source.tracks = failure(AppError.RateLimited())
        bench.run(SyncMode.LIGHTWEIGHT)
        assertTrue(bench.source.trackCalls.size <= 2)
    }

    @Test
    fun withTheAlertsOffNothingIsComparedAndTheBaselineIsForgotten() = bench { bench ->
        bench.source.production(published)
        bench.run(SyncMode.LIGHTWEIGHT)
        bench.fixture.database
            .accountDao()
            .setPlayReleaseAlerts("p", false)
        bench.skipInterval()
        bench.source.production(inReview)
        assertTrue(bench.run(SyncMode.LIGHTWEIGHT).releaseAlerts.isEmpty())
        assertEquals(1, bench.source.trackCalls.size)
        assertNull(bench.fixture.caches.find(CacheTypes.playRollouts, CacheIds.playRollouts("p", "com.a")))
    }

    @Test
    fun theBackgroundReadsReviewsInTurns() = bench { bench ->
        val packages = List(25) { "com.app%02d".format(it) }
        bench.source.apps = success(packages.map { item(it) })
        bench.source.reviews = listOf(CustomerReviewModel("r", 5))
        assertEquals(20, bench.run(SyncMode.LIGHTWEIGHT).newReviews.size)
        assertEquals(packages.take(20).toSet(), bench.source.reviewCalls.toSet())
        bench.source.reviewCalls.clear()
        assertEquals(5, bench.run(SyncMode.LIGHTWEIGHT).newReviews.size)
        assertEquals((packages.drop(20) + packages.take(15)).toSet(), bench.source.reviewCalls.toSet())
        bench.source.reviewCalls.clear()
        bench.run()
        assertEquals(25, bench.source.reviewCalls.size)
    }

    @Test
    fun archivedAppsAreNotAsked() = bench { bench ->
        assertTrue(bench.fixture.annotations.setArchived("p", "com.a", true))
        bench.run()
        assertTrue(bench.source.summaryCalls.isEmpty() && bench.source.reviewCalls.isEmpty())
        assertEquals(1, bench.dao.apps("p").size)
    }

    // The states of the releases

    @Test
    fun anAppJustReadIsNotReadAgainUnlessTheUserPulls() = bench { bench ->
        bench.refresh()
        assertEquals(
            PlayReleaseSummaries.standardTracks.toSet(),
            bench.source.summaryCalls
                .map { it.second }
                .toSet(),
        )
        assertEquals(0, bench.refresh().requestCount)
        assertEquals(4, bench.refresh(Trigger.PULL_TO_REFRESH).requestCount)
    }

    @Test
    fun afterADiscoveryOnlyTracksWithAReleaseAreAsked() = bench { bench ->
        bench.source.production(published)
        bench.refresh()
        bench.source.summaryCalls.clear()
        bench.skipInterval()
        bench.refresh()
        assertEquals(listOf("com.a" to "production"), bench.source.summaryCalls)

        // The tracks screen saw a release on a track of the user's own.
        val release = GooglePlayReleaseModel("2.0", GooglePlayReleaseStatus.COMPLETED, listOf("20"))
        val tracks = listOf(GooglePlayTrackModel("Beta testers", listOf(release)), GooglePlayTrackModel("alpha"))
        val cache = GooglePlayTracksCache("p", "com.a", tracks, bench.fixture.clock.now())
        bench.fixture.caches.save(CacheTypes.playTracks, CacheIds.playTracks("p", "com.a"), cache, "p")
        bench.source.summaryCalls.clear()
        bench.skipInterval()
        bench.refresh()
        assertEquals(
            setOf("production", "Beta testers"),
            bench.source.summaryCalls
                .map { it.second }
                .toSet(),
        )

        bench.source.summaryCalls.clear()
        bench.fixture.clock.advanceBy(24.hours)
        bench.refresh()
        assertEquals(5, bench.source.summaryCalls.size, "Every track once a day")
    }

    @Test
    fun anAppWithOneFailedTrackKeepsItsEntry() = bench { bench ->
        bench.source.production(published)
        bench.refresh()
        bench.source.summaries = { _, track -> if (track == "beta") failure(AppError.Network()) else success(emptyList()) }
        assertTrue(bench.refresh(Trigger.PULL_TO_REFRESH).entries.isEmpty())
        val stored = bench.fixture.caches.find(CacheTypes.playReleaseSummaries, CacheIds.playReleaseSummaries("p", "com.a"))
        assertEquals(1, stored?.summaries?.size)
    }

    @Test
    fun duringACooldownOnlyAPullAsksOneRequestAtFirst() = bench { bench ->
        val clock = bench.fixture.clock
        val cooldown = GooglePlayQuotaCooldown("p", clock.now() + 20.minutes, clock.now())
        bench.fixture.caches.save(CacheTypes.playQuotaCooldown, CacheIds.playQuotaCooldown("p"), cooldown, "p")
        assertEquals(cooldown, bench.refresh().cooldown)
        assertTrue(bench.source.summaryCalls.isEmpty())

        bench.source.summaries = { _, _ -> failure(AppError.RateLimited(30.seconds)) }
        assertEquals(cooldown.until, bench.refresh(Trigger.PULL_TO_REFRESH).cooldown?.until, "A new error never shortens the wait")
        assertEquals(1, bench.source.summaryCalls.size)

        bench.source.summaries = { _, _ -> success(emptyList()) }
        assertNull(bench.refresh(Trigger.PULL_TO_REFRESH).cooldown)
        assertNull(bench.cooldown())
    }

    @Test
    fun theWaitGoogleAsksForWinsWhenItIsLonger() = bench { bench ->
        bench.source.summaries = { _, _ -> failure(AppError.RateLimited(1.hours)) }
        assertEquals(bench.fixture.clock.now() + 1.hours, bench.refresh().cooldown?.until)
        bench.fixture.clock.advanceBy(2.hours)
        bench.source.summaries = { _, _ -> success(emptyList()) }
        bench.refresh()
        assertNull(bench.cooldown(), "An ended cooldown is removed")
    }

    @Test
    fun runsAtTheSameTimeAreShared() = bench { bench ->
        val gate = CompletableDeferred<Unit>()
        bench.source.summaries = { _, _ ->
            gate.await()
            success(emptyList())
        }
        val sync = async { bench.refresh(Trigger.AUTOMATIC, "com.a", "com.b") }
        runCurrent()
        val list = async { bench.refresh(Trigger.AUTOMATIC, "com.a") }
        val pull = async { bench.refresh(Trigger.PULL_TO_REFRESH, "com.a") }
        runCurrent()
        gate.complete(Unit)
        assertEquals(setOf("com.a", "com.b"), sync.await().entries.keys)
        assertEquals(setOf("com.a") to true, list.await().let { it.entries.keys to it.isShared })
        assertEquals(4, pull.await().requestCount, "A pull waits, then asks again")
        assertEquals(12, bench.source.summaryCalls.size)
    }
}
