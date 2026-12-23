package one.zerosixteen.stackconnect.core.push.live

import kotlinx.serialization.json.JsonObject
import one.zerosixteen.stackconnect.core.deliveries.DeliveryStageKind.READY
import one.zerosixteen.stackconnect.core.navigation.DeepLink
import one.zerosixteen.stackconnect.core.push.messages.StoreStates
import one.zerosixteen.stackconnect.core.push.messages.child
import one.zerosixteen.stackconnect.core.push.messages.text
import one.zerosixteen.stackconnect.core.push.notify.NotificationImage
import one.zerosixteen.stackconnect.core.push.notify.PushChannel
import one.zerosixteen.stackconnect.core.push.notify.channel
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.app_store_connect
import one.zerosixteen.stackconnect.core.resources.approved_87b4
import one.zerosixteen.stackconnect.core.resources.in_review_2677
import one.zerosixteen.stackconnect.core.resources.live
import one.zerosixteen.stackconnect.core.resources.pending_developer_release
import one.zerosixteen.stackconnect.core.resources.step_of
import one.zerosixteen.stackconnect.core.resources.submitted
import one.zerosixteen.stackconnect.core.resources.waiting_for_review
import org.jetbrains.compose.resources.StringResource
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/** The app of a review, found on this device: the push service knows only its hook. */
internal class ReviewedApp(val accountId: String, val appId: String, val name: String, val version: String?)

/** Draws the review of an app version: four steps, from "Submitted" to "Live". */
internal class ReviewPresentation(private val phase: ReviewPhase, private val rawState: String, private val since: Instant?) {
    val isFinal: Boolean get() = phase == ReviewPhase.REJECTED || phase == ReviewPhase.READY

    fun notification(key: String, app: ReviewedApp?, now: Instant): LiveNotification {
        val name = app?.name?.ifEmpty { null }
        val badge = badge()
        return LiveNotification(
            key = key,
            channel = PushChannel.LIVE_REVIEWS,
            icon = icon,
            tone = tone,
            title = if (name ==
                null
            ) {
                UiText.of(Res.string.app_store_connect)
            } else {
                UiText.Plain(listOfNotNull(name, app.version).joinToString(" "))
            },
            status = badge,
            details = listOf(UiText.of(Res.string.step_of, UiText.of(steps[step]), step + 1, steps.size)),
            chip = badge,
            subText = UiText.of(Res.string.app_store_connect),
            segments = steps.indices.map { LiveSegment(toneOf(it), isHighlighted = it == step) },
            progress = progress(now),
            since = since.takeIf { !isFinal },
            isFinal = isFinal,
            link = (app?.let { DeepLink.App(it.accountId, it.appId) } ?: DeepLink.Home).url,
            image = app?.let { NotificationImage.App(it.accountId, it.appId) },
        )
    }

    private val step: Int
        get() = when (phase) {
            ReviewPhase.WAITING -> 0
            ReviewPhase.IN_REVIEW, ReviewPhase.REJECTED -> 1
            ReviewPhase.APPROVED -> 2
            ReviewPhase.READY -> steps.lastIndex
        }

    private val tone: LiveTone
        get() = when (phase) {
            ReviewPhase.WAITING -> LiveTone.ATTENTION
            ReviewPhase.IN_REVIEW -> LiveTone.RUNNING
            ReviewPhase.APPROVED -> if (rawState == WAITS_FOR_DEVELOPER) LiveTone.ATTENTION else LiveTone.DONE
            ReviewPhase.REJECTED -> LiveTone.FAILED
            ReviewPhase.READY -> LiveTone.DONE
        }

    private val icon: LiveIcon
        get() = when (phase) {
            ReviewPhase.WAITING -> LiveIcon.QUEUED
            ReviewPhase.IN_REVIEW -> LiveIcon.IN_REVIEW
            ReviewPhase.APPROVED, ReviewPhase.READY -> LiveIcon.PASSED
            ReviewPhase.REJECTED -> LiveIcon.FAILED
        }

    private fun toneOf(index: Int): LiveTone = when {
        index < step -> LiveTone.DONE
        index == step -> tone
        else -> LiveTone.PENDING
    }

    private fun badge(): UiText = when (phase) {
        ReviewPhase.WAITING -> UiText.of(Res.string.waiting_for_review)
        ReviewPhase.IN_REVIEW -> UiText.of(Res.string.in_review_2677)
        ReviewPhase.APPROVED -> approvedText()
        ReviewPhase.REJECTED -> StoreStates.version(rawState)
        ReviewPhase.READY -> UiText.of(Res.string.live)
    }

    private fun approvedText(): UiText = when (rawState) {
        WAITS_FOR_DEVELOPER -> UiText.of(Res.string.pending_developer_release)
        "PENDING_APPLE_RELEASE", "PROCESSING_FOR_DISTRIBUTION" -> StoreStates.version(rawState)
        else -> UiText.of(Res.string.approved_87b4)
    }

    /** The steps behind, and an impression of the one it is on: nobody knows how long a review takes. */
    private fun progress(now: Instant): Double {
        if (phase == ReviewPhase.READY) return 1.0
        val usual = usualTime()
        val spent = if (usual == null || since == null) 0.0 else ((now - since) / usual).coerceIn(0.0, 1.0)
        val filled = if (phase == ReviewPhase.REJECTED) 1.0 else HEAD_START + spent * (MOST - HEAD_START)
        return (step + filled) / steps.size
    }

    private fun usualTime(): Duration? = when (phase) {
        ReviewPhase.WAITING -> 24.hours
        ReviewPhase.IN_REVIEW -> 1.hours
        ReviewPhase.APPROVED -> 1.hours.takeIf { rawState != WAITS_FOR_DEVELOPER }
        ReviewPhase.REJECTED, ReviewPhase.READY -> null
    }

    companion object {
        private const val WAITS_FOR_DEVELOPER = "PENDING_DEVELOPER_RELEASE"

        /** So that a step that just started shows. */
        private const val HEAD_START = 0.2
        private const val MOST = 0.95

        private val steps: List<StringResource> =
            listOf(Res.string.submitted, Res.string.in_review_2677, Res.string.approved_87b4, Res.string.live)

        fun of(payload: JsonObject): ReviewPresentation? {
            val state = payload.child("state") ?: return null
            val phase = ReviewPhase.entries.find { it.raw == state.text("phase") } ?: ReviewPhase.IN_REVIEW
            return ReviewPresentation(phase, state.text("state").orEmpty(), state.instant("since"))
        }
    }
}

internal enum class ReviewPhase(val raw: String) {
    WAITING("waiting"),
    IN_REVIEW("inReview"),
    APPROVED("approved"),
    REJECTED("rejected"),
    READY("ready"),
}
