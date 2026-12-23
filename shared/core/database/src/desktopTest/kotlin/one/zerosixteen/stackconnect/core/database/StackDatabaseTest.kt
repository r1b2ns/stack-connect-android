package one.zerosixteen.stackconnect.core.database

import app.cash.turbine.test
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountPermission
import one.zerosixteen.stackconnect.core.model.AccountRole
import one.zerosixteen.stackconnect.core.model.AccountRules
import one.zerosixteen.stackconnect.core.model.AppModel
import one.zerosixteen.stackconnect.core.model.AppPlatformVersion
import one.zerosixteen.stackconnect.core.model.AppStoreState
import one.zerosixteen.stackconnect.core.model.AppStoreVersionModel
import one.zerosixteen.stackconnect.core.model.BuildModel
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeRepositoryVisibility
import one.zerosixteen.stackconnect.core.model.CodeReviewDraft
import one.zerosixteen.stackconnect.core.model.CustomerReviewModel
import one.zerosixteen.stackconnect.core.model.GooglePlayAppItem
import one.zerosixteen.stackconnect.core.model.GooglePlayReviewRotation
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.PushHook
import one.zerosixteen.stackconnect.core.model.PushHookApp
import one.zerosixteen.stackconnect.core.model.PushHookKind
import one.zerosixteen.stackconnect.core.model.RecordAnnotation
import one.zerosixteen.stackconnect.core.model.RecordStorageKey
import one.zerosixteen.stackconnect.core.model.RevenueEvent
import one.zerosixteen.stackconnect.core.model.RevenueEventKind
import one.zerosixteen.stackconnect.core.model.RevenueEventProvider
import one.zerosixteen.stackconnect.core.model.StackProject
import one.zerosixteen.stackconnect.core.model.StackProjectGroup
import one.zerosixteen.stackconnect.core.model.StackProjectIcon
import one.zerosixteen.stackconnect.core.model.StackProjectItem
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant

class StackDatabaseTest {
    private val database = createInMemoryDatabase(Dispatchers.IO)
    private val now = Instant.parse("2026-01-15T12:00:00Z")
    private val apple = AccountModel(
        id = "a1",
        name = "Northwind Labs",
        providerType = ProviderType.APPLE,
        createdAt = now,
        role = AccountRole.ADMIN,
        rules = AccountRules(apps = listOf(AccountPermission.VIEW)),
        appsBundles = listOf("com.example.app"),
    )
    private val play = AccountModel(id = "p1", name = "Northwind Labs", providerType = ProviderType.GOOGLE_PLAY, createdAt = now)
    private val app = AppModel(
        id = "42",
        name = "Trailhead",
        bundleId = "com.example.app",
        accountId = "a1",
        appStoreState = AppStoreState.READY_FOR_SALE,
        platformVersions = listOf(AppPlatformVersion("IOS", AppStoreState.IN_REVIEW, "2.0")),
    )

    @AfterTest
    fun close() = database.close()

    private suspend fun saveAccounts() = listOf(apple, play).forEach { database.accountDao().save(it.toEntity()) }

    @Test
    fun modelsRoundTrip() = runTest {
        saveAccounts()
        database.appStoreDao().saveApps(listOf(app.toEntity()))
        val review = CustomerReviewModel(id = "r1", rating = 4, body = "Good", createdDate = now, appId = "42")
        database.customerReviewDao().save(listOf(review.toEntity("a1")))
        val hook = PushHook("h1", PushHookKind.APP_STORE, "a1", listOf(PushHookApp("42", "Trailhead")), enabledAt = now)
        database.pushDao().saveHook(hook.toEntity())

        assertEquals(apple, database.accountDao().find("a1")?.toModel())
        assertEquals(
            app,
            database
                .appStoreDao()
                .observeApp("a1", "42")
                .first()
                ?.toModel(),
        )
        assertEquals(
            review,
            database
                .customerReviewDao()
                .observeNewest(10)
                .first()
                .single()
                .toModel(),
        )
        assertEquals(hook, database.pushDao().hook("h1")?.toModel())
    }

