package one.zerosixteen.stackconnect.core.now

import one.zerosixteen.stackconnect.core.model.CodeHostRepositorySnapshot
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.model.isLive
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlin.time.toJavaInstant

internal val RUN_WINDOW = 24.hours

/** Whole days by the calendar: 0 when both are the same day. */
internal fun daysBetween(from: Instant, to: Instant, zone: ZoneId): Int = ChronoUnit.DAYS
    .between(from.toJavaInstant().atZone(zone).toLocalDate(), to.toJavaInstant().atZone(zone).toLocalDate())
    .toInt()

/** When it ended, or started while that is all there is. */
internal val CodePipelineRun.endedAt: Instant? get() = finishedAt ?: startedAt

/** One workflow on one branch: its next run replaces the one before. */
internal val CodePipelineRun.workflowBranch: String get() = "${workflowId ?: name ?: "pipeline"}.${branch ?: "-"}"

/** The last run of each workflow on each branch that ended in the last day. */
internal fun List<CodePipelineRun>.latestEnded(now: Instant): List<CodePipelineRun> = this
    .filter { !it.isLive && now - (it.endedAt ?: Instant.DISTANT_PAST) < RUN_WINDOW }
    .groupBy { it.workflowBranch }
    .toSortedMap()
    .map { (_, runs) -> runs.maxWith(compareBy({ it.endedAt ?: Instant.DISTANT_PAST }, { it.id })) }

/** The same repository through two accounts counts once. */
internal fun List<CodeHostRepositorySnapshot>.distinctRepositories(): List<CodeHostRepositorySnapshot> =
    distinctBy { it.repository.id }
