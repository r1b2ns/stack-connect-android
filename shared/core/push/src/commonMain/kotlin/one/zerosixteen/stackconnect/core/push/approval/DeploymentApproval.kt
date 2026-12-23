package one.zerosixteen.stackconnect.core.push.approval

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.AppError.Refused.Reason
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.database.CodeRepositoryDao
import one.zerosixteen.stackconnect.core.database.CodeRepositoryEntity
import one.zerosixteen.stackconnect.core.database.toModel
import one.zerosixteen.stackconnect.core.deliveries.repositoryId
import one.zerosixteen.stackconnect.core.model.CodeDeploymentApprovalOutcome
import one.zerosixteen.stackconnect.core.model.CodeDeploymentApprovalRequest
import one.zerosixteen.stackconnect.core.model.CodeDeploymentDecision
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeRepositoryVisibility
import one.zerosixteen.stackconnect.core.model.codeHost
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostConnections
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostDeployments
import one.zerosixteen.stackconnect.core.push.hooks.CodePush
import one.zerosixteen.stackconnect.core.push.hooks.comparableRepositoryId
import one.zerosixteen.stackconnect.core.push.trackReview

enum class ApprovalOutcome(val category: AnalyticsErrorCategory?) {
    DECIDED(null),
    NOT_ALLOWED(AnalyticsErrorCategory.FORBIDDEN),

    /** Nobody waits any more, or someone was faster. */
    ALREADY_DECIDED(AnalyticsErrorCategory.DUPLICATE),
    UNREACHABLE(AnalyticsErrorCategory.NETWORK),

    /** The account, its token or the repository is not in the app any more. */
    UNAVAILABLE(AnalyticsErrorCategory.INVALID_CREDENTIALS),

    /** GitLab: it waits for its manual job only. Nothing was approved. */
    MANUAL_JOB_ONLY(AnalyticsErrorCategory.VALIDATION),
    OWN_DEPLOYMENT(AnalyticsErrorCategory.FORBIDDEN),

    /** GitLab: approved, and its job did not start. */
    JOB_NOT_STARTED(AnalyticsErrorCategory.SERVER),
}

