package one.zerosixteen.stackconnect.core.providers.codehosts.core

import one.zerosixteen.stackconnect.core.model.CodeDeploymentApprovalOutcome
import one.zerosixteen.stackconnect.core.model.CodeDeploymentApprovalRequest
import one.zerosixteen.stackconnect.core.model.CodeDeploymentApprovalStatus
import one.zerosixteen.stackconnect.core.model.CodeDeploymentDecision
import one.zerosixteen.stackconnect.core.model.CodePendingDeployment
import one.zerosixteen.stackconnect.core.model.CodePipelineStatus
import one.zerosixteen.stackconnect.core.model.CodeRunFilter
import one.zerosixteen.stackconnect.core.model.CodeRunJob
import one.zerosixteen.stackconnect.core.model.CodeRunJobCount
import one.zerosixteen.stackconnect.core.model.CodeRunOverview
import one.zerosixteen.stackconnect.core.model.CodeRunStage
import one.zerosixteen.stackconnect.core.model.CodeRunStatusFilter
import one.zerosixteen.stackconnect.core.model.CodeWorkflow
import one.zerosixteen.stackconnect.core.model.CodeWorkflowInput
import one.zerosixteen.stackconnect.core.model.CodeWorkflowInputKind
import io.github.r1b2ns.stackcore.CodeDeploymentApprovalOutcome as CoreCodeDeploymentApprovalOutcome
import io.github.r1b2ns.stackcore.CodeDeploymentApprovalRequest as CoreCodeDeploymentApprovalRequest
import io.github.r1b2ns.stackcore.CodeDeploymentApprovalStatus as CoreCodeDeploymentApprovalStatus
import io.github.r1b2ns.stackcore.CodeDeploymentDecision as CoreCodeDeploymentDecision
import io.github.r1b2ns.stackcore.CodePendingDeployment as CoreCodePendingDeployment
import io.github.r1b2ns.stackcore.CodePipelineStatus as CoreCodePipelineStatus
import io.github.r1b2ns.stackcore.CodeRunFilter as CoreCodeRunFilter
import io.github.r1b2ns.stackcore.CodeRunJob as CoreCodeRunJob
import io.github.r1b2ns.stackcore.CodeRunJobCount as CoreCodeRunJobCount
import io.github.r1b2ns.stackcore.CodeRunOverview as CoreCodeRunOverview
import io.github.r1b2ns.stackcore.CodeRunStage as CoreCodeRunStage
import io.github.r1b2ns.stackcore.CodeRunStatusFilter as CoreCodeRunStatusFilter
import io.github.r1b2ns.stackcore.CodeWorkflow as CoreCodeWorkflow
import io.github.r1b2ns.stackcore.CodeWorkflowInput as CoreCodeWorkflowInput
import io.github.r1b2ns.stackcore.CodeWorkflowInputKind as CoreCodeWorkflowInputKind

fun CoreCodePipelineStatus.toModel(): CodePipelineStatus = when (this) {
    CoreCodePipelineStatus.QUEUED -> CodePipelineStatus.QUEUED
    CoreCodePipelineStatus.RUNNING -> CodePipelineStatus.RUNNING
    CoreCodePipelineStatus.SUCCEEDED -> CodePipelineStatus.SUCCEEDED
    CoreCodePipelineStatus.FAILED -> CodePipelineStatus.FAILED
    CoreCodePipelineStatus.CANCELLED -> CodePipelineStatus.CANCELLED
    CoreCodePipelineStatus.SKIPPED -> CodePipelineStatus.SKIPPED
    CoreCodePipelineStatus.NEUTRAL -> CodePipelineStatus.NEUTRAL
}

fun CodePipelineStatus.toCore(): CoreCodePipelineStatus = when (this) {
    CodePipelineStatus.QUEUED -> CoreCodePipelineStatus.QUEUED
    CodePipelineStatus.RUNNING -> CoreCodePipelineStatus.RUNNING
    CodePipelineStatus.SUCCEEDED -> CoreCodePipelineStatus.SUCCEEDED
    CodePipelineStatus.FAILED -> CoreCodePipelineStatus.FAILED
    CodePipelineStatus.CANCELLED -> CoreCodePipelineStatus.CANCELLED
    CodePipelineStatus.SKIPPED -> CoreCodePipelineStatus.SKIPPED
    CodePipelineStatus.NEUTRAL -> CoreCodePipelineStatus.NEUTRAL
}

fun CodeRunFilter.toCore() = CoreCodeRunFilter(
    reference = reference?.toCore(),
    status = status?.toCore(),
    requestedBy = requestedBy?.toCore(),
    commitSha = commitSha,
)

