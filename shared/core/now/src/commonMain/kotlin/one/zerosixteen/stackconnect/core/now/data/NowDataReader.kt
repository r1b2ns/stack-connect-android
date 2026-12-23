package one.zerosixteen.stackconnect.core.now.data

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationException
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.deliveries.DeliverySource
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AppModel
import one.zerosixteen.stackconnect.core.model.AppStoreDownloadsResult
import one.zerosixteen.stackconnect.core.model.AppleSigningAssetsSnapshot
import one.zerosixteen.stackconnect.core.model.CodeHostAccountSnapshot
import one.zerosixteen.stackconnect.core.model.CodeHostRepositorySnapshot
import one.zerosixteen.stackconnect.core.model.DeliveryTestFlightBuilds
import one.zerosixteen.stackconnect.core.model.DownloadsPeriod
import one.zerosixteen.stackconnect.core.model.FirebaseAppPlatform
import one.zerosixteen.stackconnect.core.model.FirebaseNumbers
import one.zerosixteen.stackconnect.core.model.FirebaseProjectModel
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseSummariesCache
import one.zerosixteen.stackconnect.core.model.GooglePlayTracksCache
import one.zerosixteen.stackconnect.core.model.PhasedReleaseModel
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.RemoteConfigSummary
import one.zerosixteen.stackconnect.core.model.ServiceSnapshotEntry
import one.zerosixteen.stackconnect.core.model.ServiceSnapshotKey
import one.zerosixteen.stackconnect.core.model.StackJson
import one.zerosixteen.stackconnect.core.model.StackProject
import one.zerosixteen.stackconnect.core.model.TestFlightSummary
import one.zerosixteen.stackconnect.core.now.AppServices
import one.zerosixteen.stackconnect.core.now.FirebaseProjectNumbers
import one.zerosixteen.stackconnect.core.now.NowData
import one.zerosixteen.stackconnect.core.now.PlayAppReleases
import one.zerosixteen.stackconnect.core.now.reviewEntries
import one.zerosixteen.stackconnect.core.providers.AccountIssue
import one.zerosixteen.stackconnect.core.sync.data.AccountAttention
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.data.AccountReview
import one.zerosixteen.stackconnect.core.sync.data.AppStoreAppRepository
import one.zerosixteen.stackconnect.core.sync.data.CodeRepositoryRepository
import one.zerosixteen.stackconnect.core.sync.data.CustomerReviewRepository
import one.zerosixteen.stackconnect.core.sync.data.FirebaseProjectRepository
import one.zerosixteen.stackconnect.core.sync.data.PlayApp
import one.zerosixteen.stackconnect.core.sync.data.PlayAppRepository
import one.zerosixteen.stackconnect.core.sync.data.ProjectRepository
import kotlin.time.Instant

/** Where the stored data of Now comes from. */
class NowDataDependencies(
    val accounts: AccountRepository,
    val attention: AccountAttention,
    val appStore: AppStoreAppRepository,
    val play: PlayAppRepository,
    val reviews: CustomerReviewRepository,
    val code: CodeRepositoryRepository,
    val firebase: FirebaseProjectRepository,
    val projects: ProjectRepository,
    val deliveries: DeliverySource,
    val caches: CacheStore,
)

/** What is stored, before it is put together. */
class NowSources internal constructor(
    internal val accounts: Accounts,
    internal val stores: Stores,
    internal val code: Code,
    internal val firebase: Map<String, List<FirebaseProjectModel>>,
    internal val numbers: List<FirebaseNumbers>,
) {
    internal class Accounts(val all: List<AccountModel>, val issues: Map<String, AccountIssue>, val projects: List<StackProject>)

    internal class Stores(val apps: AppStore, val play: Play, val reviews: List<AccountReview>)

    internal class AppStore(
        val apps: List<AppModel>,
        val phasedReleases: Map<String, PhasedReleaseModel>,
        val signing: List<AppleSigningAssetsSnapshot>,
        val services: List<ServiceSnapshotEntry>,
        val builds: List<DeliveryTestFlightBuilds>,
    )

    internal class Play(
        val apps: List<PlayApp>,
        val releases: List<GooglePlayReleaseSummariesCache>,
        val tracks: List<GooglePlayTracksCache>,
    )

    internal class Code(val repositories: List<CodeHostRepositorySnapshot>, val accounts: List<CodeHostAccountSnapshot>)
}

