package one.zerosixteen.stackconnect.core.push

import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsDeploymentReviewSource
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.model.CodeDeploymentDecision
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostConnections
import one.zerosixteen.stackconnect.core.push.approval.ApprovalOutcome
import one.zerosixteen.stackconnect.core.push.approval.ApprovalPerformer
import one.zerosixteen.stackconnect.core.push.approval.ApprovalRequest
import one.zerosixteen.stackconnect.core.push.approval.DeploymentApproval
import one.zerosixteen.stackconnect.core.push.approval.PermissionMessage
import one.zerosixteen.stackconnect.core.push.messages.PushInbox
import one.zerosixteen.stackconnect.core.resources.resolve
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val TRAILHEAD = "github:northwind-labs/trailhead-ios"

class ApprovalTest {
    private val request = ApprovalRequest(
        GITHUB,
        TRAILHEAD,
        AnalyticsDeploymentReviewSource.NOTIFICATION,
        tag = "demo-approval",
        runId = "810001-run-live",
        environment = "production",
    )

    private suspend fun PushDemo.waiting() = koin
        .get<CodeHostConnections>()
        .codeHost(GITHUB)
        .getOrThrow()
        .deployments
        .pending(repository(GITHUB, "northwind-labs/trailhead-ios"), "810001-run-live")
        .getOrThrow()

    @Test
    fun approvingReachesTheHostOnce() = pushTest {
        assertEquals(1, waiting().size)
        val approval = koin.get<DeploymentApproval>()
        assertEquals(ApprovalOutcome.DECIDED, approval.decide(request, CodeDeploymentDecision.APPROVED))
        assertTrue(waiting().isEmpty())
        assertEquals(ApprovalOutcome.ALREADY_DECIDED, approval.decide(request, CodeDeploymentDecision.APPROVED))
        assertEquals(2, events.size)
    }

    @Test
    fun anAccountThatIsGoneCannotApprove() = pushTest {
        val outcome = koin.get<DeploymentApproval>().decide(request.copy(accountId = "gone"), CodeDeploymentDecision.REJECTED)
        assertEquals(ApprovalOutcome.UNAVAILABLE, outcome)
        assertEquals(1, waiting().size)
    }

    @Test
    fun withoutAConnectionItCanBeTriedAgain() = pushTest {
        connectivity.isOnline.value = false
        assertEquals(ApprovalOutcome.UNREACHABLE, koin.get<DeploymentApproval>().decide(request, CodeDeploymentDecision.APPROVED))
    }

    @Test
    fun theAnswerTakesThePlaceOfTheAlert() = pushTest {
        messages.of("approval").forEach { koin.get<PushInbox>().receive(it) }
        koin.get<ApprovalPerformer>().perform(notifier.shown.single().approval!!, CodeDeploymentDecision.APPROVED)
        val answer = notifier.shown.last()
        assertEquals("demo-approval", answer.tag)
        assertEquals(null, answer.approval)
        assertTrue(waiting().isEmpty())
    }

    @Test
    fun theRequestToAnAdminNamesTheRepositoryAndNoAccount() = pushTest {
        val message = PermissionMessage(PermissionMessage.Permission.APPROVE_DEPLOYMENTS, TRAILHEAD, "production")
        val text = message.text("https://example.com/app")
        assertTrue(listOf("northwind-labs", "trailhead-ios", "production", "https://example.com/app").all { it in text }, text)
        assertTrue(GITHUB !in text && "%" !in text)
        assertTrue("northwind-labs/trailhead-ios" in message.subject.resolve())
    }

    @Test
    fun eachHostAndPermissionAsksForSomethingElse() = pushTest {
        val hosts = listOf("github", "gitlab", "azureDevOps")
        val needs = hosts.flatMap { host ->
            PermissionMessage.Permission.entries.map { permission ->
                val message = PermissionMessage(permission, "$host:northwind-labs/mobile/trailhead")
                assertEquals(setOf(host.analytics, permission.raw.analytics), message.details.values.toSet())
                message.text("").split("\n\n")[2]
            }
        }
        assertEquals(needs.size, needs.toSet().size)
    }
}
