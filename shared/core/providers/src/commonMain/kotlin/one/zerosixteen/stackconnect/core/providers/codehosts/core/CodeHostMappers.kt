package one.zerosixteen.stackconnect.core.providers.codehosts.core

import one.zerosixteen.stackconnect.core.model.CodeActivityEvent
import one.zerosixteen.stackconnect.core.model.CodeActivityKind
import one.zerosixteen.stackconnect.core.model.CodeComment
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeHostUser
import one.zerosixteen.stackconnect.core.model.CodePipelineConclusion
import one.zerosixteen.stackconnect.core.model.CodePipelineJob
import one.zerosixteen.stackconnect.core.model.CodePipelineJobDisplayState
import one.zerosixteen.stackconnect.core.model.CodePipelineJobHold
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodePipelineRunProgress
import one.zerosixteen.stackconnect.core.model.CodePipelineRunSegment
import one.zerosixteen.stackconnect.core.model.CodePipelineState
import one.zerosixteen.stackconnect.core.model.CodePipelineStatus
import one.zerosixteen.stackconnect.core.model.CodePipelineStep
import one.zerosixteen.stackconnect.core.model.CodePipelineTrigger
import one.zerosixteen.stackconnect.core.model.CodePullRequest
import one.zerosixteen.stackconnect.core.model.CodePullRequestClosure
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeRepositoryVisibility
import one.zerosixteen.stackconnect.core.model.CodeReviewDraftComment
import one.zerosixteen.stackconnect.core.model.CodeReviewLinePosition
import one.zerosixteen.stackconnect.core.model.CodeReviewLineSide
import one.zerosixteen.stackconnect.core.model.CodeTag
import one.zerosixteen.stackconnect.core.model.pipelineStatus
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostCapability
import one.zerosixteen.stackconnect.core.providers.codehosts.CodePullRequestCount
import kotlin.time.Instant
import io.github.r1b2ns.stackcore.CodeActivityEvent as CoreCodeActivityEvent
import io.github.r1b2ns.stackcore.CodeActivityKind as CoreCodeActivityKind
import io.github.r1b2ns.stackcore.CodeComment as CoreCodeComment
import io.github.r1b2ns.stackcore.CodeHostCapability as CoreCodeHostCapability
import io.github.r1b2ns.stackcore.CodeHostKind as CoreCodeHostKind
import io.github.r1b2ns.stackcore.CodeHostRepository as CoreCodeHostRepository
import io.github.r1b2ns.stackcore.CodeHostUser as CoreCodeHostUser
import io.github.r1b2ns.stackcore.CodeJobState as CoreCodeJobState
import io.github.r1b2ns.stackcore.CodePipelineJob as CoreCodePipelineJob
import io.github.r1b2ns.stackcore.CodePipelineJobHold as CoreCodePipelineJobHold
import io.github.r1b2ns.stackcore.CodePipelineRun as CoreCodePipelineRun
import io.github.r1b2ns.stackcore.CodePipelineStatus as CoreCodePipelineStatus
import io.github.r1b2ns.stackcore.CodePipelineStep as CoreCodePipelineStep
import io.github.r1b2ns.stackcore.CodePipelineTrigger as CoreCodePipelineTrigger
import io.github.r1b2ns.stackcore.CodePullRequest as CoreCodePullRequest
import io.github.r1b2ns.stackcore.CodePullRequestClosure as CoreCodePullRequestClosure
import io.github.r1b2ns.stackcore.CodePullRequestCount as CoreCodePullRequestCount
import io.github.r1b2ns.stackcore.CodeRepositoryVisibility as CoreCodeRepositoryVisibility
import io.github.r1b2ns.stackcore.CodeReviewDraftComment as CoreCodeReviewDraftComment
import io.github.r1b2ns.stackcore.CodeReviewLinePosition as CoreCodeReviewLinePosition
import io.github.r1b2ns.stackcore.CodeReviewLineSide as CoreCodeReviewLineSide
import io.github.r1b2ns.stackcore.CodeRunProgress as CoreCodeRunProgress
import io.github.r1b2ns.stackcore.CodeRunSegment as CoreCodeRunSegment
import io.github.r1b2ns.stackcore.CodeTag as CoreCodeTag

// The types the app stores: they keep the shape they have in the caches, so these mappers are written by hand.

internal fun instant(ms: Long): Instant = Instant.fromEpochMilliseconds(ms)

fun CoreCodeHostKind.toModel(): CodeHostKind = when (this) {
    CoreCodeHostKind.GIT_HUB -> CodeHostKind.GITHUB
    CoreCodeHostKind.GIT_LAB -> CodeHostKind.GITLAB
    CoreCodeHostKind.AZURE_DEV_OPS -> CodeHostKind.AZURE_DEV_OPS
}

