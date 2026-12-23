package one.zerosixteen.stackconnect.core.deliveries

import io.github.r1b2ns.stackcore.AppDistributionReleaseInfo
import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.common.outcomeOf
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.model.AppDistributionRelease
import one.zerosixteen.stackconnect.core.model.BuildModel
import one.zerosixteen.stackconnect.core.model.DeliveryAppDistributionReleases
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import one.zerosixteen.stackconnect.core.sync.PostSyncPhase
import one.zerosixteen.stackconnect.core.sync.PostSyncStep
import one.zerosixteen.stackconnect.core.sync.SyncChange
import one.zerosixteen.stackconnect.core.sync.SyncMode
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/** The two questions deliveries ask of the stores. Google Play is not one: its sync already dates each version code. */
interface DeliveryBuildSource {
    /** The newest builds, one request. */
    suspend fun testFlight(accountId: String, appId: String): Outcome<List<BuildModel>>

    suspend fun appDistribution(accountId: String, firebaseAppId: String): Outcome<List<AppDistributionRelease>>
}

class ConnectedDeliveryBuildSource(private val connections: AccountConnections) : DeliveryBuildSource {
    override suspend fun testFlight(accountId: String, appId: String) = outcomeOf {
        connections
            .appStore(accountId)
            .getOrThrow()
            .buildsPage(appId, limit = BUILD_LIMIT)
            .getOrThrow()
            .items
    }

    override suspend fun appDistribution(accountId: String, firebaseAppId: String) = outcomeOf {
        connections
            .firebase(accountId)
            .getOrThrow()
            .releases(firebaseAppId)
            .getOrThrow()
            .mapNotNull { it.toModel() }
    }

    private fun AppDistributionReleaseInfo.toModel(): AppDistributionRelease? {
        val created = createTime.let(Instant::parseOrNull) ?: return null
        return AppDistributionRelease(id, displayVersion, buildVersion, created, consoleUrl?.takeIf { it.startsWith("https://") })
    }
}

/**
 * After a sync: reads the newest builds of the apps that watched repositories deliver to, no more than a few, and records
 * the deliveries. A store that does not answer keeps the builds that are known.
 */
class DeliveryTargetsSync(
    private val loader: DeliveryLoader,
    private val source: DeliveryBuildSource,
    private val caches: CacheStore,
    private val recorder: DeliveryRecorder,
    private val clock: Clock,
) : PostSyncStep,
    DeliveryBuildPolling {
    override val phase = PostSyncPhase.DELIVERIES

    override suspend fun run(mode: SyncMode, changes: SyncChange) {
        val context = loader.context()
        testFlightApps(context).filter { it.accountId !in changes.failures }.forEach { refreshTestFlight(it.accountId, it.appId) }
        context.linkedApps
            .filter { it.store == DeliveryStore.APP_DISTRIBUTION }
            .take(
                MAX_FIREBASE_APPS,
            ).forEach { refreshAppDistribution(it) }
        recorder.record(notifies = mode == SyncMode.LIGHTWEIGHT)
    }

    /** The linked ones first, then those that got a build before. */
    private fun testFlightApps(context: DeliveryContext): List<DeliveryApp> {
        val linked = context.linkedApps.filter { it.store == DeliveryStore.TEST_FLIGHT }
        val remembered = context.catalog
            .map { it.app }
            .filter { it.store == DeliveryStore.TEST_FLIGHT && it.key in context.memory.matchedApps }
        return (linked + remembered).distinctBy { it.key }.take(MAX_TEST_FLIGHT_APPS)
    }

    private suspend fun refreshTestFlight(accountId: String, appId: String): Boolean {
        val fresh = when (val answer = source.testFlight(accountId, appId)) {
            is Outcome.Success -> {
                answer.value
            }

            is Outcome.Failure -> {
                log.w { "TestFlight builds not read: ${answer.error::class.simpleName}" }
                return false
            }
        }
        val id = CacheIds.deliveryTestFlight(accountId, appId)
        val previous = caches.find(CacheTypes.deliveryTestFlight, id)
        val merged = previous.merged(fresh, accountId, appId, clock.now())
        return caches.save(CacheTypes.deliveryTestFlight, id, merged, accountId) && merged.builds != previous?.builds
    }

    private suspend fun refreshAppDistribution(app: DeliveryApp) {
        when (val answer = source.appDistribution(app.accountId, app.appId)) {
            is Outcome.Success -> {
                val newest = answer.value.sortedByDescending { it.createTime }.take(BUILD_LIMIT)
                val entry = DeliveryAppDistributionReleases(app.accountId, app.appId, newest, clock.now())
                caches.save(
                    CacheTypes.deliveryAppDistribution,
                    CacheIds.deliveryAppDistribution(app.accountId, app.appId),
                    entry,
                    app.accountId,
                )
            }

            is Outcome.Failure -> {
                log.w { "App Distribution releases not read: ${answer.error::class.simpleName}" }
            }
        }
    }

    override suspend fun processing(now: Instant): Boolean = processingApps(now).isNotEmpty()

    override suspend fun poll(now: Instant): Boolean {
        val hasChanged = processingApps(now).map { (accountId, appId) -> refreshTestFlight(accountId, appId) }.any { it }
        if (hasChanged) recorder.record(notifies = false)
        return hasChanged
    }

    /** A build that takes longer is stuck: the sync looks at it now and then. */
    private suspend fun processingApps(now: Instant): List<Pair<String, String>> = caches
        .observeAll(CacheTypes.deliveryTestFlight)
        .first()
        .filter { history ->
            history.builds.any { it.isProcessing && !it.isExpired && (it.uploadedDate ?: Instant.DISTANT_PAST) >= now - longestProcessing }
        }.map { it.accountId to it.appId }

    private companion object {
        const val MAX_TEST_FLIGHT_APPS = 12
        const val MAX_FIREBASE_APPS = 6
        val longestProcessing = 6.hours
        val log = StackLog.tag("Deliveries")
    }
}
