package one.zerosixteen.stackconnect.core.push.live

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodePipelineJob
import one.zerosixteen.stackconnect.core.model.CodePipelineJobHold
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodePipelineState
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.push.relay.PushRelay
import one.zerosixteen.stackconnect.core.push.relay.RelayError
import one.zerosixteen.stackconnect.core.push.relay.RelayRunJobs
import one.zerosixteen.stackconnect.core.sync.code.RunJobsListener
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/**
 * Tells the push service the jobs of a run that has a live notification here: a webhook made after the run started missed the
 * first ones. GitHub only: the others say all the jobs each time.
 */
class RunJobsReporter(
    private val relay: PushRelay,
    private val live: LiveNotifications,
    private val scope: CoroutineScope,
    private val clock: Clock,
) : RunJobsListener {
    /** @param signature what was sent; `null` after a failure, so that the same goes again */
    private data class Sent(val signature: String?, val at: Instant)

    private val log = StackLog.tag("PushRelay")
    private val sending = Mutex()
    private val sent = mutableMapOf<String, Sent>()

    override fun onJobsRead(accountId: String, repository: CodeRepository, run: CodePipelineRun, jobs: List<CodePipelineJob>) {
        if (repository.host != CodeHostKind.GITHUB || !relay.isConfigured) return
        val _ = scope.launch { report("$accountId|${repository.id}|${run.id}", run, jobs) }
    }

    internal suspend fun report(runKey: String, run: CodePipelineRun, jobs: List<CodePipelineJob>) = sending.withLock {
        if (run.state == CodePipelineState.COMPLETED) {
            sent -= runKey
            return@withLock
        }
        val known = jobs.filter { it.isPlaceholder != true }.mapNotNull(::relayJob).take(RelayRunJobs.MAX_JOBS)
        val attempt = (jobs.mapNotNull { it.attempt }.maxOrNull() ?: 1).coerceIn(1, RelayRunJobs.MAX_ATTEMPT)
        val signature = "$attempt:" + known.joinToString { "${it.id}=${it.state}" }
        val now = clock.now()
        val last = sent[runKey]
        val isTooSoon = last != null && (last.signature == signature || now - last.at < interval)
        if (known.isEmpty() || isTooSoon || !isFollowed(runKey)) return@withLock
        sent[runKey] = Sent(signature, now)
        try {
            relay.reportRunJobs(RelayRunJobs(runKey, attempt, known))
        } catch (_: RelayError.NotFound) {
            log.d { "The push service does not follow this run" }
        } catch (error: RelayError) {
            sent[runKey] = Sent(signature = null, now)
            log.w { "Jobs not sent: ${error.category}" }
        }
    }

    private suspend fun isFollowed(runKey: String) = runKey in live.followedRuns() && relay.identity() != null

    internal companion object {
        val interval = 10.seconds

        fun relayJob(job: CodePipelineJob): RelayRunJobs.Job? {
            val name = job.name.trim().take(RelayRunJobs.MAX_NAME)
            if (job.id.isEmpty() || job.id.length > RelayRunJobs.MAX_ID || name.isEmpty()) return null
            return RelayRunJobs.Job(job.id, name, stateOf(job), job.startedAt?.epochSeconds)
        }

        private fun stateOf(job: CodePipelineJob): String = when {
            job.state == CodePipelineState.COMPLETED -> ended[job.rawStatus] ?: "neutral"

            job.rawStatus in open -> open.getValue(job.rawStatus)

            // Not a word of GitHub: a job from the cache.
            job.hold == CodePipelineJobHold.MANUAL_APPROVAL -> "manual"

            job.state == CodePipelineState.RUNNING -> "running"

            else -> "queued"
        }

        private val ended = mapOf(
            "success" to "succeeded",
            "failure" to "failed",
            "timed_out" to "failed",
            "cancelled" to "cancelled",
            "skipped" to "skipped",
        )

        private val open = mapOf(
            "queued" to "queued",
            "requested" to "queued",
            "pending" to "queued",
            // An environment waits for a reviewer.
            "waiting" to "manual",
            "in_progress" to "running",
        )
    }
}