/** `null` for a host a newer version of the app stored. */
fun CodeHostKind.toCoreOrNull(): CoreCodeHostKind? = when (this) {
    CodeHostKind.GITHUB -> CoreCodeHostKind.GIT_HUB
    CodeHostKind.GITLAB -> CoreCodeHostKind.GIT_LAB
    CodeHostKind.AZURE_DEV_OPS -> CoreCodeHostKind.AZURE_DEV_OPS
    CodeHostKind.UNKNOWN -> null
}

/** Only for what a connection gave: there is none to an unknown host. */
fun CodeHostKind.toCore(): CoreCodeHostKind = requireNotNull(toCoreOrNull()) { "Unknown code host" }

fun CoreCodeHostCapability.toModel(): CodeHostCapability = CodeHostCapability.valueOf(name)

fun CoreCodeHostUser.toModel() = CodeHostUser(login, displayName, id)

fun CodeHostUser.toCore() = CoreCodeHostUser(login, displayName, id)

fun CoreCodeRepositoryVisibility.toModel(): CodeRepositoryVisibility = when (this) {
    CoreCodeRepositoryVisibility.PUBLIC -> CodeRepositoryVisibility.PUBLIC
    CoreCodeRepositoryVisibility.PRIVATE -> CodeRepositoryVisibility.PRIVATE
    CoreCodeRepositoryVisibility.INTERNAL -> CodeRepositoryVisibility.INTERNAL
}

fun CodeRepositoryVisibility.toCore(): CoreCodeRepositoryVisibility = when (this) {
    CodeRepositoryVisibility.PUBLIC -> CoreCodeRepositoryVisibility.PUBLIC
    CodeRepositoryVisibility.PRIVATE -> CoreCodeRepositoryVisibility.PRIVATE
    CodeRepositoryVisibility.INTERNAL -> CoreCodeRepositoryVisibility.INTERNAL
}

fun CoreCodeHostRepository.toModel() = CodeRepository(
    host = host.toModel(),
    externalId = externalId,
    fullPath = fullPath,
    name = name,
    defaultBranch = defaultBranch,
    webUrl = webUrl,
    visibility = visibility.toModel(),
    lastActivityAt = lastActivityAtMs?.let(::instant),
    summary = summary,
)

fun CodeRepository.toCore() = CoreCodeHostRepository(
    host = host.toCore(),
    externalId = externalId,
    fullPath = fullPath,
    name = name,
    defaultBranch = defaultBranch,
    webUrl = webUrl,
    visibility = visibility.toCore(),
    lastActivityAtMs = lastActivityAt?.toEpochMilliseconds(),
    summary = summary,
)

fun CoreCodeTag.toModel() = CodeTag(
    name = name,
    commitSha = commitSha,
    date = dateMs?.let(::instant),
    commitTitle = commitTitle,
    commitAuthor = commitAuthor,
    message = message,
    hasRelease = hasRelease,
    webUrl = webUrl,
)

/** The core has one status where the app stores a state and a conclusion. */
internal val CoreCodePipelineStatus.state: CodePipelineState
    get() = when (this) {
        CoreCodePipelineStatus.QUEUED -> CodePipelineState.QUEUED
        CoreCodePipelineStatus.RUNNING -> CodePipelineState.RUNNING
        else -> CodePipelineState.COMPLETED
    }

internal val CoreCodePipelineStatus.conclusion: CodePipelineConclusion?
    get() = when (this) {
        CoreCodePipelineStatus.QUEUED, CoreCodePipelineStatus.RUNNING -> null
        CoreCodePipelineStatus.SUCCEEDED -> CodePipelineConclusion.SUCCEEDED
        CoreCodePipelineStatus.FAILED -> CodePipelineConclusion.FAILED
        CoreCodePipelineStatus.CANCELLED -> CodePipelineConclusion.CANCELLED
        CoreCodePipelineStatus.SKIPPED -> CodePipelineConclusion.SKIPPED
        CoreCodePipelineStatus.NEUTRAL -> CodePipelineConclusion.NEUTRAL
    }

fun CoreCodePipelineTrigger.toModel(): CodePipelineTrigger = when (this) {
    CoreCodePipelineTrigger.PUSH -> CodePipelineTrigger.PUSH
    CoreCodePipelineTrigger.PULL_REQUEST -> CodePipelineTrigger.PULL_REQUEST
    CoreCodePipelineTrigger.MANUAL -> CodePipelineTrigger.MANUAL
    CoreCodePipelineTrigger.SCHEDULE -> CodePipelineTrigger.SCHEDULE
    CoreCodePipelineTrigger.OTHER -> CodePipelineTrigger.OTHER
}

