package one.zerosixteen.stackconnect.core.sync.play

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.model.GooglePlayQuotaCooldown
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseSummariesCache
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseSummaryModel
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/**
 * Reads the state of the releases of Google Play apps without spending the small quota Google gives: a sync and a list
 * that ask at the same time share one run, an app just read is not read again, only the tracks known to have a release
 * are asked, and after a quota error nothing is asked for a while.
 *
 * [scope] outlives the screens, so closing one does not stop a run another one waits for.
 */
class PlayReleaseSummaries(private val caches: CacheStore, private val clock: Clock, private val scope: CoroutineScope) {
    enum class Trigger { AUTOMATIC, PULL_TO_REFRESH }

    /** [entries] are what this run read and saved, [previous] what they replaced. */
    data class Result(
        val entries: Map<String, GooglePlayReleaseSummariesCache> = emptyMap(),
        val previous: Map<String, GooglePlayReleaseSummariesCache> = emptyMap(),
        val cooldown: GooglePlayQuotaCooldown? = null,
        val requestCount: Int = 0,
        val isShared: Boolean = false,
    )

    private class Run(val packages: Set<String>, val trigger: Trigger, val result: Deferred<Result>)

    private val mutex = Mutex()
    private val running = mutableMapOf<String, Run>()

    suspend fun refresh(accountId: String, packages: List<String>, trigger: Trigger, source: ReleaseSummariesSource): Result {
        val wanted = packages.toSet()
        while (true) {
            val (run, isOwn) = mutex.withLock {
                val current = running[accountId]?.takeIf { it.result.isActive }
                if (current != null) {
                    current to false
                } else {
                    val started = Run(wanted, trigger, scope.async { Reading(accountId, trigger, source).run(packages) })
                    running[accountId] = started
                    started to true
                }
            }
            val result = run.result.await()
            when {
                isOwn -> return result
                run.covers(wanted, trigger) -> return result.sharedWith(wanted)
            }
        }
    }

    suspend fun cooldown(accountId: String): GooglePlayQuotaCooldown? = caches
        .find(CacheTypes.playQuotaCooldown, CacheIds.playQuotaCooldown(accountId))
        ?.takeIf { it.until > clock.now() }

    private fun Run.covers(wanted: Set<String>, trigger: Trigger) =
        packages.containsAll(wanted) && (trigger == Trigger.AUTOMATIC || this.trigger == Trigger.PULL_TO_REFRESH)

    private fun Result.sharedWith(packages: Set<String>) = copy(
        entries = entries.filterKeys { it in packages },
        previous = previous.filterKeys { it in packages },
        requestCount = 0,
        isShared = true,
    )

