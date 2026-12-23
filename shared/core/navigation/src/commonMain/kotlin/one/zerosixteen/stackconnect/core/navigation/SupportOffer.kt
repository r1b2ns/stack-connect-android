package one.zerosixteen.stackconnect.core.navigation

import androidx.compose.runtime.Composable

/** What the user can pay for to support the project, for the sheets that ask for it. */
enum class SupportOfferKind { PUSH_PLAN, TIP_JAR }

/** How the user left the offer. [value] goes to analytics. */
enum class SupportOfferOutcome(val value: String) {
    SUBSCRIBED("subscribed"),
    DECLINED("declined"),
    SKIPPED("skipped"),
    CLOSED("closed"),
    TIPPED("tipped"),
    NO_TIP("no_tip"),
}

/** The feature that sells it binds one. Without it the app never asks. */
interface SupportOffer {
    val kind: SupportOfferKind

    /** `false` when the user has it already, or when that could not be found out. */
    suspend fun isEligible(): Boolean

    /**
     * What the store asks, in the order of what is on sale: monthly and yearly, or coffee, snack and lunch. A price that is
     * not known is `null`.
     */
    suspend fun prices(): List<String?>

    /** The screens that sell it, as a window over the sheet. @param onEnd once they have closed */
    @Composable
    fun Content(onEnd: (SupportOfferOutcome) -> Unit)
}
