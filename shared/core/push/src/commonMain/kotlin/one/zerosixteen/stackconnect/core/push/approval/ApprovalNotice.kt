package one.zerosixteen.stackconnect.core.push.approval

import one.zerosixteen.stackconnect.core.deliveries.repositoryId
import one.zerosixteen.stackconnect.core.model.CodeDeploymentDecision
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.navigation.DeepLink
import one.zerosixteen.stackconnect.core.push.notify.PushChannel
import one.zerosixteen.stackconnect.core.push.notify.PushNotification
import one.zerosixteen.stackconnect.core.push.notify.channel
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.azure_devops_couldnt_be_reached_open_the
import one.zerosixteen.stackconnect.core.resources.azure_devops_doesnt_let_you_approve_a
import one.zerosixteen.stackconnect.core.resources.deploy_waiting_for_approval
import one.zerosixteen.stackconnect.core.resources.deployment_approved
import one.zerosixteen.stackconnect.core.resources.deployment_not_approved
import one.zerosixteen.stackconnect.core.resources.deployment_not_rejected
import one.zerosixteen.stackconnect.core.resources.github_couldnt_be_reached_open_the_run
import one.zerosixteen.stackconnect.core.resources.gitlab_couldnt_be_reached_open_the
import one.zerosixteen.stackconnect.core.resources.gitlab_doesnt_let_you_approve_your_own
import one.zerosixteen.stackconnect.core.resources.the_azure_devops_account_of_this
import one.zerosixteen.stackconnect.core.resources.the_deployment_was_approved_but_its_job
import one.zerosixteen.stackconnect.core.resources.the_github_account_of_this_repository
import one.zerosixteen.stackconnect.core.resources.the_gitlab_account_of_this_repository
import one.zerosixteen.stackconnect.core.resources.this_deployment_is_waiting_for_someone
import one.zerosixteen.stackconnect.core.resources.this_deployment_was_already_reviewed_or
import one.zerosixteen.stackconnect.core.resources.widget_approving
import one.zerosixteen.stackconnect.core.resources.widget_rejecting
import one.zerosixteen.stackconnect.core.resources.your_azure_devops_account_cant_approve
import one.zerosixteen.stackconnect.core.resources.your_github_account_cant_review_this
import one.zerosixteen.stackconnect.core.resources.your_gitlab_account_cant_approve_this
import org.jetbrains.compose.resources.StringResource

/** Says why an "Approve" or "Reject" did not go through: it ran without a screen. `null` when it did. */
internal fun ApprovalRequest.notice(outcome: ApprovalOutcome, decision: CodeDeploymentDecision): PushNotification? {
    val body = outcome.text(host) ?: return null
    val title = when {
        outcome == ApprovalOutcome.JOB_NOT_STARTED -> Res.string.deployment_approved
        decision == CodeDeploymentDecision.APPROVED -> Res.string.deployment_not_approved
        else -> Res.string.deployment_not_rejected
    }
    return PushNotification(
        tag = "review.$tag",
        channel = PushChannel.DEPLOYMENT_APPROVAL,
        title = UiText.of(title),
        lines = listOf(UiText.of(body)),
        subText = repositoryId.substringAfter(':'),
        group = repositoryId,
        link = link(),
        permissionRequest = PermissionMessage(PermissionMessage.Permission.APPROVE_DEPLOYMENTS, repositoryId, environment)
            .takeIf { outcome == ApprovalOutcome.NOT_ALLOWED },
    )
}

/** In the place of the alert while the answer is on its way. */
internal fun ApprovalRequest.progressNotice(decision: CodeDeploymentDecision) = PushNotification(
    tag = tag,
    channel = PushChannel.DEPLOYMENT_APPROVAL,
    title = UiText.of(Res.string.deploy_waiting_for_approval),
    lines = listOf(
        UiText.of(if (decision == CodeDeploymentDecision.APPROVED) Res.string.widget_approving else Res.string.widget_rejecting),
    ),
    subText = repositoryId.substringAfter(':'),
    group = repositoryId,
    link = link(),
    isSilent = true,
)

/** An alert of GitLab names no pipeline, one of Azure DevOps not always: their repository opens. */
private fun ApprovalRequest.link(): String {
    val run = runId?.takeIf { deploymentId == null }
    val link = if (run == null) DeepLink.Repository(accountId, repositoryId) else DeepLink.PipelineRun(accountId, repositoryId, run)
    return link.url
}

private fun ApprovalOutcome.text(host: CodeHostKind): StringResource? = when (this) {
    ApprovalOutcome.DECIDED -> null

    ApprovalOutcome.NOT_ALLOWED -> host.pick(
        Res.string.your_github_account_cant_review_this,
        Res.string.your_gitlab_account_cant_approve_this,
        Res.string.your_azure_devops_account_cant_approve,
    )

    ApprovalOutcome.ALREADY_DECIDED -> Res.string.this_deployment_was_already_reviewed_or

    ApprovalOutcome.UNREACHABLE -> host.pick(
        Res.string.github_couldnt_be_reached_open_the_run,
        Res.string.gitlab_couldnt_be_reached_open_the,
        Res.string.azure_devops_couldnt_be_reached_open_the,
    )

    ApprovalOutcome.UNAVAILABLE -> host.pick(
        Res.string.the_github_account_of_this_repository,
        Res.string.the_gitlab_account_of_this_repository,
        Res.string.the_azure_devops_account_of_this,
    )

    ApprovalOutcome.MANUAL_JOB_ONLY -> Res.string.this_deployment_is_waiting_for_someone

    ApprovalOutcome.OWN_DEPLOYMENT -> host.pick(
        Res.string.your_github_account_cant_review_this,
        Res.string.gitlab_doesnt_let_you_approve_your_own,
        Res.string.azure_devops_doesnt_let_you_approve_a,
    )

    ApprovalOutcome.JOB_NOT_STARTED -> Res.string.the_deployment_was_approved_but_its_job
}

private fun CodeHostKind.pick(gitHub: StringResource, gitLab: StringResource, azure: StringResource): StringResource = when (this) {
    CodeHostKind.GITLAB -> gitLab
    CodeHostKind.AZURE_DEV_OPS -> azure
    CodeHostKind.GITHUB, CodeHostKind.UNKNOWN -> gitHub
}
