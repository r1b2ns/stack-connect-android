package one.zerosixteen.stackconnect.feature.push.common

import one.zerosixteen.stackconnect.core.model.PushAlertCategory
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.a_build_is_approved_or_rejected_for
import one.zerosixteen.stackconnect.core.resources.a_ci_run_of_your_pull_request_fails
import one.zerosixteen.stackconnect.core.resources.a_ci_run_on_the_default_branch_fails
import one.zerosixteen.stackconnect.core.resources.a_deployment_needs_a_reviewer_approve_or
import one.zerosixteen.stackconnect.core.resources.a_deployment_succeeds_or_fails
import one.zerosixteen.stackconnect.core.resources.a_new_release_is_published
import one.zerosixteen.stackconnect.core.resources.a_tester_sends_screenshot_feedback_or_a
import one.zerosixteen.stackconnect.core.resources.a_version_moves_through_app_review_gets
import one.zerosixteen.stackconnect.core.resources.an_uploaded_build_is_ready_or_failed
import one.zerosixteen.stackconnect.core.resources.app_version_status
import one.zerosixteen.stackconnect.core.resources.build_processing
import one.zerosixteen.stackconnect.core.resources.checks_failing_on_your_pull_requests
import one.zerosixteen.stackconnect.core.resources.ci_failing_on_the_default_branch
import one.zerosixteen.stackconnect.core.resources.comments_on_your_pull_requests
import one.zerosixteen.stackconnect.core.resources.dependabot_code_scanning_or_secret
import one.zerosixteen.stackconnect.core.resources.deploy_waiting_for_approval
import one.zerosixteen.stackconnect.core.resources.deployment_finished
import one.zerosixteen.stackconnect.core.resources.every_subscription_renewal_off_by
import one.zerosixteen.stackconnect.core.resources.new_stars
import one.zerosixteen.stackconnect.core.resources.purchases_new_subscriptions_refunds
import one.zerosixteen.stackconnect.core.resources.release_published_a1c1
import one.zerosixteen.stackconnect.core.resources.revenue
import one.zerosixteen.stackconnect.core.resources.review_requested
import one.zerosixteen.stackconnect.core.resources.reviews_on_your_pull_requests
import one.zerosixteen.stackconnect.core.resources.security_alerts
import one.zerosixteen.stackconnect.core.resources.someone_asks_you_to_review_a_pull
import one.zerosixteen.stackconnect.core.resources.someone_comments_on_your_pull_request
import one.zerosixteen.stackconnect.core.resources.someone_else_merges_your_pull_request
import one.zerosixteen.stackconnect.core.resources.subscription_renewals
import one.zerosixteen.stackconnect.core.resources.testflight_feedback
import one.zerosixteen.stackconnect.core.resources.testflight_review
import one.zerosixteen.stackconnect.core.resources.when_someone_stars_a_repository_you
import one.zerosixteen.stackconnect.core.resources.your_pull_request_is_approved_or_needs
import one.zerosixteen.stackconnect.core.resources.your_pull_request_merged
import org.jetbrains.compose.resources.StringResource

class CategoryText(val title: StringResource, val subtitle: StringResource)

/** `null` for a category without a switch in a list. */
val PushAlertCategory.text: CategoryText?
    get() = when (this) {
        PushAlertCategory.REVIEW_REQUESTED -> CategoryText(Res.string.review_requested, Res.string.someone_asks_you_to_review_a_pull)

        PushAlertCategory.PULL_REQUEST_REVIEW -> CategoryText(
            Res.string.reviews_on_your_pull_requests,
            Res.string.your_pull_request_is_approved_or_needs,
        )

        PushAlertCategory.PULL_REQUEST_MERGED -> CategoryText(
            Res.string.your_pull_request_merged,
            Res.string.someone_else_merges_your_pull_request,
        )

        PushAlertCategory.PULL_REQUEST_COMMENT -> CategoryText(
            Res.string.comments_on_your_pull_requests,
            Res.string.someone_comments_on_your_pull_request,
        )

        PushAlertCategory.PULL_REQUEST_CHECK_FAILED -> CategoryText(
            Res.string.checks_failing_on_your_pull_requests,
            Res.string.a_ci_run_of_your_pull_request_fails,
        )

        PushAlertCategory.CI_FAILED_ON_DEFAULT_BRANCH -> CategoryText(
            Res.string.ci_failing_on_the_default_branch,
            Res.string.a_ci_run_on_the_default_branch_fails,
        )

        PushAlertCategory.DEPLOYMENT -> CategoryText(Res.string.deployment_finished, Res.string.a_deployment_succeeds_or_fails)

        PushAlertCategory.DEPLOYMENT_APPROVAL -> CategoryText(
            Res.string.deploy_waiting_for_approval,
            Res.string.a_deployment_needs_a_reviewer_approve_or,
        )

        PushAlertCategory.RELEASE -> CategoryText(Res.string.release_published_a1c1, Res.string.a_new_release_is_published)

        PushAlertCategory.SECURITY_ALERT -> CategoryText(Res.string.security_alerts, Res.string.dependabot_code_scanning_or_secret)

        PushAlertCategory.STAR -> CategoryText(Res.string.new_stars, Res.string.when_someone_stars_a_repository_you)

        PushAlertCategory.APP_VERSION_STATUS -> CategoryText(
            Res.string.app_version_status,
            Res.string.a_version_moves_through_app_review_gets,
        )

        PushAlertCategory.BUILD_PROCESSING -> CategoryText(Res.string.build_processing, Res.string.an_uploaded_build_is_ready_or_failed)

        PushAlertCategory.TESTFLIGHT_REVIEW -> CategoryText(Res.string.testflight_review, Res.string.a_build_is_approved_or_rejected_for)

        PushAlertCategory.TESTFLIGHT_FEEDBACK -> CategoryText(
            Res.string.testflight_feedback,
            Res.string.a_tester_sends_screenshot_feedback_or_a,
        )

        PushAlertCategory.REVENUE -> CategoryText(Res.string.revenue, Res.string.purchases_new_subscriptions_refunds)

        PushAlertCategory.REVENUE_RENEWALS -> CategoryText(Res.string.subscription_renewals, Res.string.every_subscription_renewal_off_by)

        PushAlertCategory.BACKGROUND_SYNC -> null
    }
