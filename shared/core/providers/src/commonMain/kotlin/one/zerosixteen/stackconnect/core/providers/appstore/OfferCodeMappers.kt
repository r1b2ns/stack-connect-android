package one.zerosixteen.stackconnect.core.providers.appstore

import io.github.r1b2ns.stackcore.OfferCodeBatchEnvironment
import io.github.r1b2ns.stackcore.OfferCodeCustomCodeInfo
import io.github.r1b2ns.stackcore.OfferCodeCustomerEligibility
import io.github.r1b2ns.stackcore.OfferCodeDuration
import io.github.r1b2ns.stackcore.OfferCodeInfo
import io.github.r1b2ns.stackcore.OfferCodeMode
import io.github.r1b2ns.stackcore.OfferCodeOfferEligibility
import io.github.r1b2ns.stackcore.OfferCodeOneTimeUseBatchInfo
import io.github.r1b2ns.stackcore.SubscriptionGroupInfo
import one.zerosixteen.stackconnect.core.providers.parseCoreDate
import java.time.LocalDate
import java.time.format.DateTimeParseException

// The records of the core as the app knows them. A value the core does not know arrives as `Unknown` and stays unknown.

internal fun SubscriptionGroupInfo.toModel() = SubscriptionGroupModel(
    id,
    referenceName,
    subscriptions.map { SubscriptionModel(it.id, it.name, it.productId, it.subscriptionPeriod, it.state) },
)

internal fun OfferCodeInfo.toModel() = OfferCodeModel(
    id = id,
    name = name,
    customerEligibilities = customerEligibilities.map { it.toModel() },
    introEligibility = offerEligibility?.toModel(),
    mode = offerMode?.toModel(),
    duration = duration?.toModel(),
    numberOfPeriods = numberOfPeriods?.toInt(),
    isActive = active,
    totalCodes = totalNumberOfCodes?.toInt(),
    productionCodes = productionCodeCount?.toInt(),
    sandboxCodes = sandboxCodeCount?.toInt(),
)

internal fun OfferCodeOneTimeUseBatchInfo.toModel() = OneTimeCodeBatchModel(
    id = id,
    count = numberOfCodes?.toInt(),
    createdDate = parseCoreDate(createdDate),
    expirationDate = parseDay(expirationDate),
    isActive = active,
    environment = environment?.toModel(),
)

internal fun OfferCodeCustomCodeInfo.toModel() = CustomCodeModel(
    id = id,
    code = customCode,
    redemptionLimit = numberOfCodes?.toInt(),
    createdDate = parseCoreDate(createdDate),
    expirationDate = parseDay(expirationDate),
    isActive = active,
)

internal fun OfferCodeCustomerEligibility.toModel() = when (this) {
    OfferCodeCustomerEligibility.New -> OfferCustomerEligibility.NEW
    OfferCodeCustomerEligibility.Existing -> OfferCustomerEligibility.EXISTING
    OfferCodeCustomerEligibility.Expired -> OfferCustomerEligibility.EXPIRED
    is OfferCodeCustomerEligibility.Unknown -> OfferCustomerEligibility.UNKNOWN
}

internal fun OfferCustomerEligibility.toCore(): OfferCodeCustomerEligibility = when (this) {
    OfferCustomerEligibility.NEW -> OfferCodeCustomerEligibility.New
    OfferCustomerEligibility.EXISTING -> OfferCodeCustomerEligibility.Existing
    OfferCustomerEligibility.EXPIRED -> OfferCodeCustomerEligibility.Expired
    OfferCustomerEligibility.UNKNOWN -> throw IllegalArgumentException("An unknown eligibility cannot be sent")
}

internal fun OfferCodeOfferEligibility.toModel() = when (this) {
    OfferCodeOfferEligibility.StackWithIntroOffers -> OfferIntroEligibility.STACK_WITH_INTRO_OFFERS
    OfferCodeOfferEligibility.ReplaceIntroOffers -> OfferIntroEligibility.REPLACE_INTRO_OFFERS
    is OfferCodeOfferEligibility.Unknown -> OfferIntroEligibility.UNKNOWN
}