    @Test
    fun deletingAnAccountTakesItsRowsAndLeavesTheOthers() = runTest {
        saveAccounts()
        val cache = CacheStore(database.cacheBlobDao(), Clock.System)
        listOf("a1", "p1").forEach { account ->
            database.appStoreDao().saveApps(listOf(app.copy(accountId = account).toEntity()))
            database.appStoreDao().saveVersions(listOf(AppStoreVersionModel(id = "v1", appId = "42").toEntity(account)))
            database.appStoreDao().saveBuilds(listOf(BuildModel(id = "b1").toEntity(account, "v1")))
            database.recordAnnotationDao().save(listOf(annotation(account).toEntity()))
            cache.save(CacheTypes.playReviewRotation, CacheIds.playReviewRotation(account), GooglePlayReviewRotation(account, 3), account)
        }

        database.accountDao().delete("a1")

        assertEquals(
            listOf("p1"),
            database
                .appStoreDao()
                .observeApps()
                .first()
                .map { it.accountId },
        )
        assertTrue(
            database
                .appStoreDao()
                .observeVersions("a1", "42")
                .first()
                .isEmpty(),
        )
        assertEquals(
            1,
            database
                .appStoreDao()
                .observeVersions("p1", "42")
                .first()
                .size,
        )
        assertNotNull(database.appStoreDao().observeBuild("p1", "v1").first())
        assertEquals(listOf("p1"), database.recordAnnotationDao().all().map { it.accountId })
        assertNull(cache.find(CacheTypes.playReviewRotation, CacheIds.playReviewRotation("a1")))
        assertEquals(3, cache.find(CacheTypes.playReviewRotation, CacheIds.playReviewRotation("p1"))?.nextIndex)
    }

    @Test
    fun aLateWriteForADeletedAccountIsDropped() = runTest {
        assertFalse(unlessAccountIsGone { database.appStoreDao().saveApps(listOf(app.toEntity())) })
        assertFalse(
            CacheStore(database.cacheBlobDao(), Clock.System)
                .save(CacheTypes.playReviewRotation, "x", GooglePlayReviewRotation("gone", 1), "gone"),
        )
        assertTrue(
            database
                .appStoreDao()
                .observeApps()
                .first()
                .isEmpty(),
        )
    }

    @Test
    fun theCoreOnlyWritesTheBaseFieldsOfAnApp() = runTest {
        saveAccounts()
        database.appStoreDao().saveApps(listOf(app.copy(hasReviewPending = true).toEntity()))

        database.appStoreDao().saveBaseFields(
            listOf(
                AppBaseFields("a1", "42", "Trailhead 2", "com.example.app", "IOS"),
                AppBaseFields("a1", "43", "New", "com.example.new", null),
            ),
        )

        val updated = database
            .appStoreDao()
            .observeApp("a1", "42")
            .first()
            ?.toModel()
        assertEquals(app.copy(name = "Trailhead 2", platform = "IOS", hasReviewPending = true), updated)
        assertEquals(
            "New",
            database
                .appStoreDao()
                .observeApp("a1", "43")
                .first()
                ?.name,
        )
    }

    @Test
    fun savingAnAccountKeepsItsReleaseAlertsAndItsRows() = runTest {
        saveAccounts()
        database.playAppDao().save(listOf(GooglePlayAppItem(id = "a.b", packageName = "a.b").toEntity("p1")))
        database.accountDao().setPlayReleaseAlerts("p1", true)

        database.accountDao().save(play.copy(name = "Renamed").toEntity())

        assertEquals(true, database.accountDao().find("p1")?.playReleaseAlerts)
        assertEquals("Renamed", database.accountDao().find("p1")?.name)
        assertEquals(1, database.playAppDao().apps("p1").size)
    }