fun CodePipelineTrigger.toCore(): CoreCodePipelineTrigger = when (this) {
    CodePipelineTrigger.PUSH -> CoreCodePipelineTrigger.PUSH
    CodePipelineTrigger.PULL_REQUEST -> CoreCodePipelineTrigger.PULL_REQUEST
    CodePipelineTrigger.MANUAL -> CoreCodePipelineTrigger.MANUAL
    CodePipelineTrigger.SCHEDULE -> CoreCodePipelineTrigger.SCHEDULE
    CodePipelineTrigger.OTHER -> CoreCodePipelineTrigger.OTHER
}

fun CoreCodePipelineRun.toModel() = CodePipelineRun(
    id = id,
    name = name,
    branch = branch,
    commitSha = commitSha,
    state = status.state,
    conclusion = status.conclusion,
    rawStatus = rawStatus,
    startedAt = startedAtMs?.let(::instant),
    finishedAt = finishedAtMs?.let(::instant),
    webUrl = webUrl,
    workflowId = workflowId,
    title = title,
    author = author,
    runNumber = runNumber,
    trigger = trigger?.toModel(),
    pullRequestNumber = pullRequestNumber?.toInt(),
    workflowPath = workflowPath,
)

fun CodePipelineRun.toCore() = CoreCodePipelineRun(
    id = id,
    name = name,
    branch = branch,
    commitSha = commitSha,
    status = pipelineStatus.toCore(),
    rawStatus = rawStatus,
    startedAtMs = startedAt?.toEpochMilliseconds(),
    finishedAtMs = finishedAt?.toEpochMilliseconds(),
    webUrl = webUrl,
    workflowId = workflowId,
    title = title,
    author = author,
    runNumber = runNumber,
    trigger = trigger?.toCore(),
    pullRequestNumber = pullRequestNumber?.toLong(),
    workflowPath = workflowPath,
)

fun CoreCodePipelineJobHold.toModel(): CodePipelineJobHold = when (this) {
    CoreCodePipelineJobHold.PREVIOUS_STAGE -> CodePipelineJobHold.PREVIOUS_STAGE
    CoreCodePipelineJobHold.MANUAL_APPROVAL -> CodePipelineJobHold.MANUAL_APPROVAL
}

fun CodePipelineJobHold.toCore(): CoreCodePipelineJobHold = when (this) {
    CodePipelineJobHold.PREVIOUS_STAGE -> CoreCodePipelineJobHold.PREVIOUS_STAGE
    CodePipelineJobHold.MANUAL_APPROVAL -> CoreCodePipelineJobHold.MANUAL_APPROVAL
}

fun CoreCodePipelineStep.toModel() = CodePipelineStep(
    number = number.toInt(),
    name = name,
    state = status.state,
    conclusion = status.conclusion,
    logId = logId,
    errorMessages = errorMessages,
)

fun CodePipelineStep.toCore() = CoreCodePipelineStep(
    number = number.toLong(),
    name = name,
    status = CodePipelineStatus.of(state, conclusion).toCore(),
    logId = logId,
    errorMessages = errorMessages,
)

fun CoreCodePipelineJob.toModel() = CodePipelineJob(
    id = id,
    runId = runId,
    name = name,
    stage = stage,
    state = status.state,
    conclusion = status.conclusion,
    rawStatus = rawStatus,
    startedAt = startedAtMs?.let(::instant),
    finishedAt = finishedAtMs?.let(::instant),
    webUrl = webUrl,
    steps = steps.map { it.toModel() },
    allowsFailure = allowsFailure,
    hold = hold?.toModel(),
    waitsFor = waitsFor.ifEmpty { null },
    isPlaceholder = isPlaceholder,
    attempt = attempt?.toInt(),
)

fun CodePipelineJob.toCore() = CoreCodePipelineJob(
    id = id,
    runId = runId,
    name = name,
    stage = stage,
    status = CodePipelineStatus.of(state, conclusion).toCore(),
    rawStatus = rawStatus,
    startedAtMs = startedAt?.toEpochMilliseconds(),
    finishedAtMs = finishedAt?.toEpochMilliseconds(),
    webUrl = webUrl,
    steps = steps.map { it.toCore() },
    allowsFailure = allowsFailure,
    hold = hold?.toCore(),
    waitsFor = waitsFor.orEmpty(),
    isPlaceholder = isPlaceholder == true,
    attempt = attempt?.toUInt(),
)

fun CoreCodeJobState.toModel(): CodePipelineJobDisplayState = when (this) {
    CoreCodeJobState.SUCCEEDED -> CodePipelineJobDisplayState.SUCCEEDED
    CoreCodeJobState.FAILED -> CodePipelineJobDisplayState.FAILED
    CoreCodeJobState.RUNNING -> CodePipelineJobDisplayState.RUNNING
    CoreCodeJobState.QUEUED -> CodePipelineJobDisplayState.QUEUED
    CoreCodeJobState.WAITING -> CodePipelineJobDisplayState.WAITING
    CoreCodeJobState.MANUAL -> CodePipelineJobDisplayState.MANUAL
    CoreCodeJobState.NOT_RUN -> CodePipelineJobDisplayState.NOT_RUN
    CoreCodeJobState.CANCELLED -> CodePipelineJobDisplayState.CANCELLED
    CoreCodeJobState.SKIPPED -> CodePipelineJobDisplayState.SKIPPED
    CoreCodeJobState.NEUTRAL -> CodePipelineJobDisplayState.NEUTRAL
}

