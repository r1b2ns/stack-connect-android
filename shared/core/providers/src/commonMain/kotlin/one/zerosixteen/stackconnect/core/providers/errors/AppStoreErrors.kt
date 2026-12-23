package one.zerosixteen.stackconnect.core.providers.errors

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.AppError.Refused.Reason
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.a_parameter_sent_to_apple_is_not_allowed
import one.zerosixteen.stackconnect.core.resources.a_profile_with_this_name_already_exists
import one.zerosixteen.stackconnect.core.resources.a_required_field_is_missing
import one.zerosixteen.stackconnect.core.resources.a_required_relationship_is_missing_or
import one.zerosixteen.stackconnect.core.resources.an_item_with_the_same_value_already
import one.zerosixteen.stackconnect.core.resources.apple_does_not_allow_the_capability_to
import one.zerosixteen.stackconnect.core.resources.apple_does_not_allow_this_capability_to
import one.zerosixteen.stackconnect.core.resources.apple_doesnt_accept_this_name_try_a
import one.zerosixteen.stackconnect.core.resources.apple_refused_this_change_for_security
import one.zerosixteen.stackconnect.core.resources.apple_refused_this_change_for_security_54af
import one.zerosixteen.stackconnect.core.resources.apples_service_is_temporarily
import one.zerosixteen.stackconnect.core.resources.conflict_an_item_with_the_same_value
import one.zerosixteen.stackconnect.core.resources.development_and_ad_hoc_profiles_must
import one.zerosixteen.stackconnect.core.resources.game_center_is_required_for_this_bundle
import one.zerosixteen.stackconnect.core.resources.in_app_purchase_is_enabled_by_default_on
import one.zerosixteen.stackconnect.core.resources.none_of_the_selected_certificates_are
import one.zerosixteen.stackconnect.core.resources.none_of_the_selected_certificates_are_8081
import one.zerosixteen.stackconnect.core.resources.none_of_the_selected_devices_are
import one.zerosixteen.stackconnect.core.resources.one_of_the_fields_has_an_invalid_value
import one.zerosixteen.stackconnect.core.resources.profiles_must_include_at_least_one
import one.zerosixteen.stackconnect.core.resources.resource_not_found_it_may_have_already
import one.zerosixteen.stackconnect.core.resources.the_name_is_too_long_for_apple_to_accept
import one.zerosixteen.stackconnect.core.resources.the_resource_was_not_found_it_may_have
import one.zerosixteen.stackconnect.core.resources.the_selected_bundle_ids_platform_does
import one.zerosixteen.stackconnect.core.resources.you_hit_apples_rate_limit_wait_a_moment
import one.zerosixteen.stackconnect.core.resources.your_api_key_was_rejected_by_apple_re
import one.zerosixteen.stackconnect.core.resources.youve_reached_apples_limit_of_review

/** Turns the answers of App Store Connect into words that say what to do. */
object AppStoreErrors {
    /** Apple's limit of unfinished review submissions of one app. */
    const val CONCURRENT_SUBMISSIONS = 5

    private const val CONCURRENT_LIMIT = "STATE_ERROR.CONCURRENT_REVIEW_SUBMISSION_LIMIT_EXCEEDED"
    private const val ATTRIBUTE_ERROR = "ENTITY_ERROR.ATTRIBUTE."

    private val agreementCodes = setOf(
        "FORBIDDEN.REQUIRED_AGREEMENTS_MISSING_OR_EXPIRED",
        "FORBIDDEN_REQUIRED_AGREEMENTS_MISSING_OR_EXPIRED",
    )

    /** One sentence, in the app's words when it knows better ones than Apple. */
    fun text(error: AppError): UiText {
        val answer = answer(error) ?: return error.text.joined
        val codes = listOf(answer.code) + (answer.allCodes - answer.code)
        return codes.firstNotNullOfOrNull { humanized(it, answer.detail) }
            ?: statusText(answer.status)
            ?: answer.detail
                .ifEmpty { answer.title }
                .ifEmpty { null }
                ?.let(UiText::Plain)
            ?: error.text.joined
    }

    /** Apple's own title and explanation, for a dialog that has room for both. */
    fun verbatim(error: AppError): ErrorText {
        val answer = answer(error)
        if (answer == null || (answer.title.isEmpty() && answer.detail.isEmpty())) return ErrorText(text(error))
        return if (answer.title.isEmpty()) {
            ErrorText(UiText.Plain(answer.detail))
        } else {
            ErrorText(UiText.Plain(answer.title), answer.detail.ifEmpty { null })
        }
    }