    private inner class Reading(private val accountId: String, private val trigger: Trigger, private val source: ReleaseSummariesSource) {
        private val now = clock.now()

        suspend fun run(packages: List<String>): Result {
            val lastCooldown = caches.find(CacheTypes.playQuotaCooldown, CacheIds.playQuotaCooldown(accountId))
            val cooldown = lastCooldown?.takeIf { it.until > now }
            if (cooldown != null && trigger == Trigger.AUTOMATIC) return Result(cooldown = cooldown)

            val known = packages.associateWith {
                caches.find(
                    CacheTypes.playReleaseSummaries,
                    CacheIds.playReleaseSummaries(accountId, it),
                )
            }
            val plans = packages.mapNotNull { name -> plan(name, known[name])?.let { name to it } }.toMap()
            // During a cooldown one request finds out whether it is over.
            val answers = Queue(plans.flatMap { (name, plan) -> plan.tracks.map { name to it } }).ask(startsWithOne = cooldown != null)
            val entries = answers.complete.mapValues { (name, summaries) -> save(name, summaries, plans.getValue(name)) }
            return Result(
                entries = entries,
                previous = known.filterKeys { it in entries }.mapNotNull { (name, entry) -> entry?.let { name to it } }.toMap(),
                cooldown = updateCooldown(lastCooldown, answers),
                requestCount = answers.started,
            )
        }

        private suspend fun stored(packageName: String) =
            caches.find(CacheTypes.playReleaseSummaries, CacheIds.playReleaseSummaries(accountId, packageName))

        private suspend fun save(
            packageName: String,
            summaries: List<GooglePlayReleaseSummaryModel>,
            plan: Plan,
        ): GooglePlayReleaseSummariesCache {
            val entry =
                GooglePlayReleaseSummariesCache(accountId, packageName, summaries, now, plan.discoveredAt)
            caches.save(CacheTypes.playReleaseSummaries, CacheIds.playReleaseSummaries(accountId, packageName), entry, accountId)
            return entry
        }

        private suspend fun updateCooldown(stored: GooglePlayQuotaCooldown?, answers: Answers): GooglePlayQuotaCooldown? {
            val active = stored?.takeIf { it.until > now }
            val hit = answers.quotaHit
            val updated = when {
                hit != null -> {
                    // A new hit never shortens the wait of an earlier one.
                    val until = maxOf(now + maxOf(hit.retryAfter ?: Duration.ZERO, minimumCooldown), stored?.until ?: Instant.DISTANT_PAST)
                    GooglePlayQuotaCooldown(accountId, until, now, hit.detail)
                }

                active != null && answers.answered == 0 -> {
                    active
                }

                else -> {
                    null
                }
            }
            val id = CacheIds.playQuotaCooldown(accountId)
            when {
                updated == null -> if (stored != null) caches.delete(CacheTypes.playQuotaCooldown, id)
                updated != stored -> caches.save(CacheTypes.playQuotaCooldown, id, updated, accountId)
            }
            if (hit != null) log.w { "Google Play quota reached, asking again after ${updated?.until}" }
            return updated
        }

        /** `null` when there is nothing to ask about the app now. */
        private suspend fun plan(packageName: String, previous: GooglePlayReleaseSummariesCache?): Plan? {
            if (trigger == Trigger.AUTOMATIC && previous?.fetchedAt.isWithin(minimumInterval)) return null
            val tracks = caches.find(CacheTypes.playTracks, CacheIds.playTracks(accountId, packageName))
            val discoveredAt = previous?.tracksDiscoveredAt
            if (trigger == Trigger.PULL_TO_REFRESH || !discoveredAt.isWithin(discoveryInterval)) {
                val custom = tracks
                    ?.tracks
                    .orEmpty()
                    .map { it.track }
                    .filter { it.lowercase() !in standardTracks }
                return Plan(standardTracks + custom, discoveredAt = now)
            }
            // A track that answered with no release is known to be empty. The tracks screen may have seen more since then.
            val known = previous?.summaries.orEmpty().mapTo(mutableSetOf()) { it.track }
            tracks
                ?.takeIf { it.fetchedAt.isAfter(discoveredAt) }
                ?.tracks
                .orEmpty()
                .filter { it.releases.isNotEmpty() }
                .mapTo(known) { it.track }
            if (known.isEmpty()) return null
            return Plan(
                standardTracks.filter { it in known } + (known - standardTracks.toSet()).sorted(),
                discoveredAt,
            )
        }

        private fun Instant?.isWithin(interval: Duration) = this != null && now - this in Duration.ZERO..<interval

        private fun Instant?.isAfter(other: Instant?) = this != null && (other == null || this > other)

        /** Asks two tracks at a time and nothing more after Google says the quota is spent. */
        private inner class Queue(requests: List<Pair<String, String>>) {
            private val lock = Mutex()
            private val waiting = ArrayDeque(requests)
            private val names = requests.map { it.first }.distinct()
            private val summaries = mutableMapOf<String, List<GooglePlayReleaseSummaryModel>>()
            private val failed = mutableSetOf<String>()
            private var answers = Answers()

            suspend fun ask(startsWithOne: Boolean): Answers {
                if (startsWithOne) askWhile { answers.answered == 0 }
                coroutineScope { List(REQUESTS_AT_ONCE) { async { askWhile { true } } }.awaitAll() }
                failed += waiting.map { it.first }
                return answers.copy(complete = names.filter { it !in failed }.associateWith { summaries[it].orEmpty() })
            }

            private suspend fun askWhile(isWanted: () -> Boolean) {
                var hasMore = true
                while (hasMore && isWanted()) hasMore = askNext()
            }

            private suspend fun askNext(): Boolean {
                val (name, track) = lock.withLock {
                    val next = if (answers.quotaHit == null) waiting.removeFirstOrNull() else null
                    if (next != null) answers = answers.copy(started = answers.started + 1)
                    next
                } ?: return false
                val answer = source.releaseSummaries(name, track)
                lock.withLock {
                    when (answer) {
                        is Outcome.Success -> {
                            answers = answers.copy(answered = answers.answered + 1)
                            summaries[name] = summaries[name].orEmpty() + answer.value
                        }

                        is Outcome.Failure -> {
                            failed += name
                            (answer.error as? AppError.RateLimited)?.let { answers = answers.copy(quotaHit = answers.quotaHit ?: it) }
                        }
                    }
                }
                return true
            }
        }
    }

    /** [discoveredAt] is when every track was last asked, this time included. */
    private class Plan(val tracks: List<String>, val discoveredAt: Instant?)

    /** [complete] has only the apps whose every track answered. */
    private data class Answers(
        val complete: Map<String, List<GooglePlayReleaseSummaryModel>> = emptyMap(),
        val quotaHit: AppError.RateLimited? = null,
        val started: Int = 0,
        val answered: Int = 0,
    )

    companion object {
        val standardTracks: List<String> = listOf("production", "beta", "alpha", "internal")
        val minimumCooldown: Duration = 15.minutes
        val minimumInterval: Duration = 10.minutes
        val discoveryInterval: Duration = 24.hours
        private const val REQUESTS_AT_ONCE = 2
        private val log = StackLog.tag("Sync")
    }
}
