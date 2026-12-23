package one.zerosixteen.stackconnect.core.push.approval

import kotlinx.coroutines.cancel
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsDeploymentReviewSource
import one.zerosixteen.stackconnect.core.model.CodeDeploymentDecision
import one.zerosixteen.stackconnect.core.push.live.LiveNotifications
import one.zerosixteen.stackconnect.core.push.notify.Notifier

/** Runs a button of a notification while the app does not show, and says in its place how it goes. */
class ApprovalPerformer(
    private val approval: DeploymentApproval,
    private val live: LiveNotifications,
    private val notifier: Notifier,
) {
    suspend fun perform(request: ApprovalRequest, decision: CodeDeploymentDecision) {
        val isLive = request.source == AnalyticsDeploymentReviewSource.LIVE_ACTIVITY
        if (isLive) live.onSubmitting(request.tag, decision) else notifier.show(request.progressNotice(decision))
        val outcome = approval.decide(request, decision)
        when {
            !isLive -> notifier.cancel(request.tag)

            // The push service tells what comes next.
            outcome.category != null -> live.onNotSubmitted(request.tag)
        }
        request.notice(outcome, decision)?.let { notifier.show(it) }
    }
}