    /** The account holder has an agreement to accept: the core says it, or a 403 that mentions one. */
    fun isPendingAgreement(error: AppError): Boolean {
        if (error is AppError.Refused) return error.reason == Reason.PENDING_AGREEMENTS
        val answer = (error as? AppError.Forbidden)?.let(::answer) ?: return false
        return answer.code.uppercase() in agreementCodes ||
            listOf(answer.code, answer.detail, answer.title).any { it.contains("agreement", ignoreCase = true) }
    }

    /** The key itself may not do this, whatever the input. */
    fun isForbidden(error: AppError): Boolean = error is AppError.Forbidden && answer(error)?.code?.uppercase() == "FORBIDDEN_ERROR"

    fun isConcurrentSubmissionLimit(error: AppError): Boolean =
        error is AppError.Server && error.status == 409 && error.detail?.contains(CONCURRENT_LIMIT) == true

    private class Answer(val status: Int, val code: String, val title: String, val detail: String, val allCodes: Set<String>)

    private fun answer(error: AppError): Answer? {
        val (status, body) = when (error) {
            is AppError.Unauthorized -> if (error.isUnusable) return null else 401 to error.detail
            is AppError.Forbidden -> 403 to error.detail
            is AppError.NotFound -> 404 to error.detail
            is AppError.RateLimited -> 429 to error.detail
            is AppError.Server -> error.status to error.detail
            else -> return null
        }
        val start = body?.indexOf('{') ?: -1
        val errors = body?.takeIf { start >= 0 }?.let { jsonOf(it.substring(start)) }.objects("errors")
        val first = errors.firstOrNull()
        // The real cause often hides below a general code.
        val nested = errors
            .flatMap {
                (it["meta"] as? JsonObject)?.get("associatedErrors").let { all ->
                    (all as? JsonObject)?.values.orEmpty()
                }
            }.flatMap { (it as? JsonArray)?.filterIsInstance<JsonObject>().orEmpty() }
        return Answer(
            status,
            first.text("code").orEmpty(),
            first.text("title").orEmpty(),
            first.text("detail").orEmpty(),
            (errors + nested).mapNotNull { it.text("code") }.toSet(),
        )
    }

    private fun humanized(code: String, detail: String): UiText? = detailText(detail.lowercase(), detail)
        // Apple writes these for people: "The 'CREATE_APPS' role cannot be assigned."
        ?: detail.takeIf { code.startsWith(ATTRIBUTE_ERROR) && it.isNotEmpty() }?.let(UiText::Plain)
        ?: codeText(code, detail)

    private fun detailText(lower: String, detail: String): UiText? = capabilityText(lower, detail) ?: profileText(lower, detail)

    private fun capabilityText(lower: String, detail: String): UiText? = when {
        "does not allow changes to the 'in-app purchase'" in lower || "does not allow changes to the 'inapppurchase'" in lower -> {
            UiText.of(Res.string.in_app_purchase_is_enabled_by_default_on)
        }

        "does not allow changes to the" in lower -> {
            quotedFeature.find(detail)?.groupValues?.get(1)?.let {
                UiText.of(Res.string.apple_does_not_allow_the_capability_to, it)
            } ?: UiText.of(Res.string.apple_does_not_allow_this_capability_to)
        }

        "game center" in lower && "required" in lower -> {
            UiText.of(Res.string.game_center_is_required_for_this_bundle)
        }

        else -> {
            null
        }
    }

    @Suppress("CyclomaticComplexMethod")
    private fun profileText(lower: String, detail: String): UiText? = when {
        "no current certificates" in lower && "compatible with" in lower -> {
            profileType.find(detail)?.groupValues?.get(1)?.let {
                UiText.of(Res.string.none_of_the_selected_certificates_are, profileTypeName(it))
            } ?: UiText.of(Res.string.none_of_the_selected_certificates_are_8081)
        }

        "no current devices" in lower && "compatible with" in lower -> {
            UiText.of(Res.string.none_of_the_selected_devices_are)
        }

        "must have at least one device" in lower -> {
            UiText.of(Res.string.development_and_ad_hoc_profiles_must)
        }

        "must have at least one certificate" in lower -> {
            UiText.of(Res.string.profiles_must_include_at_least_one)
        }

        "bundle id" in lower && "does not match" in lower -> {
            UiText.of(Res.string.the_selected_bundle_ids_platform_does)
        }

        listOf("name", "already", "exists").all { it in lower } -> {
            UiText.of(Res.string.a_profile_with_this_name_already_exists)
        }

        else -> {
            null
        }
    }

