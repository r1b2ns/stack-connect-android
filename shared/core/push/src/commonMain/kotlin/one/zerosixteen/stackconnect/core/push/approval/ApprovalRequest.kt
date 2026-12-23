package one.zerosixteen.stackconnect.core.push.approval

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsDeploymentReviewSource
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.push.messages.child
import one.zerosixteen.stackconnect.core.push.messages.text

/** A deployment that waits for a person, as a message names it. Ids only: it travels through the system. */
@Serializable
data class ApprovalRequest(
    val accountId: String,
    val repositoryId: String,
    val source: AnalyticsDeploymentReviewSource,
    /** The tag of its notification, or the key of its live run. */
    val tag: String,
    /** GitHub: the run. The others may not name it. */
    val runId: String? = null,
    val environment: String? = null,
    /** GitLab and Azure DevOps. */
    val projectId: String? = null,
    val deploymentId: String? = null,
    /** GitLab: the job to start once nothing is missing. */
    val jobId: String? = null,
    /** Azure DevOps. */
    val approvalId: String? = null,
) {
    val host: CodeHostKind get() = CodeHostKind.fromRaw(repositoryId.substringBefore(':'))

    companion object {
        /** From `sc` of an alert. `null` when it lacks what the host needs: then there are no buttons. */
        internal fun of(subject: JsonObject, tag: String): ApprovalRequest? {
            val approval = subject.child("approval") ?: return null
            val base = ApprovalRequest(
                accountId = subject.text("accountId") ?: return null,
                repositoryId = subject.text("repositoryId") ?: return null,
                source = AnalyticsDeploymentReviewSource.NOTIFICATION,
                tag = tag,
                runId = approval.text("runId"),
                environment = approval.text("environment"),
                projectId = approval.text("projectId"),
            )
            return when (base.host) {
                CodeHostKind.GITHUB -> {
                    base.takeIf { it.runId != null }
                }

                CodeHostKind.GITLAB -> {
                    base
                        .copy(deploymentId = approval.text("deploymentId"), jobId = approval.text("jobId"))
                        .takeIf { it.deploymentId != null && it.projectId != null }
                }

                // It names an environment only for a check of one: the stage stands for it otherwise.
                CodeHostKind.AZURE_DEV_OPS -> {
                    base
                        .copy(approvalId = approval.text("approvalId"), environment = base.environment ?: approval.text("stageName"))
                        .takeIf { it.approvalId != null && it.projectId != null }
                }

                CodeHostKind.UNKNOWN -> {
                    null
                }
            }
        }
    }
}