/** Reads everything Now shows from what is stored. It never asks a service. */
class NowDataReader(private val dependencies: NowDataDependencies) {
    private val caches = dependencies.caches

    /** A new value whenever something of it changed. */
    val sources: Flow<NowSources> = combine(
        combine(dependencies.accounts.accounts, dependencies.attention.issues, dependencies.projects.observe(), NowSources::Accounts),
        combine(appStore(), play(), dependencies.reviews.observeNewest(REVIEWS), NowSources::Stores),
        combine(dependencies.code.observeSnapshots(), caches.observeAll(CacheTypes.codeHostAccount), NowSources::Code),
        firebaseProjects(),
        caches.observeAll(CacheTypes.firebaseNumbers),
        ::NowSources,
    )

    private fun appStore() = combine(
        dependencies.appStore.observeApps(),
        dependencies.appStore.observePhasedReleases(),
        caches.observeAll(CacheTypes.signingAssets),
        caches.observeAll(CacheTypes.serviceSnapshot),
        caches.observeAll(CacheTypes.deliveryTestFlight),
        NowSources::AppStore,
    )

    private fun play() =
        combine(
            dependencies.play.observeApps(),
            dependencies.play.observeReleases(),
            caches.observeAll(CacheTypes.playTracks),
            NowSources::Play,
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun firebaseProjects(): Flow<Map<String, List<FirebaseProjectModel>>> = dependencies.accounts.accounts
        .map { accounts -> accounts.filter { it.providerType == ProviderType.FIREBASE }.map { it.id } }
        .distinctUntilChanged()
        .flatMapLatest { ids ->
            if (ids.isEmpty()) {
                flowOf(emptyMap())
            } else {
                combine(
                    ids.map { dependencies.firebase.observeProjects(it) },
                ) { projects -> ids.zip(projects.map { it.orEmpty() }).toMap() }
            }
        }

    suspend fun read(sources: NowSources, now: Instant, seenCardIds: Set<String> = emptySet()): NowData {
        val accounts = sources.accounts.all
            .sortedBy { it.createdAt }
            .associateBy { it.id }
        val apps = sources.stores.apps.apps
            .filter { !it.isArchived && it.accountId in accounts }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
        val services = sources.stores.apps.services
            .associateBy { it.key }
        val playApps = playApps(sources.stores.play, accounts)
        return NowData(
            now = now,
            accounts = accounts,
            issues = sources.accounts.issues,
            apps = apps,
            phasedReleases = sources.stores.apps.phasedReleases,
            services = apps.associate { (it.accountId to it.id) to appServices(it, services, sources.stores.apps.builds) },
            playApps = playApps,
            reviews = reviewEntries(sources.stores.reviews.map { it.accountId to it.review }, apps, playApps, accounts),
            repositories = sources.code.repositories
                .filter { it.accountId in accounts }
                .sortedWith(compareBy({ it.accountId }, { it.repository.fullPath })),
            codeUsers = sources.code.accounts
                .mapNotNull { snapshot -> snapshot.user?.let { snapshot.accountId to it } }
                .toMap(),
            signing = sources.stores.apps.signing
                .filter { it.accountId in accounts }
                .sortedBy { it.accountId },
            firebaseProjects = firebaseProjects(sources, accounts, services, apps, playApps),
            projects = sources.accounts.projects,
            deliveries = dependencies.deliveries.deliveries(now),
            seenCardIds = seenCardIds,
        )
    }

    private fun playApps(play: NowSources.Play, accounts: Map<String, AccountModel>): List<PlayAppReleases> {
        val releases = play.releases.associateBy { it.accountId to it.packageName }
        val tracks = play.tracks.associateBy { it.accountId to it.packageName }
        return play.apps
            .filter { !it.item.isArchived && it.accountId in accounts }
            .map { (accountId, app) ->
                val key = accountId to app.packageName
                PlayAppReleases(accountId, app, releases[key]?.summaries, tracks[key])
            }
    }

    private fun appServices(
        app: AppModel,
        services: Map<String, ServiceSnapshotEntry>,
        builds: List<DeliveryTestFlightBuilds>,
    ): AppServices {
        val testFlight = services[ServiceSnapshotKey.testFlight(app.accountId, app.id)]
        val downloads = services[ServiceSnapshotKey.downloads(app.accountId, app.id, DownloadsPeriod.WEEK)]
        val followed = builds.firstOrNull { it.accountId == app.accountId && it.appId == app.id }
        return AppServices(
            testFlight = testFlight?.decode(TestFlightSummary.serializer())?.let { summary ->
                if (followed == null || followed.fetchedAt <= testFlight.fetchedAt) summary else summary.updated(followed)
            },
            downloads = downloads?.decode(AppStoreDownloadsResult.serializer()),
            downloadsReadAt = downloads?.fetchedAt,
        )
    }

    /** The builds that are followed while they process are asked more often than the summary. */
    private fun TestFlightSummary.updated(followed: DeliveryTestFlightBuilds): TestFlightSummary {
        val build = latestBuild ?: return this
        val fresh = followed.builds.firstOrNull { it.id == build.id } ?: return this
        return copy(latestBuild = build.copy(processingState = fresh.processingState, isExpired = fresh.isExpired))
    }

    private suspend fun firebaseProjects(
        sources: NowSources,
        accounts: Map<String, AccountModel>,
        services: Map<String, ServiceSnapshotEntry>,
        apps: List<AppModel>,
        playApps: List<PlayAppReleases>,
    ): List<FirebaseProjectNumbers> {
        val numbers = sources.numbers.associateBy { it.accountId to it.projectId }
        return sources.firebase
            .flatMap { (accountId, projects) -> projects.map { accountId to it } }
            .mapNotNull { (accountId, project) ->
                val account = accounts[accountId] ?: return@mapNotNull null
                val read = numbers[accountId to project.projectId]
                // Only the crashes ask for the apps.
                val identifiers = if (read?.versionStability == null) emptyMap() else identifiers(accountId, project.projectId)
                FirebaseProjectNumbers(
                    accountId = accountId,
                    projectId = project.projectId,
                    name = project.displayName.ifEmpty { project.projectId },
                    accountName = account.name,
                    metrics = read?.metrics,
                    versionStability = read?.versionStability,
                    needsAccess = read?.needsAccess == true,
                    appStoreIds = apps
                        .filter { it.bundleId.lowercase() in identifiers[FirebaseAppPlatform.IOS].orEmpty() }
                        .mapTo(mutableSetOf()) { it.id },
                    playPackages = playApps
                        .map { it.app.packageName }
                        .filterTo(mutableSetOf()) { it.lowercase() in identifiers[FirebaseAppPlatform.ANDROID].orEmpty() },
                    remoteConfig = services[ServiceSnapshotKey.remoteConfig(accountId, project.projectId)]
                        ?.decode(RemoteConfigSummary.serializer()),
                )
            }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER, FirebaseProjectNumbers::name).thenBy { it.accountName })
    }

    /** In lowercase: a bundle id may be written in two ways. */
    private suspend fun identifiers(accountId: String, projectId: String): Map<FirebaseAppPlatform, Set<String>> = caches
        .find(CacheTypes.firebaseApps, CacheIds.firebaseApps(accountId, projectId))
        ?.apps
        .orEmpty()
        .groupBy({ it.platform }, { it.identifier?.lowercase() })
        .mapValues { (_, identifiers) -> identifiers.filterNotNullTo(mutableSetOf()) }

    /** One this version cannot read is asked again. */
    private fun <T> ServiceSnapshotEntry.decode(serializer: DeserializationStrategy<T>): T? = try {
        StackJson.decodeFromString(serializer, payload)
    } catch (_: SerializationException) {
        null
    }

    private companion object {
        /** Enough for the average, the counts and every new review. */
        const val REVIEWS = 2_000
    }
}
