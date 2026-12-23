package one.zerosixteen.stackconnect.core.push.messages

import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.a_build_failed_processing
import one.zerosixteen.stackconnect.core.resources.a_build_finished_processing
import one.zerosixteen.stackconnect.core.resources.an_app_version_is_now
import one.zerosixteen.stackconnect.core.resources.and_others_starred_it
import one.zerosixteen.stackconnect.core.resources.android_push_on_hold_text
import one.zerosixteen.stackconnect.core.resources.android_push_renewal_failed_text
import one.zerosixteen.stackconnect.core.resources.app_store_connect
import one.zerosixteen.stackconnect.core.resources.approved
import one.zerosixteen.stackconnect.core.resources.asked_you_to_review
import one.zerosixteen.stackconnect.core.resources.billing_problem_6562
import one.zerosixteen.stackconnect.core.resources.by
import one.zerosixteen.stackconnect.core.resources.changes_requested
import one.zerosixteen.stackconnect.core.resources.check_failed_on
import one.zerosixteen.stackconnect.core.resources.ci_failed_on
import one.zerosixteen.stackconnect.core.resources.deploy_waiting_for_approval
import one.zerosixteen.stackconnect.core.resources.deployed_to
import one.zerosixteen.stackconnect.core.resources.deployment_to_canceled
import one.zerosixteen.stackconnect.core.resources.deployment_to_failed
import one.zerosixteen.stackconnect.core.resources.failed
import one.zerosixteen.stackconnect.core.resources.failed_on
import one.zerosixteen.stackconnect.core.resources.google_play
import one.zerosixteen.stackconnect.core.resources.is_waiting_for_approval
import one.zerosixteen.stackconnect.core.resources.merged
import one.zerosixteen.stackconnect.core.resources.new_comment_on
import one.zerosixteen.stackconnect.core.resources.new_purchase
import one.zerosixteen.stackconnect.core.resources.new_star
import one.zerosixteen.stackconnect.core.resources.new_stars_d5ad
import one.zerosixteen.stackconnect.core.resources.new_subscription_8c8a
import one.zerosixteen.stackconnect.core.resources.new_testflight_crash_report
import one.zerosixteen.stackconnect.core.resources.new_testflight_feedback
import one.zerosixteen.stackconnect.core.resources.pr_approved
import one.zerosixteen.stackconnect.core.resources.pr_merged
import one.zerosixteen.stackconnect.core.resources.refund_3585
import one.zerosixteen.stackconnect.core.resources.release_published
import one.zerosixteen.stackconnect.core.resources.requested_changes_on
import one.zerosixteen.stackconnect.core.resources.review_requested
import one.zerosixteen.stackconnect.core.resources.security_alert
import one.zerosixteen.stackconnect.core.resources.stackconnect_push_renewal_failed
import one.zerosixteen.stackconnect.core.resources.starred_it
import one.zerosixteen.stackconnect.core.resources.subscription_canceled
import one.zerosixteen.stackconnect.core.resources.subscription_renewed
import one.zerosixteen.stackconnect.core.resources.test_alert_app_store_connect_alerts_are
import one.zerosixteen.stackconnect.core.resources.test_notification_from_the_app_store
import one.zerosixteen.stackconnect.core.resources.testflight_review_b873
import one.zerosixteen.stackconnect.core.resources.your_stackconnect_push_subscription
import org.jetbrains.compose.resources.StringResource

/** The words of each text key of the push service. */
internal object AlertWording {
    private class Words(val resource: StringResource, vararg val args: String)

    /** `null` for a key only a newer version of the app knows. */
    fun text(text: PushText): UiText? {
        if (text.key == ENGLISH) return text.args["text"]?.takeIf { it.isNotEmpty() }?.let(UiText::Plain)
        composed(text)?.let { return it }
        val words = all[text.key] ?: return null
        return UiText.Resource(words.resource, words.args.map { text.args[it].orEmpty() })
    }

