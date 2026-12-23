package one.zerosixteen.stackconnect.core.push.messages

import kotlinx.serialization.json.JsonObject
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.a_build_failed_processing
import one.zerosixteen.stackconnect.core.resources.a_build_finished_processing
import one.zerosixteen.stackconnect.core.resources.an_app_version_is_now
import one.zerosixteen.stackconnect.core.resources.new_testflight_crash_report
import one.zerosixteen.stackconnect.core.resources.new_testflight_feedback
import one.zerosixteen.stackconnect.core.resources.test_alert_alerts_for_this_app_are
import one.zerosixteen.stackconnect.core.resources.testflight_review_b873
import one.zerosixteen.stackconnect.core.resources.version_is_now

/** An alert of App Store Connect. It names the hook, never the app: the push service does not know which one it is. */
internal class AppStoreAlert(
    private val kind: String?,
    val hookId: String,
    private val event: String?,
    private val newValue: String?,
    /** The version, for a change of its state. */
    val resourceId: String?,
) {
    enum class Event { VERSION_STATE, BUILD_UPLOAD, TESTFLIGHT_REVIEW, FEEDBACK, CRASH, TEST }

    val eventKind: Event?
        get() = events[event] ?: kinds[kind]

    /** `null` when the text of the push service has to do. */
    fun body(versionName: String?): UiText? = when (eventKind) {
        Event.VERSION_STATE -> newValue?.let(StoreStates::version)?.let { state ->
            if (versionName.isNullOrEmpty()) {
                UiText.of(Res.string.an_app_version_is_now, state)
            } else {
                UiText.of(Res.string.version_is_now, versionName, state)
            }
        }

        Event.BUILD_UPLOAD -> when (newValue) {
            "COMPLETE" -> UiText.of(Res.string.a_build_finished_processing)
            "FAILED" -> UiText.of(Res.string.a_build_failed_processing)
            else -> null
        }

        Event.TESTFLIGHT_REVIEW -> newValue?.let { UiText.of(Res.string.testflight_review_b873, StoreStates.testFlight(it)) }

        Event.FEEDBACK -> UiText.of(Res.string.new_testflight_feedback)

        Event.CRASH -> UiText.of(Res.string.new_testflight_crash_report)

        Event.TEST -> UiText.of(Res.string.test_alert_alerts_for_this_app_are)

        null -> null
    }

    companion object {
        const val HOST = "appStoreConnect"

        fun of(subject: JsonObject): AppStoreAlert? {
            if (subject.text("host") != HOST || subject.text("kind") in RevenueAlert.kinds) return null
            return AppStoreAlert(
                kind = subject.text("kind"),
                hookId = subject.text("hookId") ?: return null,
                event = subject.text("event"),
                newValue = subject.text("newValue"),
                resourceId = subject.text("resourceId"),
            )
        }

        private val events = mapOf(
            "appStoreVersionAppVersionStateUpdated" to Event.VERSION_STATE,
            "buildUploadStateUpdated" to Event.BUILD_UPLOAD,
            "buildBetaDetailExternalBuildStateUpdated" to Event.TESTFLIGHT_REVIEW,
            "betaFeedbackScreenshotSubmissionCreated" to Event.FEEDBACK,
            "betaFeedbackCrashSubmissionCreated" to Event.CRASH,
            "webhookPingCreated" to Event.TEST,
        )

        private val kinds = mapOf(
            "app_version_status" to Event.VERSION_STATE,
            "build_processing" to Event.BUILD_UPLOAD,
            "testflight_review" to Event.TESTFLIGHT_REVIEW,
            "testflight_feedback" to Event.FEEDBACK,
            "test" to Event.TEST,
        )
    }
}
