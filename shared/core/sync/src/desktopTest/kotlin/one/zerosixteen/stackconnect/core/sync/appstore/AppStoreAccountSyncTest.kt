package one.zerosixteen.stackconnect.core.sync.appstore

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.database.toEntity
import one.zerosixteen.stackconnect.core.database.toModel
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountOrigin
import one.zerosixteen.stackconnect.core.model.AccountPermission
import one.zerosixteen.stackconnect.core.model.AccountRules
import one.zerosixteen.stackconnect.core.model.AppModel
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.model.AppStoreState
import one.zerosixteen.stackconnect.core.model.AppStoreVersionModel
import one.zerosixteen.stackconnect.core.model.BuildModel
import one.zerosixteen.stackconnect.core.model.CertificateModel
import one.zerosixteen.stackconnect.core.model.CustomerReviewModel
import one.zerosixteen.stackconnect.core.model.PhasedReleaseModel
import one.zerosixteen.stackconnect.core.model.PhasedReleaseStatus
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.ProvisioningProfileModel
import one.zerosixteen.stackconnect.core.sync.SyncChange
import one.zerosixteen.stackconnect.core.sync.SyncFixture
import one.zerosixteen.stackconnect.core.sync.SyncMode
import one.zerosixteen.stackconnect.core.sync.failure
import one.zerosixteen.stackconnect.core.sync.success
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

class AppStoreAccountSyncTest {
    private class ScriptedSource : AppStoreSource {
        val calls = mutableListOf<String>()
        var valid: Outcome<Unit> = success(Unit)
        var apps: Outcome<List<AppModel>> = success(emptyList())
        var versions = emptyMap<String, List<AppStoreVersionModel>>()
        var builds = emptyList<BuildModel>()
        var phased = emptyMap<String, PhasedReleaseModel>()
        var reviews = emptyList<CustomerReviewModel>()
        var signing: Outcome<List<CertificateModel>> = success(emptyList())

        private fun <T> answer(call: String, value: Outcome<T>): Outcome<T> = value.also { calls += call }

        override suspend fun validate() = answer("validate", valid)

        override suspend fun apps(accountId: String) = answer("apps", apps)

        override suspend fun iconUrl(appId: String) = answer("icon $appId", success("https://icons.example/$appId"))

        override suspend fun versions(appId: String) =
            answer("versions $appId", versions[appId]?.let(::success) ?: failure(AppError.Network()))

        override suspend fun builds(appId: String) = answer("builds $appId", success(builds))

        override suspend fun phasedRelease(versionId: String) = answer("phased $versionId", success(phased[versionId]))

        override suspend fun newestReviews(appId: String, limit: Int) = answer("reviews $appId $limit", success(reviews))

        override suspend fun certificates() = answer("certificates", signing)

        override suspend fun profiles() = answer("profiles", success(emptyList<ProvisioningProfileModel>()))
    }

    private class Bench(test: TestScope) {
        val fixture = SyncFixture(test.coroutineContext)
        val source = ScriptedSource()
        val dao = fixture.database.appStoreDao()
        val signing = SigningAssetsSync(fixture.caches, fixture.clock)
        val sync = AppStoreAccountSync(
            { success(source) },
            fixture.database,
            fixture.records,
            fixture.annotations,
            signing,
            fixture.clock,
        )
        lateinit var account: AccountModel

        fun version(id: String, state: AppStoreState, platform: AppPlatform = AppPlatform.IOS, age: Int = 0) =
            AppStoreVersionModel(id, platform, state, versionString = "1.$id", createdDate = fixture.clock.now() - age.days, appId = "1")

        suspend fun app(id: String = "1") = dao.apps(account.id).first { it.appId == id }.toModel()

        suspend fun run(mode: SyncMode = SyncMode.FULL) = sync.sync(account, mode)
    }

    private fun app(id: String, bundleId: String = "com.example.app$id") = AppModel(id, "App $id", bundleId, accountId = "a")

    private fun bench(change: (AccountModel) -> AccountModel = { it }, test: suspend (Bench) -> Unit) = runTest {
        val bench = Bench(this)
        bench.fixture.use {
            bench.account = it.account("a", ProviderType.APPLE, change)
            bench.source.apps = success(listOf(app("1")))
            bench.source.versions = mapOf("1" to listOf(bench.version("1", AppStoreState.READY_FOR_SALE)))
            test(bench)
        }
    }