fun CoreCodeRunSegment.toModel() = CodePipelineRunSegment(name, state.toModel(), job, foldedCount?.toInt())

fun CoreCodeRunProgress.toModel(fetchedAt: Instant) =
    CodePipelineRunProgress(runId, segments.map { it.toModel() }, isStages, fetchedAt)

fun CoreCodePullRequestClosure.toModel(): CodePullRequestClosure = when (this) {
    CoreCodePullRequestClosure.MERGED -> CodePullRequestClosure.MERGED
    CoreCodePullRequestClosure.CLOSED -> CodePullRequestClosure.CLOSED
}

fun CodePullRequestClosure.toCore(): CoreCodePullRequestClosure = when (this) {
    CodePullRequestClosure.MERGED -> CoreCodePullRequestClosure.MERGED
    CodePullRequestClosure.CLOSED -> CoreCodePullRequestClosure.CLOSED
}

fun CoreCodePullRequest.toModel() = CodePullRequest(
    number = number.toInt(),
    title = title,
    author = author,
    createdAt = createdAtMs?.let(::instant),
    webUrl = webUrl,
    isDraft = isDraft,
    sourceBranch = sourceBranch,
    targetBranch = targetBranch,
    requestedReviewers = requestedReviewers,
    headSha = headSha,
    closure = closure?.toModel(),
    closedAt = closedAtMs?.let(::instant),
)

fun CodePullRequest.toCore() = CoreCodePullRequest(
    number = number.toLong(),
    title = title,
    author = author,
    createdAtMs = createdAt?.toEpochMilliseconds(),
    webUrl = webUrl,
    isDraft = isDraft,
    sourceBranch = sourceBranch,
    targetBranch = targetBranch,
    requestedReviewers = requestedReviewers.orEmpty(),
    headSha = headSha,
    closure = closure?.toCore(),
    closedAtMs = closedAt?.toEpochMilliseconds(),
)

fun CoreCodePullRequestCount.toModel() = CodePullRequestCount(count.toInt(), isLowerBound)

fun CoreCodeComment.toModel() = CodeComment(
    id = id,
    pullRequestNumber = pullRequestNumber.toInt(),
    author = author,
    body = body,
    filePath = filePath,
    line = line?.toInt(),
    createdAt = instant(createdAtMs),
    webUrl = webUrl,
)

fun CoreCodeActivityKind.toModel(): CodeActivityKind = when (this) {
    CoreCodeActivityKind.PUSH -> CodeActivityKind.PUSH
    CoreCodeActivityKind.MERGE -> CodeActivityKind.MERGE
    CoreCodeActivityKind.PULL_REQUEST_OPENED -> CodeActivityKind.PULL_REQUEST_OPENED
    CoreCodeActivityKind.TAG -> CodeActivityKind.TAG
    CoreCodeActivityKind.RELEASE -> CodeActivityKind.RELEASE
    CoreCodeActivityKind.COMMENT -> CodeActivityKind.COMMENT
}

fun CoreCodeActivityEvent.toModel() = CodeActivityEvent(
    id = id,
    kind = kind.toModel(),
    actor = actor,
    ref = reference,
    title = title,
    number = number?.toInt(),
    date = instant(dateMs),
    webUrl = webUrl,
    commitCount = commitCount?.toInt(),
)

fun CoreCodeReviewLineSide.toModel(): CodeReviewLineSide = when (this) {
    CoreCodeReviewLineSide.OLD -> CodeReviewLineSide.OLD
    CoreCodeReviewLineSide.NEW -> CodeReviewLineSide.NEW
}

fun CodeReviewLineSide.toCore(): CoreCodeReviewLineSide = when (this) {
    CodeReviewLineSide.OLD -> CoreCodeReviewLineSide.OLD
    CodeReviewLineSide.NEW -> CoreCodeReviewLineSide.NEW
}

fun CoreCodeReviewLinePosition.toModel() = CodeReviewLinePosition(path, oldPath, oldLine?.toInt(), newLine?.toInt(), side.toModel())

fun CodeReviewLinePosition.toCore() = CoreCodeReviewLinePosition(path, oldPath, oldLine?.toUInt(), newLine?.toUInt(), side.toCore())

/** The id and the date are the device's: the host gives its own. */
fun CodeReviewDraftComment.toCore() = CoreCodeReviewDraftComment(position.toCore(), body)
