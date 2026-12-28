package one.zerosixteen.stackconnect.core.providers.appstore

import io.github.r1b2ns.stackcore.offerCodeRedemptionUrl
import one.zerosixteen.stackconnect.core.common.Outcome
import java.time.LocalDate
import kotlin.time.Instant

// Offer codes of auto-renewable subscriptions. Only free offers are created by the app (decision D2 of the plan).

/** Subscription offer codes. Without the capability every call answers `AppError.Unsupported`. */
interface AppStoreOfferCodes {
    /** The groups of an app with their subscriptions. Empty for an app without subscriptions. */
    suspend fun subscriptionGroups(appId: String): Outcome<List<SubscriptionGroupModel>>

    suspend fun offerCodes(subscriptionId: String): Outcome<List<OfferCodeModel>>

    /** A free offer in every territory of the subscription. */
    suspend fun createFreeOfferCode(offer: NewFreeOffer): Outcome<OfferCodeModel>

    /** For good: App Store Connect cannot turn it on again. */
    suspend fun deactivateOfferCode(offerCodeId: String): Outcome<OfferCodeModel>

    suspend fun oneTimeUseBatches(offerCodeId: String): Outcome<List<OneTimeCodeBatchModel>>

    suspend fun createOneTimeUseBatch(
        offerCodeId: String,
        count: Int,
        expirationDate: LocalDate,
        environment: OfferCodeEnvironment,
    ): Outcome<OneTimeCodeBatchModel>

    /** The codes of a batch, as Apple lists them. */
    suspend fun oneTimeUseCodeValues(batchId: String): Outcome<List<String>>

    suspend fun deactivateOneTimeUseBatch(batchId: String): Outcome<OneTimeCodeBatchModel>

    suspend fun customCodes(offerCodeId: String): Outcome<List<CustomCodeModel>>

    suspend fun createCustomCode(
        offerCodeId: String,
        code: String,
        redemptionLimit: Int,
        expirationDate: LocalDate?,
    ): Outcome<CustomCodeModel>

    suspend fun deactivateCustomCode(customCodeId: String): Outcome<CustomCodeModel>
}

/** The page of the App Store that redeems [code] for the app. */
fun offerCodeRedemptionLink(appId: String, code: String): String = offerCodeRedemptionUrl(appId, code)

data class SubscriptionGroupModel(val id: String, val name: String?, val subscriptions: List<SubscriptionModel>)

/** @param period as Apple writes it, `ONE_MONTH` for example. */
data class SubscriptionModel(val id: String, val name: String?, val productId: String?, val period: String?, val state: String?)

/** Who can redeem an offer. */
enum class OfferCustomerEligibility(val raw: String) {
    NEW("NEW"),
    EXISTING("EXISTING"),
    EXPIRED("EXPIRED"),
    UNKNOWN(""),
}

/** What the offer does with an introductory offer the customer could also get. */
enum class OfferIntroEligibility(val raw: String) {
    STACK_WITH_INTRO_OFFERS("STACK_WITH_INTRO_OFFERS"),
    REPLACE_INTRO_OFFERS("REPLACE_INTRO_OFFERS"),
    UNKNOWN(""),
}

enum class OfferMode(val raw: String) {
    FREE_TRIAL("FREE_TRIAL"),
    PAY_AS_YOU_GO("PAY_AS_YOU_GO"),
    PAY_UP_FRONT("PAY_UP_FRONT"),
    UNKNOWN(""),
}

/** How long a free offer lasts. The order is the one of the form. */
enum class OfferDuration(val raw: String) {
    THREE_DAYS("THREE_DAYS"),
    ONE_WEEK("ONE_WEEK"),
    TWO_WEEKS("TWO_WEEKS"),
    ONE_MONTH("ONE_MONTH"),
    TWO_MONTHS("TWO_MONTHS"),
    THREE_MONTHS("THREE_MONTHS"),
    SIX_MONTHS("SIX_MONTHS"),
    ONE_YEAR("ONE_YEAR"),
    UNKNOWN(""),
    ;

    companion object {
        val choices: List<OfferDuration> = entries - UNKNOWN
    }
}

/** Where one-time codes work. */
enum class OfferCodeEnvironment(val raw: String) {
    PRODUCTION("PRODUCTION"),
    SANDBOX("SANDBOX"),
    UNKNOWN(""),
    ;

    /** How many codes Apple makes in one batch. */
    val batchSizes: IntRange
        get() = if (this == SANDBOX) SANDBOX_BATCH_SIZES else PRODUCTION_BATCH_SIZES

    companion object {
        val PRODUCTION_BATCH_SIZES = 500..25_000
        val SANDBOX_BATCH_SIZES = 10..10_000
    }
}

data class OfferCodeModel(
    val id: String,
    val name: String?,
    val customerEligibilities: List<OfferCustomerEligibility>,
    val introEligibility: OfferIntroEligibility?,
    val mode: OfferMode?,
    val duration: OfferDuration?,
    val numberOfPeriods: Int?,
    /** `null` when Apple did not say: shown as active. */
    val isActive: Boolean?,
    val totalCodes: Int?,
    val productionCodes: Int?,
    val sandboxCodes: Int?,
) {
    val isInactive: Boolean get() = isActive == false
}

data class NewFreeOffer(
    val subscriptionId: String,
    val name: String,
    val customerEligibilities: List<OfferCustomerEligibility>,
    val introEligibility: OfferIntroEligibility,
    val duration: OfferDuration,
)

data class OneTimeCodeBatchModel(
    val id: String,
    val count: Int?,
    val createdDate: Instant?,
    val expirationDate: LocalDate?,
    val isActive: Boolean?,
    val environment: OfferCodeEnvironment?,
) {
    val isInactive: Boolean get() = isActive == false
}

data class CustomCodeModel(
    val id: String,
    val code: String?,
    /** How many times the code can be redeemed. */
    val redemptionLimit: Int?,
    val createdDate: Instant?,
    val expirationDate: LocalDate?,
    val isActive: Boolean?,
) {
    val isInactive: Boolean get() = isActive == false
}
