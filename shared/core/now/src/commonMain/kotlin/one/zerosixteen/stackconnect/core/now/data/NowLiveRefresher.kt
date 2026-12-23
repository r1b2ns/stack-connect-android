package one.zerosixteen.stackconnect.core.now.data

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Connectivity
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.common.outcomeOf
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.deliveries.DeliveryBuildPolling
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.model.isLive
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostConnections
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** Reads one run again; `null` when it is gone. */
fun interface LiveRunSource {
    suspend fun run(accountId: String, repository: CodeRepository, runId: String): Outcome<CodePipelineRun?>
}

class ConnectedLiveRunSource(private val connections: CodeHostConnections) : LiveRunSource {
    override suspend fun run(accountId: String, repository: CodeRepository, runId: String) = outcomeOf {
        connections
            .codeHost(accountId)
            .getOrThrow()
            .pipelines
            .run(repository, runId)
            .getOrThrow()
    }
}

/**
 * Follows what is happening while Now is on screen: live runs every 30 seconds, builds that process every 2 minutes. It ends
 * when nothing is live any more or when a host asks to slow down, and starts again with the next sync.
 */
class NowLiveRefresher(
    private val source: LiveRunSource,
    private val builds: DeliveryBuildPolling,
    private val caches: CacheStore,
    private val conditions: Conditions,
    private val clock: Clock,
) {
    /** @param isAppActive the app is in front. @param syncEnds a new value each time a sync ends */
    class Conditions(val isAppActive: Flow<Boolean>, val connectivity: Connectivity, val syncEnds: Flow<Instant?>)

    private class LiveRun(val accountId: String, val repository: CodeRepository, val run: CodePipelineRun)

    private var lastBuildPoll = Instant.DISTANT_PAST

    /** Runs until it is cancelled. Call it only while the screen is visible. */
    suspend fun follow() = combine(
        conditions.isAppActive,
        conditions.connectivity.isOnline,
        conditions.syncEnds,
    ) { isActive, isOnline, sync ->
        (isActive && isOnline) to sync
    }.distinctUntilChanged().collectLatest { (canAsk, _) -> if (canAsk) loop() }

    private suspend fun loop() {
        while (true) {
            val hasRuns = liveRuns().isNotEmpty()
            val isProcessing = builds.processing(clock.now())
            if (!hasRuns && !isProcessing) return
            delay(if (hasRuns) runInterval else buildInterval)
            if (!pollRuns(liveRuns())) return
            if (isProcessing && clock.now() - lastBuildPoll >= buildInterval) {
                lastBuildPoll = clock.now()
                val _ = builds.poll(clock.now())
            }
        }
    }

    private suspend fun liveRuns(): List<LiveRun> = caches.observeAll(CacheTypes.codeHostRepository).first().flatMap { snapshot ->
        snapshot.runs.filter { it.isLive }.map { LiveRun(snapshot.accountId, snapshot.repository, it) }
    }

    /** `false` once a host asked to slow down. */
    private suspend fun pollRuns(runs: List<LiveRun>): Boolean {
        for (item in runs) {
            when (val answer = source.run(item.accountId, item.repository, item.run.id)) {
                is Outcome.Success -> {
                    answer.value?.takeIf { it != item.run }?.let { save(item, it) }
                }

                is Outcome.Failure -> {
                    log.w { "A live run was not read: ${answer.error::class.simpleName}" }
                    if (answer.error is AppError.RateLimited) return false
                }
            }
        }
        return true
    }

    /** Over what is stored by now: a sync may have written it meanwhile. */
    private suspend fun save(item: LiveRun, fresh: CodePipelineRun) {
        val id = CacheIds.codeHostRepository(item.accountId, item.repository.id)
        val stored = caches.find(CacheTypes.codeHostRepository, id) ?: return
        if (stored.runs.none { it.id == fresh.id }) return
        val updated = stored.copy(
            runs = stored.runs.map { if (it.id == fresh.id) fresh else it },
            runProgress = if (fresh.isLive) stored.runProgress else stored.runProgress?.minus(fresh.id)?.ifEmpty { null },
        )
        val _ = caches.save(CacheTypes.codeHostRepository, id, updated, item.accountId, stored.fetchedAt)
    }

    private companion object {
        val runInterval = 30.seconds
        val buildInterval = 2.minutes
        val log = StackLog.tag("Now")
    }
}
