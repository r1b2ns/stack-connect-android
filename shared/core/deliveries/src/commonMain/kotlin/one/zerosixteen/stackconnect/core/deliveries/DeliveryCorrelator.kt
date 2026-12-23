package one.zerosixteen.stackconnect.core.deliveries

import one.zerosixteen.stackconnect.core.deliveries.DeliveryStageKind.CI
import one.zerosixteen.stackconnect.core.deliveries.DeliveryStageKind.PROCESSING
import one.zerosixteen.stackconnect.core.deliveries.DeliveryStageKind.PUSH
import one.zerosixteen.stackconnect.core.deliveries.DeliveryStageKind.READY
import one.zerosixteen.stackconnect.core.deliveries.DeliveryStageKind.UPLOAD
import one.zerosixteen.stackconnect.core.model.CodeActivityEvent
import one.zerosixteen.stackconnect.core.model.CodeActivityKind
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodePipelineStatus
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.DeliveryMemory
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.model.isLive
import one.zerosixteen.stackconnect.core.model.pipelineStatus
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** @param links the apps of each repository, by its id. @param builds by the key of their app */
data class DeliveryInput(
    val repositories: List<DeliveryRepositoryRuns>,
    val links: Map<String, List<DeliveryApp>>,
    val builds: Map<String, List<DeliveryStoreBuild>>,
    val memory: DeliveryMemory,
    val now: Instant,
)

/**
 * Joins the runs with the builds they made. The same stored data always gives the same deliveries, the ones iOS finds.
 *
 * - Followed are the runs on `deploy/` and `release/` branches and those of a workflow that delivered before. A run on the main
 *   branch of a repository that delivered before is one once a build is found for it.
 * - A build belongs to a run when it reached the store after the run started and at most half an hour after it ended. When
 *   two runs could have made it, it is of the one that started last. Each app has one build in a run, the latest.
 */
object DeliveryCorrelator {
    fun deliveries(input: DeliveryInput): List<Delivery> {
        val candidates = candidates(input)
        val targets = assign(input.builds, candidates, input.now)
        return candidates
            .mapNotNull { candidate ->
                val own = targets[candidate.id].orEmpty().sortedWith(compareBy({ it.app.name }, { it.app.key }))
                delivery(candidate, own, input.now)
            }.sortedWith(compareByDescending<Delivery> { it.startedAt }.thenByDescending { it.id })
    }

    private data class Candidate(
        val id: String,
        val accountId: String,
        val repository: CodeRepository,
        val run: CodePipelineRun,
        val apps: List<DeliveryApp>,
        val start: Instant,
        val showsBeforeMatch: Boolean,
        val pushedAt: Instant?,
    )

    private fun candidates(input: DeliveryInput): List<Candidate> = input.repositories
        .flatMap { entry ->
            val apps = input.links[entry.repository.id].orEmpty()
            if (apps.isEmpty()) emptyList() else entry.runs.mapNotNull { candidate(entry, it, apps, input.memory) }
        }.distinctBy { it.id }

    private fun candidate(
        entry: DeliveryRepositoryRuns,
        run: CodePipelineRun,
        apps: List<DeliveryApp>,
        memory: DeliveryMemory,
    ): Candidate? {
        val start = run.startedAt ?: return null
        if (run.pipelineStatus == CodePipelineStatus.CANCELLED || run.pipelineStatus == CodePipelineStatus.SKIPPED) return null
        val repositoryId = entry.repository.id
        val isExpected = isDeliveryBranch(run.branch) ||
            runKey(repositoryId, run.id) in memory.matchedRuns ||
            workflowKey(repositoryId, run) in memory.matchedWorkflowBranches
        val isPossible = run.branch?.lowercase() in mainBranches && repositoryId in memory.matchedRepositories
        if (!isExpected && !isPossible) return null
        return Candidate(
            id = Delivery.id(entry.accountId, repositoryId, run.id),
            accountId = entry.accountId,
            repository = entry.repository,
            run = run,
            apps = apps,
            start = start,
            showsBeforeMatch = isExpected,
            pushedAt = pushTime(run, start, entry.events),
        )
    }

    fun isDeliveryBranch(branch: String?): Boolean {
        val name = branch?.lowercase() ?: return false
        return deliveryBranches.any { name.startsWith(it) && name.length > it.length }
    }

    private fun pushTime(run: CodePipelineRun, start: Instant, events: List<CodeActivityEvent>): Instant? = events
        .filter { it.kind == CodeActivityKind.PUSH && run.branch != null && it.ref == run.branch && it.date in (start - pushWindow)..start }
        .maxOfOrNull { it.date }

    private fun Candidate.holds(build: DeliveryStoreBuild, now: Instant): Boolean {
        val end = maxOf((run.finishedAt ?: maxOf(now, start)) + grace, start)
        return build.latest >= start && build.earliest <= end
    }

    private fun assign(
        builds: Map<String, List<DeliveryStoreBuild>>,
        candidates: List<Candidate>,
        now: Instant,
    ): Map<String, List<DeliveryTarget>> = builds
        .flatMap { (appKey, ofApp) ->
            ofApp.mapNotNull { build ->
                candidates
                    .filter { candidate -> candidate.apps.any { it.key == appKey } && candidate.holds(build, now) }
                    .maxWithOrNull(compareBy({ it.start }, { it.id }))
                    ?.let { winner -> winner.id to DeliveryTarget(winner.apps.first { it.key == appKey }, build) }
            }
        }.groupBy({ it.first }, { it.second })
        .mapValues { (_, targets) ->
            targets.groupBy { it.app.key }.values.map { ofApp -> ofApp.maxWith(compareBy({ it.build.latest }, { it.build.id })) }
        }