    @Test
    fun appsShowTheirLatestVersion() = bench { bench ->
        bench.source.versions = mapOf(
            "1" to listOf(
                bench.version("1", AppStoreState.READY_FOR_SALE, age = 9),
                bench.version("2", AppStoreState.IN_REVIEW),
            ),
        )
        val change = bench.run()
        val app = bench.app()
        assertEquals("https://icons.example/1", app.iconUrl)
        assertEquals("1.2" to AppStoreState.IN_REVIEW, app.versionString to app.appStoreState)
        assertTrue(app.hasReviewPending)
        assertEquals(listOf("2"), app.platformVersions?.map { it.id })
        assertEquals(listOf("1"), app.awaitingVersions?.map { it.id })
        assertEquals(listOf("2", "1"), bench.dao.versions("a", "1").map { it.versionId })
        assertEquals(listOf(SyncChange.LoadedApps(ProviderType.APPLE, 1)), change.loadedApps)
        assertTrue(change.statusChanges.isEmpty(), "There is no earlier state to compare with")
        assertEquals(1, bench.source.calls.count { it == "validate" })
        val metadata = assertNotNull(
            bench.fixture.database
                .accountDao()
                .syncMetadata("a"),
        )
        assertEquals(1 to null, metadata.appsSynced to metadata.lastError)
        assertFalse("builds 1" in bench.source.calls, "One platform has one icon")
    }

    @Test
    fun aNewStateIsReportedOnce() = bench { bench ->
        bench.run()
        bench.source.versions = mapOf("1" to listOf(bench.version("2", AppStoreState.IN_REVIEW)))
        assertEquals(
            listOf(SyncChange.StatusChange("a", "1", "App 1", AppStoreState.IN_REVIEW)),
            bench.run().statusChanges,
        )
        assertTrue(bench.run().statusChanges.isEmpty())
        assertEquals(1, bench.source.calls.count { it == "icon 1" }, "A known icon is not read again")
    }

    @Test
    fun anAppWhoseVersionsFailKeepsWhatWasKnown() = bench { bench ->
        bench.run()
        val before = bench.app()
        bench.source.versions = emptyMap()
        bench.run()
        assertEquals(before, bench.app())
        assertEquals(1, bench.dao.versions("a", "1").size)
    }

    @Test
    fun archivedAppsAreListedButNotAsked() = bench { bench ->
        bench.source.apps = success(listOf(app("1"), app("2")))
        assertTrue(bench.fixture.annotations.setArchived("a", "2", true))
        bench.run()
        assertEquals(2, bench.dao.apps("a").size)
        assertTrue(bench.source.calls.none { it.endsWith(" 2") || it.startsWith("reviews 2") })
    }

    @Test
    fun appsOutOfScopeOrGoneAreRemovedWithTheirData() = bench({ it.copy(appsBundles = listOf("com.example.app1")) }) { bench ->
        val database = bench.fixture.database
        bench.dao.saveApps(listOf(app("2").toEntity(), app("3").toEntity()))
        bench.dao.saveVersions(listOf(bench.version("9", AppStoreState.READY_FOR_SALE).copy(appId = "2").toEntity("a")))
        database.customerReviewDao().save(listOf(CustomerReviewModel("r", 5, appId = "2").toEntity("a")))
        bench.source.apps = success(listOf(app("1"), app("2")))
        bench.run()
        assertEquals(listOf("1"), bench.dao.apps("a").map { it.appId })
        assertTrue(bench.dao.versions("a", "2").isEmpty())
        assertTrue(database.customerReviewDao().ids("a", "2").isEmpty())
    }

    @Test
    fun aRefusedKeyStopsTheAccountAndKeepsTheCache() = bench { bench ->
        bench.run()
        bench.source.calls.clear()
        bench.source.valid = failure(AppError.Unauthorized())
        val change = bench.run()
        assertEquals(mapOf("a" to AnalyticsErrorCategory.INVALID_CREDENTIALS), change.failures)
        assertEquals("Unauthorized", bench.fixture.lastError("a"))
        assertEquals(listOf("validate"), bench.source.calls)
        assertEquals(1, bench.dao.apps("a").size)
    }

    @Test
    fun onlyACleanSyncClearsThePendingAgreements() = bench { bench ->
        suspend fun hasPendingAgreements() = bench.fixture.database
            .accountDao()
            .find("a")
            ?.hasPendingAgreements
        bench.source.valid = failure(AppError.Forbidden("something else"))
        bench.run()
        assertEquals(false, hasPendingAgreements())
        bench.source.valid = failure(AppError.Refused(AppError.Refused.Reason.PENDING_AGREEMENTS))
        bench.run()
        assertEquals(true, hasPendingAgreements())
        bench.source.valid = failure(AppError.Network())
        bench.run()
        assertEquals(true, hasPendingAgreements())
        bench.source.valid = success(Unit)
        bench.run()
        assertEquals(false, hasPendingAgreements())
    }