/** "Approve" and "Reject" of a notification, sent with the user's own token. */
class DeploymentApproval(
    private val connections: CodeHostConnections,
    private val repositories: CodeRepositoryDao,
    private val push: CodePush,
    private val analytics: AnalyticsTracker,
) {
    private val log = StackLog.tag("PushAlerts")

    suspend fun decide(request: ApprovalRequest, decision: CodeDeploymentDecision): ApprovalOutcome {
        val outcome = try {
            send(request, decision)
        } catch (error: AppError) {
            log.w { "Deployment review failed: ${error::class.simpleName}" }
            outcomeOf(error)
        }
        log.i { "Deployment ${decision.name.lowercase()}: ${outcome.name}" }
        analytics.trackReview(decision, request.source, outcome.category)
        return outcome
    }

    private suspend fun send(request: ApprovalRequest, decision: CodeDeploymentDecision): ApprovalOutcome {
        if (request.host == CodeHostKind.UNKNOWN) return ApprovalOutcome.UNAVAILABLE
        val connection = connections.codeHost(request.accountId).getOrThrow()
        if (connection.host != request.host) return ApprovalOutcome.UNAVAILABLE
        return when (request.host) {
            CodeHostKind.GITLAB -> onGitLab(connection.deployments, request, decision)
            CodeHostKind.AZURE_DEV_OPS -> onAzure(connection.deployments, request, decision)
            else -> onGitHub(connection.deployments, request, decision)
        }
    }

    /** The environment of the message, or every one that waits, of those the user may review. */
    private suspend fun onGitHub(
        deployments: CodeHostDeployments,
        request: ApprovalRequest,
        decision: CodeDeploymentDecision,
    ): ApprovalOutcome {
        val runId = request.runId ?: return ApprovalOutcome.UNAVAILABLE
        val repository = repository(request)
        val waiting = deployments
            .pending(repository, runId)
            .getOrThrow()
            .filter { request.environment == null || it.environmentName.equals(request.environment, ignoreCase = true) }
        val allowed = waiting.filter { it.viewerCanApprove }.map { it.environmentId }
        if (allowed.isEmpty()) return if (waiting.isEmpty()) ApprovalOutcome.ALREADY_DECIDED else ApprovalOutcome.NOT_ALLOWED
        deployments.review(repository, runId, allowed, decision, comment = "").getOrThrow()
        return ApprovalOutcome.DECIDED
    }

    private suspend fun onGitLab(
        deployments: CodeHostDeployments,
        request: ApprovalRequest,
        decision: CodeDeploymentDecision,
    ): ApprovalOutcome {
        val repository = repository(request).let { known -> request.projectId?.let { known.copy(externalId = it) } ?: known }
        val answer = CodeDeploymentApprovalRequest(decision, request.deploymentId, request.jobId, request.runId)
        return when (deployments.decide(repository, answer).getOrThrow()) {
            CodeDeploymentApprovalOutcome.DECIDED -> ApprovalOutcome.DECIDED
            CodeDeploymentApprovalOutcome.ALREADY_DECIDED -> ApprovalOutcome.ALREADY_DECIDED
            CodeDeploymentApprovalOutcome.MANUAL_JOB_ONLY -> ApprovalOutcome.MANUAL_JOB_ONLY
            CodeDeploymentApprovalOutcome.APPROVED_JOB_NOT_STARTED -> ApprovalOutcome.JOB_NOT_STARTED
        }
    }

    private suspend fun onAzure(
        deployments: CodeHostDeployments,
        request: ApprovalRequest,
        decision: CodeDeploymentDecision,
    ): ApprovalOutcome {
        val approvalId = request.approvalId ?: return ApprovalOutcome.UNAVAILABLE
        val projectId = request.projectId ?: followedProject(request) ?: return ApprovalOutcome.UNAVAILABLE
        deployments.decidePipelineApproval(projectId, approvalId, decision, comment = "").getOrThrow()
        return ApprovalOutcome.DECIDED
    }

    /** A live run does not name the project: the one kept with the webhook, or the name in `org/project/repository`. */
    private suspend fun followedProject(request: ApprovalRequest): String? {
        val id = comparableRepositoryId(request.repositoryId)
        val followed = push.subscriptions
            .first()
            .find { it.accountId == request.accountId && comparableRepositoryId(it.repositoryId) == id }
        return followed?.externalProjectId?.takeIf { it.isNotEmpty() }
            ?: request.repositoryId
                .substringAfter(':')
                .split('/')
                .takeIf { it.size == PARTS_OF_AZURE_PATH }
                ?.get(1)
    }

    private suspend fun repository(request: ApprovalRequest): CodeRepository {
        val id = comparableRepositoryId(request.repositoryId)
        val path = request.repositoryId.substringAfter(':')
        return repositories
            .observe(request.accountId)
            .first()
            .map(CodeRepositoryEntity::toModel)
            .find { comparableRepositoryId(it.id) == id }
            ?: CodeRepository(
                host = request.host,
                externalId = "",
                fullPath = path,
                name = path.substringAfterLast('/'),
                visibility = CodeRepositoryVisibility.PRIVATE,
            )
    }

    private companion object {
        const val PARTS_OF_AZURE_PATH = 3

        fun outcomeOf(error: AppError): ApprovalOutcome = when (error) {
            is AppError.Refused -> when (error.reason) {
                Reason.MISSING_CREDENTIALS, Reason.HOST_NOT_AVAILABLE, Reason.FEATURE_OFF -> ApprovalOutcome.UNAVAILABLE
                Reason.SELF_APPROVAL_NOT_ALLOWED -> ApprovalOutcome.OWN_DEPLOYMENT
                Reason.REJECTED -> ApprovalOutcome.ALREADY_DECIDED
                else -> ApprovalOutcome.NOT_ALLOWED
            }

            is AppError.Unauthorized, is AppError.Forbidden, is AppError.NotFound -> ApprovalOutcome.NOT_ALLOWED

            // Credentials that cannot be read before the first unlock included: the user can try again.
            else -> ApprovalOutcome.UNREACHABLE
        }
    }
}
