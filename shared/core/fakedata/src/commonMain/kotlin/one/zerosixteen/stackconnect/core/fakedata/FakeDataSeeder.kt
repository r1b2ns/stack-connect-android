package one.zerosixteen.stackconnect.core.fakedata

import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.serializer
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.CacheType
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.database.StackDatabase
import one.zerosixteen.stackconnect.core.database.toEntities
import one.zerosixteen.stackconnect.core.database.toEntity
import one.zerosixteen.stackconnect.core.model.AppStoreDownloadsResult
import one.zerosixteen.stackconnect.core.model.CodeRepositoryListState
import one.zerosixteen.stackconnect.core.model.DownloadsPeriod
import one.zerosixteen.stackconnect.core.model.FirebaseAppsCache
import one.zerosixteen.stackconnect.core.model.FirebaseProjectsCache
import one.zerosixteen.stackconnect.core.model.RemoteConfigSummary
import one.zerosixteen.stackconnect.core.model.ServiceSnapshotEntry
import one.zerosixteen.stackconnect.core.model.ServiceSnapshotKey
import one.zerosixteen.stackconnect.core.model.StackJson
import one.zerosixteen.stackconnect.core.model.TestFlightSummary
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.secrets.SecretKeys
import one.zerosixteen.stackconnect.core.secrets.SecretStore
import one.zerosixteen.stackconnect.core.secrets.writeObject
import kotlin.time.Clock

/**
 * Fills the database and the secrets of the demo. Give it stores of its own, never the ones of the user.
 *
 * What the user owns (accounts, projects) is written once per [FakeDataMode], so a deleted account stays deleted
 * on the next start. What a sync would bring is written on every start, so its dates stay recent.
 */
