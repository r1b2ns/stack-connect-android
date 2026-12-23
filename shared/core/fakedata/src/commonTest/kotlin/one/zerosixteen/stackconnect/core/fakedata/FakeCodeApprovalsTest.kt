package one.zerosixteen.stackconnect.core.fakedata

import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.AppError.Refused.Reason
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.model.CodeDeploymentApprovalOutcome
import one.zerosixteen.stackconnect.core.model.CodeDeploymentApprovalRequest
import one.zerosixteen.stackconnect.core.model.CodeDeploymentDecision
import one.zerosixteen.stackconnect.core.model.CodeHostCredentials
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeMergeMethod
import one.zerosixteen.stackconnect.core.model.CodeMergeOptions
import one.zerosixteen.stackconnect.core.model.CodePipelineJobHold
import one.zerosixteen.stackconnect.core.model.CodeProjectWebhookCleanup
import one.zerosixteen.stackconnect.core.model.CodePullRequestState
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeWebhookConfig
import one.zerosixteen.stackconnect.core.model.codeHost
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.model.isLive
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostConnection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What the hosts answer to changes that take more than one step. */
class FakeCodeApprovalsTest {
    private val demo = FakeConnections()

    private fun open(host: CodeHostKind) =
        demo.factory.codeHost(CodeHostCredentials(host = host, token = "typed in the demo", organization = "northwind"))

    private suspend fun CodeHostConnection.repository(name: String): CodeRepository = repositories.list().value.first { it.fullPath.endsWith(name) }

    private val Outcome<*>.reason: Reason? get() = (errorOrNull() as? AppError.Refused)?.reason

    @Test
    fun aMergeCanTakeAWhileOrWaitInAQueue() = runTest {
        val gitLab = open(CodeHostKind.GITLAB)
        val android = gitLab.repository("trailhead-android")
        val slow = gitLab.pullRequests.detail(android, 41).value
        val options = CodeMergeOptions(CodeMergeMethod.MERGE, expectedHeadSha = slow.headSha)
        assertEquals(Reason.MERGE_STILL_PROCESSING, gitLab.pullRequests.merge(android, slow, options).reason)
        assertEquals(
            CodePullRequestState.MERGED,
            gitLab.pullRequests
                .detail(android, 41)
                .value.state,
        )

        val gitHub = open(CodeHostKind.GITHUB)
        val ios = gitHub.repository("trailhead-ios")
        val queued = gitHub.pullRequests.detail(ios, 43).value
        assertEquals(Reason.MERGE_QUEUED, gitHub.pullRequests.merge(ios, queued, CodeMergeOptions(CodeMergeMethod.REBASE)).reason)
        assertEquals(
            CodePullRequestState.OPEN,
            gitHub.pullRequests
                .detail(ios, 43)
                .value.state,
        )
    }

    @Test
    fun gitLabHoldsAJobUntilItIsApproved() = runTest {
        val connection = open(CodeHostKind.GITLAB)
        val repository = connection.repository("trailhead-android")
        val run = assertNotNull(connection.pipelines.run(repository, "42001-run-internal").value)
        val held = connection.pipelines
            .jobs(repository, run)
            .value
            .filter { it.hold == CodePipelineJobHold.MANUAL_APPROVAL }
        val (production, testers) = held
        val deployments = connection.deployments

        val deployment = assertNotNull(deployments.blockedDeployment(repository, run.id, production.id).value)
        assertEquals(1 to true, deployments.approvalStatus(repository, deployment).value.let { it.pendingApprovals to it.awaitsApproval })
        assertNull(deployments.blockedDeployment(repository, run.id, testers.id).value, "It only waits to be started")
        assertEquals(Reason.REJECTED, deployments.playJob(repository, production.id).reason)

        val approval = CodeDeploymentApprovalRequest(CodeDeploymentDecision.APPROVED, deployment, production.id)
        assertEquals(CodeDeploymentApprovalOutcome.DECIDED, deployments.decide(repository, approval).value)
        assertEquals(CodeDeploymentApprovalOutcome.ALREADY_DECIDED, deployments.decide(repository, approval).value)
        deployments.playJob(repository, testers.id).value
        assertTrue(assertNotNull(connection.pipelines.run(repository, run.id).value).isLive)
    }

    @Test
    fun azureHasApprovalsAndWebhooksOfAProject() = runTest {
        val connection = open(CodeHostKind.AZURE_DEV_OPS)
        val repository = connection.repository("Trailhead")
        val approve = suspend { connection.deployments.decidePipelineApproval("p", "approval-1", CodeDeploymentDecision.APPROVED, "") }
        approve().value
        assertEquals(Reason.REJECTED, approve().reason)

        val project = connection.webhooks
            .target(repository)
            .value.projectId
        assertTrue(connection.webhooks.canDeleteForProject(project).value)
        val config = CodeWebhookConfig("https://relay.fakedata.example/1", "fictional", listOf("a"))
        connection.webhooks.ensureForProject(project, config).value
        val cleanup = CodeProjectWebhookCleanup(previousUrls = listOf(config.url))
        assertEquals(0, connection.webhooks.removeStaleForProject(project, cleanup.copy(keeping = listOf(config.url))).value)
        assertEquals(1, connection.webhooks.removeStaleForProject(project, cleanup).value)
    }
}