    private fun delivery(candidate: Candidate, targets: List<DeliveryTarget>, now: Instant): Delivery? {
        if (targets.isEmpty() && !candidate.showsBeforeMatch) return null
        val state = state(candidate.run, targets, now) ?: return null
        return Delivery(
            id = candidate.id,
            accountId = candidate.accountId,
            repository = candidate.repository,
            run = candidate.run,
            apps = candidate.apps,
            targets = targets,
            state = state,
            stages = stages(candidate, targets, state),
            endedAt = endedAt(candidate.run, targets, state),
        )
    }

    /** `null` for a run that ended and whose build never came: it is a run like any other. */
    private fun state(run: CodePipelineRun, targets: List<DeliveryTarget>, now: Instant): DeliveryState? {
        val builds = targets.map { it.build.state }
        return when {
            run.pipelineStatus == CodePipelineStatus.FAILED || DeliveryStoreBuild.State.FAILED in builds -> DeliveryState.FAILED
            DeliveryStoreBuild.State.PROCESSING in builds -> DeliveryState.PROCESSING
            builds.isNotEmpty() -> DeliveryState.READY
            run.isLive -> DeliveryState.RUNNING
            else -> DeliveryState.WAITING_FOR_STORE.takeIf { run.finishedAt?.let { now <= it + grace } == true }
        }
    }

    private fun endedAt(run: CodePipelineRun, targets: List<DeliveryTarget>, state: DeliveryState): Instant? = when {
        state == DeliveryState.READY -> targets.maxOf { it.build.readyAt }
        state != DeliveryState.FAILED -> null
        run.pipelineStatus == CodePipelineStatus.FAILED -> run.finishedAt ?: run.startedAt
        else -> targets.failed().maxOf { it.build.readyAt }
    }

    private fun List<DeliveryTarget>.failed() = filter { it.build.state == DeliveryStoreBuild.State.FAILED }

    private fun stages(candidate: Candidate, targets: List<DeliveryTarget>, state: DeliveryState): List<DeliveryStage> {
        val run = candidate.run
        val pushedAt = candidate.pushedAt ?: candidate.start
        val hasFailedRun = run.pipelineStatus == CodePipelineStatus.FAILED
        val uploadedAt = targets.minOfOrNull { it.build.latest }
        val ci = when {
            hasFailedRun -> DeliveryStage(CI, DeliveryStageStatus.FAILED, candidate.start, run.finishedAt)
            run.isLive && targets.isEmpty() -> DeliveryStage(CI, DeliveryStageStatus.CURRENT, candidate.start)
            else -> DeliveryStage(CI, DeliveryStageStatus.DONE, candidate.start, run.finishedAt ?: uploadedAt)
        }
        val upload = when {
            hasFailedRun -> DeliveryStage(UPLOAD, DeliveryStageStatus.NOT_STARTED)
            uploadedAt != null -> DeliveryStage(UPLOAD, DeliveryStageStatus.DONE, uploadedAt, uploadedAt)
            state == DeliveryState.WAITING_FOR_STORE -> DeliveryStage(UPLOAD, DeliveryStageStatus.CURRENT, run.finishedAt)
            else -> DeliveryStage(UPLOAD, DeliveryStageStatus.NOT_STARTED)
        }
        val processing = if (hasFailedRun) DeliveryStage(PROCESSING, DeliveryStageStatus.NOT_STARTED) else processing(targets)
        val ready = if (state == DeliveryState.READY) {
            val readyAt = targets.maxOf { it.build.readyAt }
            DeliveryStage(READY, DeliveryStageStatus.DONE, readyAt, readyAt)
        } else {
            DeliveryStage(READY, DeliveryStageStatus.NOT_STARTED)
        }
        return listOf(DeliveryStage(PUSH, DeliveryStageStatus.DONE, pushedAt, pushedAt), ci, upload, processing, ready)
    }

    /** Only App Store Connect has this stage. */
    private fun processing(targets: List<DeliveryTarget>): DeliveryStage {
        if (targets.isEmpty()) return DeliveryStage(PROCESSING, DeliveryStageStatus.NOT_STARTED)
        val apple = targets.filter { it.store == DeliveryStore.TEST_FLIGHT }
        if (apple.isEmpty()) return DeliveryStage(PROCESSING, DeliveryStageStatus.SKIPPED)
        val start = apple.minOf { it.build.latest }
        val failed = apple.failed()
        return when {
            failed.isNotEmpty() -> {
                DeliveryStage(PROCESSING, DeliveryStageStatus.FAILED, start, failed.maxOf { it.build.readyAt })
            }

            apple.any { it.build.state == DeliveryStoreBuild.State.PROCESSING } -> {
                DeliveryStage(PROCESSING, DeliveryStageStatus.CURRENT, start)
            }

            else -> {
                DeliveryStage(PROCESSING, DeliveryStageStatus.DONE, start, apple.mapNotNull { it.build.processedAt }.maxOrNull())
            }
        }
    }

    private val grace = 30.minutes
    private val pushWindow = 1.hours
    private val deliveryBranches = listOf("deploy/", "release/")
    private val mainBranches = setOf("main", "master")
}