class FakeDataSeeder(
    private val database: StackDatabase,
    private val secrets: SecretStore,
    private val mode: FakeDataMode,
    private val clock: Clock,
) {
    private val caches = CacheStore(database.cacheBlobDao(), clock)

    suspend fun seed() {
        require(mode.isEnabled) { "The fake data mode is off" }
        val fakeClock = FakeClock(clock.now())
        val catalog = FakeCatalog(mode, fakeClock)
        val marker = mode.copy(shouldReset = false, googleAnswer = FakeGoogleAnswer.EVERYTHING).toString()
        val isSeeded = caches.find(markerType, MARKER_ID) == "$VERSION $marker"
        if (mode.shouldReset || !isSeeded) {
            database.maintenanceDao().deleteEverything()
            if (!mode.startsEmpty) seedUserData(catalog)
            caches.save(markerType, MARKER_ID, "$VERSION $marker", accountId = null)
        }
        // The secrets of the demo live in memory: they are written again on every start.
        val accounts = database
            .accountDao()
            .all()
            .map { it.id }
            .toSet()
        writeFakeCredentials(secrets, catalog.accounts.filter { it.id in accounts })
        if (!mode.startsEmpty) {
            demoAuthenticatorAccounts(fakeClock).forEach { secrets.writeObject(SecretKeys.authenticator(it.id), it) }
        }
        seedProviderData(catalog, accounts)
        StackLog.tag("FakeData").i { "Demo ready: ${accounts.size} accounts" }
    }

    private suspend fun seedUserData(catalog: FakeCatalog) {
        catalog.accounts.forEach { database.accountDao().save(it.toEntity()) }
        catalog.projects.forEach { database.projectDao().save(it.toEntities()) }
        catalog.revenue.zip(listOf("Trailhead", "Trailhead")).forEach { (revenue, name) ->
            database.pushDao().saveHook(revenue.hook(name).toEntity())
        }
    }

    private suspend fun seedProviderData(catalog: FakeCatalog, accounts: Set<String>) {
        accounts.forEach { account ->
            seedAppStore(account, catalog.appStoreApps(account))
            catalog.playApps(account).let { if (it.isNotEmpty()) seedPlay(account, it, catalog) }
        }
        catalog.signingAssets.filter { it.accountId in accounts }.forEach {
            caches.save(CacheTypes.signingAssets, CacheIds.signingAssets(it.accountId), it, it.accountId)
        }
        catalog.codeHosts.forEach { (host, code) ->
            val account = FakeAccountIds.codeHost(host)
            if (account in accounts) seedCodeHost(account, code)
        }
        seedRevenue(catalog, accounts)
        seedServiceSnapshots(catalog, accounts)
        if (FakeAccountIds.FIREBASE in accounts) seedFirebase(FakeAccountIds.FIREBASE)
    }

    private suspend fun seedAppStore(account: String, apps: List<FakeAppStoreApp>) {
        val dao = database.appStoreDao()
        dao.saveApps(apps.map { it.app.toEntity() })
        apps.forEach { entry ->
            dao.replaceVersions(account, entry.app.id, entry.versions.map { it.version.toEntity(account) })
            dao.saveBuilds(entry.versions.map { it.build.toEntity(account, it.version.id) })
            dao.savePhasedReleases(entry.versions.mapNotNull { it.phasedRelease?.toEntity(account, it.version.id) })
            database.customerReviewDao().replace(account, entry.app.id, entry.reviews.map { it.toEntity(account) })
        }
    }

    private suspend fun seedPlay(account: String, apps: List<FakePlayApp>, catalog: FakeCatalog) {
        database.playAppDao().save(apps.map { it.app.toEntity(account) })
        apps.forEach { entry ->
            val name = entry.app.packageName
            caches.save(CacheTypes.playDetails, CacheIds.playDetails(account, name), entry.details, account)
            caches.save(CacheTypes.playListings, CacheIds.playListings(account, name), entry.listings, account)
            caches.save(CacheTypes.playTracks, CacheIds.playTracks(account, name), entry.tracks, account)
            caches.save(CacheTypes.playReleaseSummaries, CacheIds.playReleaseSummaries(account, name), entry.summaries, account)
            database.customerReviewDao().replace(account, name, entry.reviews.map { it.toEntity(account) })
        }
        caches.save(CacheTypes.playUsers, CacheIds.playUsers(account), catalog.play.users(), account)
        val seen = catalog.play.versionCodesSeen()
        caches.save(CacheTypes.playVersionCodesSeen, CacheIds.playVersionCodesSeen(account, seen.packageName), seen, account)
    }

    private suspend fun seedCodeHost(account: String, code: CodeHostCatalog) {
        val rows = code.repositories.mapIndexed { index, entry -> entry.repository.toEntity(account, entry.repository.id, index) }
        database.codeRepositoryDao().replace(account, rows)
        val state = CodeRepositoryListState(clock.now())
        caches.save(CacheTypes.codeRepositoryList, CacheIds.codeRepositoryList(account), state, account)
        caches.save(CacheTypes.codeRepositorySummaries, CacheIds.codeRepositorySummaries(account), code.summaries(), account)
        caches.save(CacheTypes.codeHostAccount, CacheIds.codeHostAccount(account), code.accountSnapshot(), account)
        code.snapshots().forEach {
            caches.save(CacheTypes.codeHostRepository, CacheIds.codeHostRepository(account, it.repository.id), it, account)
        }
    }

    /** The projects with the numbers of a dashboard that was opened before. */
    private suspend fun seedFirebase(account: String) {
        val projects = FirebaseCatalog.projects
        val list = FirebaseProjectsCache(projects.map { it.model() }.sortedBy { it.displayName })
        caches.save(CacheTypes.firebaseProjects, CacheIds.firebaseProjects(account), list, account)
        projects.forEach { project ->
            val id = project.projectId
            caches.save(CacheTypes.firebaseApps, CacheIds.firebaseApps(account, id), FirebaseAppsCache(project.apps.map { it.model() }), account)
            val numbers = demoFirebaseNumbers(account, project, FakeClock(clock.now()))
            caches.save(CacheTypes.firebaseNumbers, CacheIds.firebaseNumbers(account, id), numbers, account)
        }
    }

    private suspend fun seedRevenue(catalog: FakeCatalog, accounts: Set<String>) = catalog.revenue.forEach { revenue ->
        val events = revenue.events().filter { it.accountId in accounts }
        events.firstOrNull()?.let { database.revenueEventDao().deleteOfAccount(it.accountId) }
        database.revenueEventDao().add(events.map { it.toEntity() })
    }

    /** What Now's cards about TestFlight, downloads and Remote Config read. */
    private suspend fun seedServiceSnapshots(catalog: FakeCatalog, accounts: Set<String>) {
        if (FakeAccountIds.APP_STORE in accounts) {
            catalog.appStoreApps(FakeAccountIds.APP_STORE).forEach { entry ->
                val newest = entry.builds.maxBy { it.uploadedDate ?: clock.now() }
                val feedback = demoFeedback(entry.app.name, newest, FakeClock(clock.now()))
                val summary = TestFlightSummary(newest, groupCount = 2, externalGroupCount = 1, testerCount = 24, feedback)
                snapshot(FakeAccountIds.APP_STORE, ServiceSnapshotKey.testFlight(FakeAccountIds.APP_STORE, entry.app.id), summary)
            }
            mapOf("6479201101" to 1_284, "6479201102" to 312).forEach { (app, units) ->
                val key = ServiceSnapshotKey.downloads(FakeAccountIds.APP_STORE, app, DownloadsPeriod.WEEK)
                snapshot<AppStoreDownloadsResult>(FakeAccountIds.APP_STORE, key, AppStoreDownloadsResult.Units(units))
            }
        }
        if (FakeAccountIds.FIREBASE in accounts) {
            val published = FakeClock(clock.now()).hoursAgo(2.0)
            val summary = RemoteConfigSummary("37", published, parameterCount = 14, conditionCount = 3)
            val key = ServiceSnapshotKey.remoteConfig(FakeAccountIds.FIREBASE, FirebaseCatalog.trailhead.projectId)
            snapshot(FakeAccountIds.FIREBASE, key, summary)
        }
    }

    private suspend inline fun <reified T> snapshot(account: String, key: String, value: T) {
        val entry = ServiceSnapshotEntry(account, key, StackJson.encodeToString(serializer<T>(), value), clock.now())
        caches.save(CacheTypes.serviceSnapshot, CacheIds.serviceSnapshot(key), entry, account)
    }

    private companion object {
        /** Raise it when the catalogue changes what is written once. */
        const val VERSION = "v1"
        const val MARKER_ID = "marker"
        val markerType = CacheType("FakeDataSeedMarker", String.serializer())
    }
}