internal fun OfferIntroEligibility.toCore(): OfferCodeOfferEligibility = when (this) {
    OfferIntroEligibility.STACK_WITH_INTRO_OFFERS -> OfferCodeOfferEligibility.StackWithIntroOffers
    OfferIntroEligibility.REPLACE_INTRO_OFFERS -> OfferCodeOfferEligibility.ReplaceIntroOffers
    OfferIntroEligibility.UNKNOWN -> throw IllegalArgumentException("An unknown offer eligibility cannot be sent")
}

internal fun OfferCodeMode.toModel() = when (this) {
    OfferCodeMode.FreeTrial -> OfferMode.FREE_TRIAL
    OfferCodeMode.PayAsYouGo -> OfferMode.PAY_AS_YOU_GO
    OfferCodeMode.PayUpFront -> OfferMode.PAY_UP_FRONT
    is OfferCodeMode.Unknown -> OfferMode.UNKNOWN
}

internal fun OfferCodeDuration.toModel() = when (this) {
    OfferCodeDuration.ThreeDays -> OfferDuration.THREE_DAYS
    OfferCodeDuration.OneWeek -> OfferDuration.ONE_WEEK
    OfferCodeDuration.TwoWeeks -> OfferDuration.TWO_WEEKS
    OfferCodeDuration.OneMonth -> OfferDuration.ONE_MONTH
    OfferCodeDuration.TwoMonths -> OfferDuration.TWO_MONTHS
    OfferCodeDuration.ThreeMonths -> OfferDuration.THREE_MONTHS
    OfferCodeDuration.SixMonths -> OfferDuration.SIX_MONTHS
    OfferCodeDuration.OneYear -> OfferDuration.ONE_YEAR
    is OfferCodeDuration.Unknown -> OfferDuration.UNKNOWN
}

internal fun OfferDuration.toCore(): OfferCodeDuration = when (this) {
    OfferDuration.THREE_DAYS -> OfferCodeDuration.ThreeDays
    OfferDuration.ONE_WEEK -> OfferCodeDuration.OneWeek
    OfferDuration.TWO_WEEKS -> OfferCodeDuration.TwoWeeks
    OfferDuration.ONE_MONTH -> OfferCodeDuration.OneMonth
    OfferDuration.TWO_MONTHS -> OfferCodeDuration.TwoMonths
    OfferDuration.THREE_MONTHS -> OfferCodeDuration.ThreeMonths
    OfferDuration.SIX_MONTHS -> OfferCodeDuration.SixMonths
    OfferDuration.ONE_YEAR -> OfferCodeDuration.OneYear
    OfferDuration.UNKNOWN -> throw IllegalArgumentException("An unknown duration cannot be sent")
}

internal fun OfferCodeBatchEnvironment.toModel() = when (this) {
    OfferCodeBatchEnvironment.Production -> OfferCodeEnvironment.PRODUCTION
    OfferCodeBatchEnvironment.Sandbox -> OfferCodeEnvironment.SANDBOX
    is OfferCodeBatchEnvironment.Unknown -> OfferCodeEnvironment.UNKNOWN
}

/** `null` leaves the choice to Apple, which makes production codes. */
internal fun OfferCodeEnvironment.toCore(): OfferCodeBatchEnvironment? = when (this) {
    OfferCodeEnvironment.PRODUCTION -> OfferCodeBatchEnvironment.Production
    OfferCodeEnvironment.SANDBOX -> OfferCodeBatchEnvironment.Sandbox
    OfferCodeEnvironment.UNKNOWN -> null
}

/** `2026-12-31`, or a full date of which only the day counts. */
private fun parseDay(text: String?): LocalDate? = text?.trim()?.take(DAY_LENGTH)?.let {
    try {
        LocalDate.parse(it)
    } catch (_: DateTimeParseException) {
        null
    }
}

private const val DAY_LENGTH = 10
