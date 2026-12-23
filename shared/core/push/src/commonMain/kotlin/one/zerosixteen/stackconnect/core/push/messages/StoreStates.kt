package one.zerosixteen.stackconnect.core.push.messages

import one.zerosixteen.stackconnect.core.catalog.label
import one.zerosixteen.stackconnect.core.model.AppStoreState
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.approved_87b4
import one.zerosixteen.stackconnect.core.resources.expired
import one.zerosixteen.stackconnect.core.resources.in_review_2677
import one.zerosixteen.stackconnect.core.resources.processing_for_distribution
import one.zerosixteen.stackconnect.core.resources.ready_for_distribution
import one.zerosixteen.stackconnect.core.resources.ready_for_testing
import one.zerosixteen.stackconnect.core.resources.ready_to_submit
import one.zerosixteen.stackconnect.core.resources.rejected
import one.zerosixteen.stackconnect.core.resources.waiting_for_review

/** The raw states of App Store Connect in words. One this version does not know is made readable. */
object StoreStates {
    fun version(raw: String): UiText = when (raw) {
        "PROCESSING_FOR_DISTRIBUTION" -> {
            UiText.of(Res.string.processing_for_distribution)
        }

        "READY_FOR_DISTRIBUTION" -> {
            UiText.of(Res.string.ready_for_distribution)
        }

        else -> {
            val known = AppStoreState.fromRaw(raw)
            if (known == AppStoreState.UNKNOWN) readable(raw) else known.label.text
        }
    }

    fun testFlight(raw: String): UiText = when (raw) {
        "WAITING_FOR_BETA_REVIEW" -> UiText.of(Res.string.waiting_for_review)
        "IN_BETA_REVIEW" -> UiText.of(Res.string.in_review_2677)
        "BETA_APPROVED" -> UiText.of(Res.string.approved_87b4)
        "BETA_REJECTED" -> UiText.of(Res.string.rejected)
        "READY_FOR_BETA_TESTING", "IN_BETA_TESTING" -> UiText.of(Res.string.ready_for_testing)
        "READY_FOR_BETA_SUBMISSION" -> UiText.of(Res.string.ready_to_submit)
        "EXPIRED" -> UiText.of(Res.string.expired)
        else -> readable(raw)
    }

    /** `SOME_STATE` is "Some state". */
    private fun readable(raw: String): UiText =
        UiText.Plain(
            raw
                .split('_')
                .filter { it.isNotEmpty() }
                .joinToString(" ")
                .lowercase()
                .replaceFirstChar(Char::uppercase),
        )
}
