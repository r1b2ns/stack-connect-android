package one.zerosixteen.stackconnect.feature.push.flow

import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_push_alert_approved_body
import one.zerosixteen.stackconnect.core.resources.android_push_example_approval
import one.zerosixteen.stackconnect.core.resources.android_push_example_approval_body
import one.zerosixteen.stackconnect.core.resources.android_push_example_five_stars_text
import one.zerosixteen.stackconnect.core.resources.android_push_example_low_review_text
import one.zerosixteen.stackconnect.core.resources.android_push_example_play
import one.zerosixteen.stackconnect.core.resources.android_push_example_play_body
import one.zerosixteen.stackconnect.core.resources.android_push_intro_manager_body
import one.zerosixteen.stackconnect.core.resources.android_push_intro_support_body
import one.zerosixteen.stackconnect.core.resources.push_onb_alert_billing
import one.zerosixteen.stackconnect.core.resources.push_onb_alert_billing_body
import one.zerosixteen.stackconnect.core.resources.push_onb_alert_build_failed
import one.zerosixteen.stackconnect.core.resources.push_onb_alert_build_failed_body
import one.zerosixteen.stackconnect.core.resources.push_onb_alert_feedback
import one.zerosixteen.stackconnect.core.resources.push_onb_alert_five_stars
import one.zerosixteen.stackconnect.core.resources.push_onb_alert_refund
import one.zerosixteen.stackconnect.core.resources.push_onb_alert_refund_body
import one.zerosixteen.stackconnect.core.resources.push_onb_alert_subscription_body
import one.zerosixteen.stackconnect.core.resources.push_onb_alert_test_flight
import one.zerosixteen.stackconnect.core.resources.push_onb_alert_test_flight_body
import one.zerosixteen.stackconnect.core.resources.push_onb_example_approved
import one.zerosixteen.stackconnect.core.resources.push_onb_example_feedback_quote
import one.zerosixteen.stackconnect.core.resources.push_onb_example_low_review
import one.zerosixteen.stackconnect.core.resources.push_onb_example_yearly_subscription
import one.zerosixteen.stackconnect.core.resources.push_onb_intro_admin_body
import one.zerosixteen.stackconnect.core.resources.push_onb_intro_admin_foot
import one.zerosixteen.stackconnect.core.resources.push_onb_intro_admin_title
import one.zerosixteen.stackconnect.core.resources.push_onb_intro_both_body
import one.zerosixteen.stackconnect.core.resources.push_onb_intro_both_title
import one.zerosixteen.stackconnect.core.resources.push_onb_intro_ci_foot
import one.zerosixteen.stackconnect.core.resources.push_onb_intro_code_body
import one.zerosixteen.stackconnect.core.resources.push_onb_intro_developer_body
import one.zerosixteen.stackconnect.core.resources.push_onb_intro_manager_foot
import one.zerosixteen.stackconnect.core.resources.push_onb_intro_manager_title
import one.zerosixteen.stackconnect.core.resources.push_onb_intro_marketing_body
import one.zerosixteen.stackconnect.core.resources.push_onb_intro_marketing_foot
import one.zerosixteen.stackconnect.core.resources.push_onb_intro_marketing_title
import one.zerosixteen.stackconnect.core.resources.push_onb_intro_pick_after
import one.zerosixteen.stackconnect.core.resources.push_onb_intro_pipelines_title
import one.zerosixteen.stackconnect.core.resources.push_onb_intro_stores_body
import one.zerosixteen.stackconnect.core.resources.push_onb_intro_stores_title
import one.zerosixteen.stackconnect.core.resources.push_onb_intro_support_foot
import one.zerosixteen.stackconnect.core.resources.push_onb_intro_support_title
import org.jetbrains.compose.resources.StringResource

/** Alerts the app really sends, with made-up names. */
enum class FlowExample(val title: StringResource, val text: StringResource) {
    BUILD_FAILED(Res.string.push_onb_alert_build_failed, Res.string.push_onb_alert_build_failed_body),
    APPROVED(Res.string.push_onb_example_approved, Res.string.android_push_alert_approved_body),
    TESTFLIGHT_BUILD(Res.string.push_onb_alert_test_flight, Res.string.push_onb_alert_test_flight_body),
    TESTFLIGHT_FEEDBACK(Res.string.push_onb_alert_feedback, Res.string.push_onb_example_feedback_quote),
    LOW_REVIEW(Res.string.push_onb_example_low_review, Res.string.android_push_example_low_review_text),
    FIVE_STARS(Res.string.push_onb_alert_five_stars, Res.string.android_push_example_five_stars_text),
    SUBSCRIPTION(Res.string.push_onb_example_yearly_subscription, Res.string.push_onb_alert_subscription_body),
    REFUND(Res.string.push_onb_alert_refund, Res.string.push_onb_alert_refund_body),
    BILLING(Res.string.push_onb_alert_billing, Res.string.push_onb_alert_billing_body),
    APPROVAL(Res.string.android_push_example_approval, Res.string.android_push_example_approval_body),
    PLAY_RELEASE(Res.string.android_push_example_play, Res.string.android_push_example_play_body),
}