fun CodeRunStatusFilter.toCore(): CoreCodeRunStatusFilter = when (this) {
    CodeRunStatusFilter.FAILED -> CoreCodeRunStatusFilter.FAILED
    CodeRunStatusFilter.IN_PROGRESS -> CoreCodeRunStatusFilter.IN_PROGRESS
}

fun CoreCodeWorkflow.toModel() = CodeWorkflow(
    id = id,
    name = name,
    path = path,
    inputs = inputs.map { it.toModel() },
    webUrl = webUrl,
    acceptsVariables = acceptsVariables,
)

fun CodeWorkflow.toCore() = CoreCodeWorkflow(
    id = id,
    name = name,
    path = path,
    inputs = inputs.map { it.toCore() },
    webUrl = webUrl,
    acceptsVariables = acceptsVariables,
)

fun CoreCodeWorkflowInput.toModel() = CodeWorkflowInput(
    name = name,
    summary = summary,
    kind = kind.toModel(),
    defaultValue = defaultValue,
    options = options,
    isRequired = isRequired,
)

fun CodeWorkflowInput.toCore() = CoreCodeWorkflowInput(
    name = name,
    summary = summary,
    kind = kind.toCore(),
    defaultValue = defaultValue,
    options = options,
    isRequired = isRequired,
)

fun CoreCodeWorkflowInputKind.toModel(): CodeWorkflowInputKind = when (this) {
    CoreCodeWorkflowInputKind.TEXT -> CodeWorkflowInputKind.TEXT
    CoreCodeWorkflowInputKind.CHOICE -> CodeWorkflowInputKind.CHOICE
    CoreCodeWorkflowInputKind.BOOLEAN -> CodeWorkflowInputKind.BOOLEAN
    CoreCodeWorkflowInputKind.NUMBER -> CodeWorkflowInputKind.NUMBER
}

fun CodeWorkflowInputKind.toCore(): CoreCodeWorkflowInputKind = when (this) {
    CodeWorkflowInputKind.TEXT -> CoreCodeWorkflowInputKind.TEXT
    CodeWorkflowInputKind.CHOICE -> CoreCodeWorkflowInputKind.CHOICE
    CodeWorkflowInputKind.BOOLEAN -> CoreCodeWorkflowInputKind.BOOLEAN
    CodeWorkflowInputKind.NUMBER -> CoreCodeWorkflowInputKind.NUMBER
}

fun CoreCodePendingDeployment.toModel() = CodePendingDeployment(environmentId, environmentName, viewerCanApprove)

fun CodeDeploymentDecision.toCore(): CoreCodeDeploymentDecision = when (this) {
    CodeDeploymentDecision.APPROVED -> CoreCodeDeploymentDecision.APPROVED
    CodeDeploymentDecision.REJECTED -> CoreCodeDeploymentDecision.REJECTED
}

fun CoreCodeDeploymentApprovalStatus.toModel() =
    CodeDeploymentApprovalStatus(rawStatus, pendingApprovals.toInt(), isBlocked, awaitsApproval)

fun CodeDeploymentApprovalRequest.toCore() =
    CoreCodeDeploymentApprovalRequest(decision.toCore(), deploymentId, jobId, runId, comment)

fun CoreCodeDeploymentApprovalOutcome.toModel(): CodeDeploymentApprovalOutcome = when (this) {
    CoreCodeDeploymentApprovalOutcome.DECIDED -> CodeDeploymentApprovalOutcome.DECIDED
    CoreCodeDeploymentApprovalOutcome.ALREADY_DECIDED -> CodeDeploymentApprovalOutcome.ALREADY_DECIDED
    CoreCodeDeploymentApprovalOutcome.MANUAL_JOB_ONLY -> CodeDeploymentApprovalOutcome.MANUAL_JOB_ONLY
    CoreCodeDeploymentApprovalOutcome.APPROVED_JOB_NOT_STARTED -> CodeDeploymentApprovalOutcome.APPROVED_JOB_NOT_STARTED
}

fun CoreCodeRunJob.toModel() = CodeRunJob(job.toModel(), state.toModel())

fun CoreCodeRunStage.toModel() = CodeRunStage(name, jobs.map { it.toModel() }, state.toModel())

fun CoreCodeRunJobCount.toModel(): CodeRunJobCount = when (this) {
    is CoreCodeRunJobCount.Failed -> CodeRunJobCount.Failed(failed.toInt(), total.toInt())
    is CoreCodeRunJobCount.Finished -> CodeRunJobCount.Finished(finished.toInt(), total.toInt())
    is CoreCodeRunJobCount.Total -> CodeRunJobCount.Total(total.toInt())
}

fun CoreCodeRunOverview.toModel() = CodeRunOverview(stages.map { it.toModel() }, jobCount?.toModel(), notRunStages)