    @Test
    fun newReviewsAreTheOnesNotStored() = bench { bench ->
        bench.source.reviews = listOf(CustomerReviewModel("r1", 5))
        assertEquals(listOf(SyncChange.NewReview("a", "1", "App 1", "r1")), bench.run().newReviews)
        bench.source.reviews += CustomerReviewModel("r2", 1)
        assertEquals(listOf("r2"), bench.run(SyncMode.LIGHTWEIGHT).newReviews.map { it.reviewId })
        assertTrue("reviews 1 10" in bench.source.calls)
    }

    @Test
    fun phasedReleasesFollowTheVersionsThatAwaitOne() = bench { bench ->
        bench.source.versions = mapOf(
            "1" to listOf(
                bench.version("1", AppStoreState.READY_FOR_SALE),
                bench.version("2", AppStoreState.PENDING_DEVELOPER_RELEASE, AppPlatform.MAC_OS),
                bench.version("3", AppStoreState.REJECTED, AppPlatform.TV_OS),
            ),
        )
        bench.source.phased = mapOf("1" to PhasedReleaseModel("p", PhasedReleaseStatus.ACTIVE, currentDayNumber = 2))
        bench.run()
        assertEquals(
            setOf("phased 1", "phased 2"),
            bench.source.calls
                .filter { it.startsWith("phased") }
                .toSet(),
        )
        assertEquals(
            2,
            bench.dao
                .observePhasedRelease("a", "1")
                .first()
                ?.currentDayNumber,
        )
        bench.source.phased = emptyMap()
        bench.run()
        assertNull(bench.dao.observePhasedRelease("a", "1").first())
    }

    @Test
    fun theBackgroundReadsBuildsOnlyForIconsItMisses() = bench { bench ->
        bench.source.versions = mapOf(
            "1" to listOf(
                bench.version("1", AppStoreState.READY_FOR_SALE),
                bench.version("2", AppStoreState.IN_REVIEW, AppPlatform.MAC_OS),
            ),
        )
        bench.source.builds = listOf(BuildModel("b", platform = "IOS", iconUrl = "ios"))
        bench.run(SyncMode.LIGHTWEIGHT)
        bench.source.builds += BuildModel("c", platform = "MAC_OS", iconUrl = "mac")
        bench.run(SyncMode.LIGHTWEIGHT)
        assertEquals(
            setOf("ios", "mac"),
            bench
                .app()
                .platformVersions
                ?.mapNotNull { it.iconUrl }
                ?.toSet(),
        )
        bench.run(SyncMode.LIGHTWEIGHT)
        assertEquals(2, bench.source.calls.count { it == "builds 1" })
        bench.run(SyncMode.FULL)
        assertEquals(3, bench.source.calls.count { it == "builds 1" })
    }

    @Test
    fun certificatesAreReadEverySixHoursAndKeptWhenTheyFail() = bench { bench ->
        val clock = bench.fixture.clock

        suspend fun snapshot() = bench.fixture.caches.find(CacheTypes.signingAssets, CacheIds.signingAssets("a"))
        bench.source.signing = success(listOf(CertificateModel("c", "c", "c", "DISTRIBUTION")))
        bench.run()
        clock.advanceBy(5.hours)
        bench.run()
        assertEquals(1, bench.source.calls.count { it == "certificates" })
        clock.advanceBy(2.hours)
        bench.source.signing = failure(AppError.Network())
        bench.run()
        val kept = assertNotNull(snapshot())
        assertEquals(listOf("c"), kept.certificates.map { it.id })
        assertEquals(clock.now() - 7.hours to clock.now(), kept.fetchedAt to kept.attemptedAt)
    }

    @Test
    fun certificatesNeedThePermission() =
        bench({ it.copy(origin = AccountOrigin.IMPORTED, rules = AccountRules(apps = listOf(AccountPermission.VIEW))) }) { bench ->
            bench.run()
            assertFalse("certificates" in bench.source.calls)
        }

    @Test
    fun anAccountDeletedMeanwhileLeavesNothingBehind() = bench { bench ->
        bench.fixture.database
            .accountDao()
            .delete("a")
        val change = bench.run()
        assertFalse(change.hasNews)
        assertTrue(bench.dao.apps("a").isEmpty())
    }
}