/** What the first page follows live before its alert arrives. */
enum class LiveExample { RUN, REVIEW }

/** What the first page says. */
class FlowIntro(
    val title: StringResource,
    val body: StringResource,
    val foot: StringResource,
    val alert: FlowExample,
    val live: LiveExample? = null,
)

val FlowAudience.intro: FlowIntro
    get() = when (this) {
        FlowAudience.DEVELOPER -> FlowIntro(
            Res.string.push_onb_intro_pipelines_title,
            Res.string.push_onb_intro_developer_body,
            Res.string.push_onb_intro_ci_foot,
            FlowExample.APPROVAL,
            LiveExample.RUN,
        )

        FlowAudience.CODE -> FlowIntro(
            Res.string.push_onb_intro_pipelines_title,
            Res.string.push_onb_intro_code_body,
            Res.string.push_onb_intro_ci_foot,
            FlowExample.BUILD_FAILED,
            LiveExample.RUN,
        )

        FlowAudience.SUPPORT -> FlowIntro(
            Res.string.push_onb_intro_support_title,
            Res.string.android_push_intro_support_body,
            Res.string.push_onb_intro_support_foot,
            FlowExample.LOW_REVIEW,
        )

        FlowAudience.MARKETING -> FlowIntro(
            Res.string.push_onb_intro_marketing_title,
            Res.string.push_onb_intro_marketing_body,
            Res.string.push_onb_intro_marketing_foot,
            FlowExample.SUBSCRIPTION,
        )

        FlowAudience.MANAGER -> FlowIntro(
            Res.string.push_onb_intro_manager_title,
            Res.string.android_push_intro_manager_body,
            Res.string.push_onb_intro_manager_foot,
            FlowExample.APPROVED,
            LiveExample.REVIEW,
        )

        FlowAudience.ADMIN -> FlowIntro(
            Res.string.push_onb_intro_admin_title,
            Res.string.push_onb_intro_admin_body,
            Res.string.push_onb_intro_admin_foot,
            FlowExample.APPROVED,
            LiveExample.REVIEW,
        )

        FlowAudience.STORES_AND_CODE -> FlowIntro(
            Res.string.push_onb_intro_both_title,
            Res.string.push_onb_intro_both_body,
            Res.string.push_onb_intro_pick_after,
            FlowExample.APPROVED,
        )

        FlowAudience.STORES -> FlowIntro(
            Res.string.push_onb_intro_stores_title,
            Res.string.push_onb_intro_stores_body,
            Res.string.push_onb_intro_pick_after,
            FlowExample.LOW_REVIEW,
        )
    }

/** What matters to the reader first. */
val FlowAudience.examples: List<FlowExample>
    get() = when (this) {
        FlowAudience.DEVELOPER, FlowAudience.CODE -> {
            listOf(
                FlowExample.BUILD_FAILED,
                FlowExample.PLAY_RELEASE,
                FlowExample.APPROVED,
                FlowExample.TESTFLIGHT_BUILD,
                FlowExample.LOW_REVIEW,
            )
        }

        FlowAudience.SUPPORT -> {
            listOf(
                FlowExample.LOW_REVIEW,
                FlowExample.FIVE_STARS,
                FlowExample.PLAY_RELEASE,
                FlowExample.TESTFLIGHT_FEEDBACK,
                FlowExample.APPROVED,
            )
        }

        FlowAudience.MARKETING -> {
            listOf(FlowExample.SUBSCRIPTION, FlowExample.PLAY_RELEASE, FlowExample.FIVE_STARS, FlowExample.REFUND, FlowExample.LOW_REVIEW)
        }

        FlowAudience.MANAGER -> {
            listOf(
                FlowExample.APPROVED,
                FlowExample.PLAY_RELEASE,
                FlowExample.TESTFLIGHT_BUILD,
                FlowExample.LOW_REVIEW,
                FlowExample.SUBSCRIPTION,
                FlowExample.BUILD_FAILED,
            )
        }

        FlowAudience.ADMIN -> {
            listOf(
                FlowExample.APPROVED,
                FlowExample.PLAY_RELEASE,
                FlowExample.REFUND,
                FlowExample.BILLING,
                FlowExample.SUBSCRIPTION,
            )
        }

        FlowAudience.STORES_AND_CODE, FlowAudience.STORES -> {
            listOf(
                FlowExample.PLAY_RELEASE,
                FlowExample.APPROVED,
                FlowExample.LOW_REVIEW,
                FlowExample.TESTFLIGHT_BUILD,
                FlowExample.SUBSCRIPTION,
                FlowExample.BUILD_FAILED,
            )
        }
    }
