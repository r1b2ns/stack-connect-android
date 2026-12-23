package one.zerosixteen.stackconnect.core.now.data

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.serialization.KSerializer
import one.zerosixteen.stackconnect.core.common.Connectivity
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.AppStoreDownloadsResult
import one.zerosixteen.stackconnect.core.model.DownloadsPeriod
import one.zerosixteen.stackconnect.core.model.NowWidgetTarget
import one.zerosixteen.stackconnect.core.model.RemoteConfigSummary
import one.zerosixteen.stackconnect.core.model.ServiceSnapshotEntry
import one.zerosixteen.stackconnect.core.model.ServiceSnapshotKey
import one.zerosixteen.stackconnect.core.model.StackJson
import one.zerosixteen.stackconnect.core.model.TestFlightSummary
import one.zerosixteen.stackconnect.core.now.NowData
import one.zerosixteen.stackconnect.core.now.byDailyUsers
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/**
 * Asks again what is old: TestFlight and Remote Config after 15 minutes, downloads after 6 hours. Three at a time, one pass at
 * a time, and only a few of each kind. What fails keeps the answer that is stored, and waits before it is asked again.
 */
class ServiceSnapshotRefresher(
    private val source: ServiceSnapshotSource,
    private val reader: NowDataReader,
    private val caches: CacheStore,
    private val connectivity: Connectivity,
    private val clock: Clock,
) {
    private val pass = Mutex()
    private val failedAt = ConcurrentHashMap<String, Instant>()

    private class Job(val accountId: String, val key: String, val maxAge: Duration, val fetch: suspend () -> Outcome<String>)

    /** @param pinned these Firebase projects before the others */
    suspend fun refreshStale(pinned: Set<NowWidgetTarget.FirebaseProject> = emptySet()) {
        if (!connectivity.isOnline.value || !pass.tryLock()) return
        try {
            val data = reader.read(reader.sources.first(), clock.now())
            val _ = jobs(data, pinned).filter { isDue(it) }.mapAtMost(AT_ONCE) { run(it) }
        } finally {
            pass.unlock()
        }
    }

    private fun jobs(data: NowData, pinned: Set<NowWidgetTarget.FirebaseProject>): List<Job> {
        val testFlight = data.apps
            .filter { data.canView(it.accountId, AccountRuleResource.TEST_FLIGHT) }
            .take(PER_KIND)
            .map { app ->
                Job(app.accountId, ServiceSnapshotKey.testFlight(app.accountId, app.id), summaryAge) {
                    source.testFlight(app.accountId, app.id).encoded(TestFlightSummary.serializer())
                }
            }
        val downloads = data.apps.take(PER_KIND).map { app ->
            Job(app.accountId, ServiceSnapshotKey.downloads(app.accountId, app.id, DownloadsPeriod.WEEK), downloadsAge) {
                source.downloads(app.accountId, app.id).encoded(AppStoreDownloadsResult.serializer())
            }
        }
        val remoteConfig = data.firebaseProjects
            .sortedWith(byDailyUsers)
            .sortedByDescending { NowWidgetTarget.FirebaseProject(it.accountId, it.projectId) in pinned }
            .take(PER_KIND)
            .map { project ->
                Job(project.accountId, ServiceSnapshotKey.remoteConfig(project.accountId, project.projectId), summaryAge) {
                    source.remoteConfig(project.accountId, project.projectId).encoded(RemoteConfigSummary.serializer())
                }
            }
        return testFlight + downloads + remoteConfig
    }

    private fun <T> Outcome<T>.encoded(serializer: KSerializer<T>): Outcome<String> = when (this) {
        is Outcome.Success -> Outcome.Success(StackJson.encodeToString(serializer, value))
        is Outcome.Failure -> this
    }

    private suspend fun isDue(job: Job): Boolean {
        val now = clock.now()
        val hasJustFailed = failedAt[job.key]?.let { now - it < retryAfter } == true
        if (hasJustFailed) return false
        val stored = caches.find(CacheTypes.serviceSnapshot, CacheIds.serviceSnapshot(job.key)) ?: return true
        return now - stored.fetchedAt >= job.maxAge
    }

    private suspend fun run(job: Job) {
        when (val answer = job.fetch()) {
            is Outcome.Success -> {
                failedAt.remove(job.key)
                val entry = ServiceSnapshotEntry(job.accountId, job.key, answer.value, clock.now())
                val _ = caches.save(CacheTypes.serviceSnapshot, CacheIds.serviceSnapshot(job.key), entry, job.accountId)
            }

            is Outcome.Failure -> {
                failedAt[job.key] = clock.now()
                // Without the key: it names an app or a project.
                log.w { "A ${job.key.substringBefore('.')} snapshot was not read: ${answer.error::class.simpleName}" }
            }
        }
    }

    private companion object {
        const val AT_ONCE = 3
        const val PER_KIND = 20
        val summaryAge = 15.minutes
        val downloadsAge = 6.hours
        val retryAfter = 15.minutes
        val log = StackLog.tag("Now")
    }
}
