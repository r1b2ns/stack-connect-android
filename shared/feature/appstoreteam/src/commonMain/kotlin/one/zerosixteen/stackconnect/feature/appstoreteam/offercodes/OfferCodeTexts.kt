package one.zerosixteen.stackconnect.feature.appstoreteam.offercodes

import one.zerosixteen.stackconnect.core.appstoreui.Problem
import one.zerosixteen.stackconnect.core.appstoreui.asDate
import one.zerosixteen.stackconnect.core.appstoreui.formatted
import one.zerosixteen.stackconnect.core.appstoreui.toProblem
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.providers.appstore.OfferCodeModel
import one.zerosixteen.stackconnect.core.providers.appstore.OfferCustomerEligibility
import one.zerosixteen.stackconnect.core.providers.appstore.OfferDuration
import one.zerosixteen.stackconnect.core.providers.appstore.OfferIntroEligibility
import one.zerosixteen.stackconnect.core.providers.appstore.OfferMode
import one.zerosixteen.stackconnect.core.providers.errorCategory
import one.zerosixteen.stackconnect.core.providers.errors.AppStoreErrors
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_offer_codes_count
import one.zerosixteen.stackconnect.core.resources.android_offer_customers_existing
import one.zerosixteen.stackconnect.core.resources.android_offer_customers_expired
import one.zerosixteen.stackconnect.core.resources.android_offer_customers_new
import one.zerosixteen.stackconnect.core.resources.android_offer_duration_one_month
import one.zerosixteen.stackconnect.core.resources.android_offer_duration_one_week
import one.zerosixteen.stackconnect.core.resources.android_offer_duration_one_year
import one.zerosixteen.stackconnect.core.resources.android_offer_duration_six_months
import one.zerosixteen.stackconnect.core.resources.android_offer_duration_three_days
import one.zerosixteen.stackconnect.core.resources.android_offer_duration_three_months
import one.zerosixteen.stackconnect.core.resources.android_offer_duration_two_months
import one.zerosixteen.stackconnect.core.resources.android_offer_duration_two_weeks
import one.zerosixteen.stackconnect.core.resources.android_offer_forbidden
import one.zerosixteen.stackconnect.core.resources.android_offer_free_for
import one.zerosixteen.stackconnect.core.resources.android_offer_intro_replace
import one.zerosixteen.stackconnect.core.resources.android_offer_intro_stack
import one.zerosixteen.stackconnect.core.resources.android_offer_paid
import org.jetbrains.compose.resources.StringResource
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.time.Instant

// The words of offer codes. A value Apple added after this app knows nothing of shows as missing.

internal val OfferDuration.label: StringResource?
    get() = when (this) {
        OfferDuration.THREE_DAYS -> Res.string.android_offer_duration_three_days
        OfferDuration.ONE_WEEK -> Res.string.android_offer_duration_one_week
        OfferDuration.TWO_WEEKS -> Res.string.android_offer_duration_two_weeks
        OfferDuration.ONE_MONTH -> Res.string.android_offer_duration_one_month
        OfferDuration.TWO_MONTHS -> Res.string.android_offer_duration_two_months
        OfferDuration.THREE_MONTHS -> Res.string.android_offer_duration_three_months
        OfferDuration.SIX_MONTHS -> Res.string.android_offer_duration_six_months
        OfferDuration.ONE_YEAR -> Res.string.android_offer_duration_one_year
        OfferDuration.UNKNOWN -> null
    }

internal val OfferCustomerEligibility.label: StringResource?
    get() = when (this) {
        OfferCustomerEligibility.NEW -> Res.string.android_offer_customers_new
        OfferCustomerEligibility.EXISTING -> Res.string.android_offer_customers_existing
        OfferCustomerEligibility.EXPIRED -> Res.string.android_offer_customers_expired
        OfferCustomerEligibility.UNKNOWN -> null
    }

internal val OfferIntroEligibility.label: StringResource?
    get() = when (this) {
        OfferIntroEligibility.STACK_WITH_INTRO_OFFERS -> Res.string.android_offer_intro_stack
        OfferIntroEligibility.REPLACE_INTRO_OFFERS -> Res.string.android_offer_intro_replace
        OfferIntroEligibility.UNKNOWN -> null
    }

/** The customers an offer is for, in the order of the form. */
internal val customerChoices: List<OfferCustomerEligibility> = OfferCustomerEligibility.entries - OfferCustomerEligibility.UNKNOWN

/** "3 months free", or what it costs is not the app's business: "Paid offer". */
internal val OfferCodeModel.benefit: UiText?
    get() {
        if (mode != null && mode != OfferMode.FREE_TRIAL && mode != OfferMode.UNKNOWN) return UiText.of(Res.string.android_offer_paid)
        val duration = duration?.label ?: return null
        return UiText.of(Res.string.android_offer_free_for, UiText.of(duration))
    }

internal val OfferCodeModel.customers: List<UiText>
    get() = customerChoices.filter { it in customerEligibilities }.mapNotNull { it.label?.let(UiText::of) }

/** The codes Apple counted for the offer, `null` while it did not say. */
internal val OfferCodeModel.codeCount: UiText?
    get() = totalCodes?.let { UiText.of(Res.string.android_offer_codes_count, it.formatted()) }

/** A day of Apple, in the format of the user. */
internal fun LocalDate.asShownDate(): String = Instant.fromEpochSeconds(atStartOfDay(ZoneOffset.UTC).toEpochSecond() + NOON).asDate()

/** Noon in UTC is the same day almost everywhere. */
private const val NOON = 12 * 60 * 60L

/** A key without the role is told which role it needs; everything else as in the rest of App Store Connect. */
internal fun AppError.toOfferProblem(): Problem = if (isMissingRole) {
    Problem(UiText.of(Res.string.android_offer_forbidden), category = errorCategory, asksAdmin = true)
} else {
    toProblem()
}

internal fun offerErrorText(error: AppError): UiText =
    if (error.isMissingRole) UiText.of(Res.string.android_offer_forbidden) else AppStoreErrors.text(error)

/** Apple answers 403 to a key that is neither Admin nor App Manager. A pending agreement is a 403 too, with its own words. */
private val AppError.isMissingRole: Boolean get() = this is AppError.Forbidden && !AppStoreErrors.isPendingAgreement(this)