    /** What people wrote, and the raw states of a store in words. */
    private fun composed(text: PushText): UiText? = when (text.key) {
        "pr_comment_body" -> UiText.Plain("${text.args["person"].orEmpty()}: ${text.args["comment"].orEmpty()}")
        "security_alert_body" -> UiText.Plain(text.args["summary"].orEmpty())
        "app_version_status_body" -> UiText.of(Res.string.an_app_version_is_now, StoreStates.version(text.args["state"].orEmpty()))
        "testflight_review_body" -> UiText.of(Res.string.testflight_review_b873, StoreStates.testFlight(text.args["state"].orEmpty()))
        else -> null
    }

    /** Already worded by the push service, in English. */
    private const val ENGLISH = "text"

    private val all: Map<String, Words> = mapOf(
        "review_requested_title" to Words(Res.string.review_requested),
        "pr_approved_title" to Words(Res.string.pr_approved),
        "changes_requested_title" to Words(Res.string.changes_requested),
        "pr_merged_title" to Words(Res.string.pr_merged),
        "pr_comment_title" to Words(Res.string.new_comment_on, "number"),
        "pr_check_failed_title" to Words(Res.string.check_failed_on, "number"),
        "ci_failed_title" to Words(Res.string.ci_failed_on, "branch"),
        "deployment_succeeded_title" to Words(Res.string.deployed_to, "environment"),
        "deployment_failed_title" to Words(Res.string.deployment_to_failed, "environment"),
        "deployment_canceled_title" to Words(Res.string.deployment_to_canceled, "environment"),
        "deployment_approval_title" to Words(Res.string.deploy_waiting_for_approval),
        "release_title" to Words(Res.string.release_published, "tag"),
        "security_alert_title" to Words(Res.string.security_alert, "severity"),
        "star_title" to Words(Res.string.new_star),
        "stars_title" to Words(Res.string.new_stars_d5ad, "count"),
        "app_store_connect_title" to Words(Res.string.app_store_connect),
        "google_play_title" to Words(Res.string.google_play),
        "push_renewal_failed_title" to Words(Res.string.stackconnect_push_renewal_failed),
        "push_on_hold_title" to Words(Res.string.your_stackconnect_push_subscription),
        "review_requested_body" to Words(Res.string.asked_you_to_review, "person", "number", "title"),
        "pr_approved_body" to Words(Res.string.approved, "person", "number", "title"),
        "changes_requested_body" to Words(Res.string.requested_changes_on, "person", "number", "title"),
        "pr_merged_body" to Words(Res.string.merged, "person", "number", "title"),
        "pr_check_failed_body" to Words(Res.string.failed_on, "workflow", "branch"),
        "ci_failed_body" to Words(Res.string.failed, "workflow", "runNumber"),
        "by_person_body" to Words(Res.string.by, "what", "person"),
        "deployment_approval_body" to Words(Res.string.is_waiting_for_approval, "what", "where"),
        "star_body" to Words(Res.string.starred_it, "person", "total"),
        "stars_body" to Words(Res.string.and_others_starred_it, "person", "total"),
        "build_processed_body" to Words(Res.string.a_build_finished_processing),
        "build_failed_body" to Words(Res.string.a_build_failed_processing),
        "testflight_feedback_body" to Words(Res.string.new_testflight_feedback),
        "testflight_crash_body" to Words(Res.string.new_testflight_crash_report),
        "app_store_connect_test_body" to Words(Res.string.test_alert_app_store_connect_alerts_are),
        "revenue_subscription_body" to Words(Res.string.new_subscription_8c8a, "what"),
        "revenue_purchase_body" to Words(Res.string.new_purchase, "what"),
        "revenue_renewal_body" to Words(Res.string.subscription_renewed, "what"),
        "revenue_refund_body" to Words(Res.string.refund_3585, "what"),
        "revenue_cancellation_body" to Words(Res.string.subscription_canceled, "what"),
        "revenue_billing_problem_body" to Words(Res.string.billing_problem_6562, "what"),
        "revenue_test_body" to Words(Res.string.test_notification_from_the_app_store),
        "push_renewal_failed_body" to Words(Res.string.android_push_renewal_failed_text),
        "push_on_hold_body" to Words(Res.string.android_push_on_hold_text),
    )

    /** Every key this version has words for. */
    val keys: Set<String> get() = all.keys + setOf(
        "pr_comment_body",
        "security_alert_body",
        "app_version_status_body",
        "testflight_review_body",
        ENGLISH,
    )
}