    private val quotedFeature = Regex("does not allow changes to the '([^']+)' feature", RegexOption.IGNORE_CASE)
    private val profileType = Regex("compatible with ([A-Z_]+) profiles")

    @Suppress("CyclomaticComplexMethod")
    private fun codeText(code: String, detail: String): UiText? = when (code) {
        CONCURRENT_LIMIT -> UiText.of(Res.string.youve_reached_apples_limit_of_review, CONCURRENT_SUBMISSIONS)

        "FORBIDDEN_ERROR" -> UiText.of(Res.string.apple_refused_this_change_for_security_54af)

        "ENTITY_ERROR.NAME.INVALID" -> UiText.of(Res.string.apple_doesnt_accept_this_name_try_a)

        "ENTITY_ERROR.NAME.TOO_LONG" -> UiText.of(Res.string.the_name_is_too_long_for_apple_to_accept)

        "ENTITY_ERROR.ATTRIBUTE.REQUIRED" -> UiText.of(Res.string.a_required_field_is_missing)

        "ENTITY_ERROR.ATTRIBUTE.INVALID" -> UiText.of(Res.string.one_of_the_fields_has_an_invalid_value)

        "ENTITY_ERROR.RELATIONSHIP.INVALID" -> UiText.of(Res.string.a_required_relationship_is_missing_or)

        "CONFLICT_ERROR" -> UiText.of(Res.string.an_item_with_the_same_value_already)

        "PARAMETER_ERROR.ILLEGAL" -> detail.ifEmpty { null }?.let(UiText::Plain)
            ?: UiText.of(Res.string.a_parameter_sent_to_apple_is_not_allowed)

        "NOT_FOUND" -> UiText.of(Res.string.the_resource_was_not_found_it_may_have)

        "UNAUTHORIZED" -> UiText.of(Res.string.your_api_key_was_rejected_by_apple_re)

        "INTERNAL_ERROR", "INTERNAL_SERVER_ERROR" -> UiText.of(Res.string.apples_service_is_temporarily)

        else -> null
    }

    private fun statusText(status: Int): UiText? = when (status) {
        401 -> UiText.of(Res.string.your_api_key_was_rejected_by_apple_re)
        403 -> UiText.of(Res.string.apple_refused_this_change_for_security)
        404 -> UiText.of(Res.string.resource_not_found_it_may_have_already)
        409 -> UiText.of(Res.string.conflict_an_item_with_the_same_value)
        429 -> UiText.of(Res.string.you_hit_apples_rate_limit_wait_a_moment)
        in 500..599 -> UiText.of(Res.string.apples_service_is_temporarily)
        else -> null
    }
}

/** Title and detail in one text, for a place with room for one line only. */
val ErrorText.joined: UiText
    get() = when {
        detail == null -> title
        title is UiText.Plain -> UiText.Plain(joinedSentences(title.value, detail))
        else -> title
    }

/** Product names: not translated. */
fun profileTypeName(raw: String): String = profileTypeNames[raw]
    ?: raw.split('_').joinToString(" ") { it.lowercase().replaceFirstChar(Char::uppercase) }

private val profileTypeNames = mapOf(
    "IOS_APP_DEVELOPMENT" to "iOS App Development",
    "IOS_APP_STORE" to "iOS App Store",
    "IOS_APP_ADHOC" to "iOS Ad Hoc",
    "IOS_APP_INHOUSE" to "iOS In-House",
    "MAC_APP_DEVELOPMENT" to "Mac Development",
    "MAC_APP_STORE" to "Mac App Store",
    "MAC_APP_DIRECT" to "Mac Direct",
    "TVOS_APP_DEVELOPMENT" to "tvOS App Development",
    "TVOS_APP_STORE" to "tvOS App Store",
    "TVOS_APP_ADHOC" to "tvOS Ad Hoc",
    "TVOS_APP_INHOUSE" to "tvOS In-House",
    "MAC_CATALYST_APP_DEVELOPMENT" to "Mac Catalyst Development",
    "MAC_CATALYST_APP_STORE" to "Mac Catalyst App Store",
    "MAC_CATALYST_APP_DIRECT" to "Mac Catalyst Direct",
)