    @Test
    fun theDateOfPendingAgreementsStaysTheFirstOne() = runTest {
        saveAccounts()
        database.accountDao().markPendingAgreements("a1", 1_000)
        database.accountDao().markPendingAgreements("a1", 2_000)
        assertEquals(1_000, database.accountDao().find("a1")?.pendingAgreementsDetectedAt)

        database.accountDao().clearPendingAgreements("a1")
        assertEquals(false, database.accountDao().find("a1")?.hasPendingAgreements)
    }

    @Test
    fun aSyncNeverRemovesAppsAddedByHand() = runTest {
        saveAccounts()
        val apps = listOf(
            GooglePlayAppItem(id = "a", packageName = "a"),
            GooglePlayAppItem(id = "b", packageName = "b"),
            GooglePlayAppItem(id = "c", packageName = "c", isManuallyAdded = true),
        )
        database.playAppDao().save(apps.map { it.toEntity("p1") })

        database.playAppDao().deleteListedExcept("p1", listOf("a"))

        assertEquals(listOf("a", "c"), database.playAppDao().apps("p1").map { it.packageName })
    }

    @Test
    fun anItemOfAnAccountThatIsNotHereIsKept() = runTest {
        val item = StackProjectItem.AppStoreApp("elsewhere", "42")
        val project = StackProject("s1", "Field app", items = listOf(item), createdAt = now, sortIndex = 0)
        database.projectDao().save(project.toEntities())
        assertEquals(
            project,
            database
                .projectDao()
                .observe("s1")
                .first()
                ?.toModel(),
        )
    }

    @Test
    fun projectsKeepOrderFavoritesAndUnknownItems() = runTest {
        saveAccounts()
        val store = StackProjectItem.AppStoreApp("a1", "42")
        val android = StackProjectItem.GooglePlayApp("p1", "a.b")
        val unknown = StackProjectItem.Unknown(fromJson("""{"type":"board","accountId":"zz","x":1}"""))
        database.projectDao().saveGroup(StackProjectGroup("g1", "Clients", now, 0).toEntity())
        val project = StackProject(
            id = "s1",
            name = "Trailhead",
            items = listOf(android, unknown, store),
            createdAt = now,
            sortIndex = 0,
            favoriteItems = listOf(store, android),
            groupId = "g1",
            icon = StackProjectIcon.App(store),
        )

        database.projectDao().save(project.toEntities())
        assertEquals(
            project,
            database
                .projectDao()
                .observe("s1")
                .first()
                ?.toModel(),
        )

        database.projectDao().deleteGroup("g1")
        database.accountDao().delete("a1")
        val left = assertNotNull(database.projectDao().observe("s1").first()).toModel()
        assertEquals(listOf(android, unknown), left.items)
        assertEquals(listOf<StackProjectItem>(android), left.favoriteItems)
        assertNull(left.groupId)
    }

    @Test
    fun viewedFilesStartOverForANewHead() = runTest {
        saveAccounts()
        val dao = database.codeReviewDao()
        dao.setViewed("a1", "github:x/y", 7, "sha1", "b.kt", isViewed = true, now = 1)
        dao.setViewed("a1", "github:x/y", 7, "sha1", "a.kt", isViewed = true, now = 2)
        assertEquals(setOf("a.kt", "b.kt"), dao.viewed("a1", "github:x/y", 7)?.viewedPaths())

        dao.setViewed("a1", "github:x/y", 7, "sha2", "c.kt", isViewed = true, now = 3)
        assertEquals(setOf("c.kt"), dao.viewed("a1", "github:x/y", 7)?.viewedPaths())

        dao.setViewed("a1", "github:x/y", 7, "sha2", "c.kt", isViewed = false, now = 4)
        assertNull(dao.viewed("a1", "github:x/y", 7))
    }

    @Test
    fun onlyTheNewestDraftsAreKept() = runTest {
        saveAccounts()
        val dao = database.codeReviewDao()
        repeat(CodeReviewDao.MAX_DRAFTS + 5) { number ->
            val draft = CodeReviewDraft(summary = "s", updatedAt = Instant.fromEpochMilliseconds(number.toLong()))
            dao.saveDraft(draft.toEntity("a1", "github:x/y", number))
        }

        assertNull(dao.observeDraft("a1", "github:x/y", 4).first())
        assertNotNull(dao.observeDraft("a1", "github:x/y", 5).first())
    }

    @Test
    fun cardStatesAreCappedSeparately() = runTest {
        val dao = database.nowCardDao()
        dao.dismiss("old", 1)
        dao.markSeen("old", 1)
        repeat(NowCardDao.MAX_SEEN) { dao.markSeen("c$it", 10L + it) }

        val old = dao.observeAll().first().single { it.cardId == "old" }
        assertNull(old.seenAt)
        assertEquals(1, old.dismissedAt)
        assertEquals(NowCardDao.MAX_SEEN + 1, dao.observeAll().first().size)
    }

    @Test
    fun theSameRevenueAlertCountsOnce() = runTest {
        saveAccounts()
        val event = RevenueEvent(
            id = "e1",
            provider = RevenueEventProvider.APP_STORE,
            accountId = "a1",
            appId = "42",
            kind = RevenueEventKind.PURCHASE,
            price = 1_990,
            currency = "USD",
            date = now,
        )
        repeat(2) { database.revenueEventDao().add(listOf(event.toEntity())) }

        assertEquals(
            listOf(event),
            database
                .revenueEventDao()
                .observeSince(0)
                .first()
                .map { it.toModel() },
        )
    }

    @Test
    fun anUnreadableCacheRowReadsAsAbsent() = runTest {
        database.cacheBlobDao().save(listOf(CacheBlobEntity("GooglePlayReviewRotation", "x", null, null, "{broken", 0, 0)))

        assertNull(CacheStore(database.cacheBlobDao(), Clock.System).find(CacheTypes.playReviewRotation, "x"))
    }

    @Test
    fun observersSeeWrites() = runTest {
        database.accountDao().observeAll().test {
            assertTrue(awaitItem().isEmpty())
            database.accountDao().save(apple.toEntity())
            assertEquals(listOf("a1"), awaitItem().map { it.id })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun factoryResetEmptiesEveryTable() = runTest {
        saveAccounts()
        database.appStoreDao().saveApps(listOf(app.toEntity()))
        database.projectDao().save(StackProject("s1", "P", createdAt = now, sortIndex = 0).toEntities())
        database.nowCardDao().markSeen("c", 1)

        database.maintenanceDao().deleteEverything()
        database.compact()

        assertTrue(database.accountDao().all().isEmpty())
        assertTrue(
            database
                .appStoreDao()
                .observeApps()
                .first()
                .isEmpty(),
        )
        assertTrue(
            database
                .projectDao()
                .observeAll()
                .first()
                .isEmpty(),
        )
        assertTrue(
            database
                .nowCardDao()
                .observeAll()
                .first()
                .isEmpty(),
        )
    }

    @Test
    fun repositoriesAreFoundByAccount() = runTest {
        val github = AccountModel(id = "g1", name = "Northwind", providerType = ProviderType.GITHUB, createdAt = now)
        database.accountDao().save(github.toEntity())
        val rows = listOf("b", "a").mapIndexed { index, name ->
            CodeRepository(
                host = CodeHostKind.GITHUB,
                externalId = name,
                fullPath = "x/$name",
                name = name,
                visibility = CodeRepositoryVisibility.PRIVATE,
            ).toEntity("g1", "github:x/$name", index)
        }

        database.codeRepositoryDao().replace("g1", rows)

        assertEquals(
            listOf("b", "a"),
            database
                .codeRepositoryDao()
                .observe("g1")
                .first()
                .map { it.name },
        )
    }

    private fun annotation(account: String) =
        RecordAnnotation(RecordStorageKey.STORE_APP, "$account.42", account, isFavorite = true, updatedAt = now)
}
