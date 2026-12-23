package one.zerosixteen.stackconnect.core.providers.errors

import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.AppError.Refused.Reason
import one.zerosixteen.stackconnect.core.model.AccountAuthMethod
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.another_change_to_this_app_is_in_review
import one.zerosixteen.stackconnect.core.resources.couldnt_reach_google_play_check_your
import one.zerosixteen.stackconnect.core.resources.google_play_can_only_invite_google
import one.zerosixteen.stackconnect.core.resources.google_play_couldnt_load_this
import one.zerosixteen.stackconnect.core.resources.google_play_couldnt_send_this_invitation
import one.zerosixteen.stackconnect.core.resources.google_play_denied_access_to_the_google
import one.zerosixteen.stackconnect.core.resources.google_play_denied_access_to_the_signed
import one.zerosixteen.stackconnect.core.resources.google_play_denied_access_to_this
import one.zerosixteen.stackconnect.core.resources.google_play_doesnt_support_this_action
import one.zerosixteen.stackconnect.core.resources.google_play_found_no_app_with_this
import one.zerosixteen.stackconnect.core.resources.google_play_found_no_developer_account
import one.zerosixteen.stackconnect.core.resources.google_play_is_temporarily_unavailable
import one.zerosixteen.stackconnect.core.resources.google_play_refused_access_to_this
import one.zerosixteen.stackconnect.core.resources.google_play_refused_access_to_this_037b
import one.zerosixteen.stackconnect.core.resources.google_play_refused_access_to_this_f27b
import one.zerosixteen.stackconnect.core.resources.google_play_rejected_this_change_nothing
import one.zerosixteen.stackconnect.core.resources.google_play_rejected_this_reply_replies
import one.zerosixteen.stackconnect.core.resources.google_play_requires_these_changes_to_be
import one.zerosixteen.stackconnect.core.resources.google_play_returned_an_unexpected
import one.zerosixteen.stackconnect.core.resources.google_play_returned_an_unexpected_error
import one.zerosixteen.stackconnect.core.resources.google_plays_api_quota_for_this_account
import one.zerosixteen.stackconnect.core.resources.something_went_wrong_while_talking_to
import one.zerosixteen.stackconnect.core.resources.the_developer_id_must_be_the_number_from
import one.zerosixteen.stackconnect.core.resources.the_google_account_cant_access_this_app
import one.zerosixteen.stackconnect.core.resources.the_service_account_key_is_invalid
import one.zerosixteen.stackconnect.core.resources.the_signed_in_google_account_cant_access
import one.zerosixteen.stackconnect.core.resources.this_person_already_has_access_to_this
import one.zerosixteen.stackconnect.core.resources.this_review_is_no_longer_available_on
import one.zerosixteen.stackconnect.core.resources.this_service_account_cant_access_this
import one.zerosixteen.stackconnect.core.resources.this_user_or_app_access_is_no_longer_on
import one.zerosixteen.stackconnect.core.resources.to_manage_users_the_google_account_needs
import one.zerosixteen.stackconnect.core.resources.to_manage_users_the_signed_in_google
import one.zerosixteen.stackconnect.core.resources.to_manage_users_this_service_account

/** What the app was doing: the same status means different things. */
enum class PlayOperation(internal val technicalName: String) {
    GENERAL("general (apps, reviews, package check)"),
    APP_CONTENT_READ("edits (read)"),
    REPLY_TO_REVIEW("reviews.reply"),
    RELEASE_CHANGE("edits.commit (release change)"),
    USERS("developers.users.list"),
    INVITE_USER("developers.users.create"),
    USER_CHANGE("developers.users (change)"),
    ;

    internal val isUsers: Boolean get() = this == USERS || this == INVITE_USER || this == USER_CHANGE
}

/** Who asks Google, so the text names who needs the permission. */
sealed interface PlayCaller {
    data object ServiceAccount : PlayCaller

    /** [email] is `null` when it is not known. */
    data class GoogleLogin(val email: String?) : PlayCaller

    companion object {
        fun of(authMethod: AccountAuthMethod, email: String? = null): PlayCaller =
            if (authMethod == AccountAuthMethod.GOOGLE_SIGN_IN) GoogleLogin(email?.trim()?.ifEmpty { null }) else ServiceAccount
    }
}

/** Turns the answers of the Google Play Developer API into words that say what to do. */
object PlayErrors {
    /** Google cuts longer replies. */
    const val REPLY_LIMIT = 350

    private const val QUOTA_EXPLANATION = "; this is a Google Play API quota/rate limit"
    private val localRejections = listOf("local validation failed", "request not sent to Google", "nothing was sent to Google")

    fun text(
        error: AppError,
        operation: PlayOperation = PlayOperation.GENERAL,
        caller: PlayCaller = PlayCaller.ServiceAccount,
    ): ErrorText = when (error) {
        is AppError.Offline, is AppError.Validation, is AppError.Storage, is AppError.Unknown -> error.text

        is AppError.Network -> ErrorText(UiText.of(Res.string.couldnt_reach_google_play_check_your))

        is AppError.Unauthorized -> unauthorized(error, operation, caller)

        // Whatever the operation: never a permission or a wrong developer id.
        is AppError.RateLimited -> ErrorText(
            UiText.of(Res.string.google_plays_api_quota_for_this_account),
            quotaMessage(error.detail),
        )

        is AppError.Forbidden -> http(403, error.detail, operation, caller)

        is AppError.NotFound -> http(404, error.detail, operation, caller)

        is AppError.Server -> http(error.status, error.detail, operation, caller)

        is AppError.InvalidResponse -> ErrorText(UiText.of(Res.string.google_play_returned_an_unexpected))

        is AppError.Unsupported -> ErrorText(UiText.of(Res.string.google_play_doesnt_support_this_action))

        is AppError.Refused -> if (error.reason in appStoreOnly) {
            ErrorText(UiText.of(Res.string.something_went_wrong_while_talking_to))
        } else {
            error.text
        }
    }

    private val appStoreOnly =
        setOf(Reason.PENDING_AGREEMENTS, Reason.SUBMISSION_NOT_REMOVABLE, Reason.APPLE_SESSION_EXPIRED, Reason.TOO_MANY_WEBHOOKS)

    /** Offer to correct the developer id: Google found none, or this caller cannot enter it. */
    fun asksForDeveloperId(error: AppError): Boolean = when (error) {
        is AppError.NotFound, is AppError.Forbidden -> true
        is AppError.Unauthorized -> error.detail?.contains("cannot access the developer account", ignoreCase = true) == true
        else -> false
    }

    /** The core refused the input: Google was never asked. */
    fun isLocalRejection(message: String?): Boolean = message != null && localRejections.any { message.contains(it, ignoreCase = true) }

    /** What Google wrote, without the explanation the core adds after it. */
    fun quotaMessage(coreMessage: String?): String? = coreMessage
        ?.trim()
        ?.substringBefore(QUOTA_EXPLANATION)
        ?.trim()
        ?.ifEmpty { null }

    private fun unauthorized(error: AppError.Unauthorized, operation: PlayOperation, caller: PlayCaller): ErrorText = ErrorText(
        when {
            error.isUnusable -> UiText.of(Res.string.the_service_account_key_is_invalid)

            operation.isUsers -> when (caller) {
                PlayCaller.ServiceAccount -> UiText.of(Res.string.to_manage_users_this_service_account)

                is PlayCaller.GoogleLogin -> caller.email?.let {
                    UiText.of(Res.string.to_manage_users_the_google_account_needs, it)
                } ?: UiText.of(Res.string.to_manage_users_the_signed_in_google)
            }

            else -> when (caller) {
                PlayCaller.ServiceAccount -> UiText.of(Res.string.google_play_denied_access_to_this)

                is PlayCaller.GoogleLogin -> caller.email?.let { UiText.of(Res.string.google_play_denied_access_to_the_google, it) }
                    ?: UiText.of(Res.string.google_play_denied_access_to_the_signed)
            }
        },
        // About the inside of the key: nobody can act on it.
        if (error.isUnusable) null else ServerErrorBody.read(error.detail).readable,
    )

    private fun http(status: Int, message: String?, operation: PlayOperation, caller: PlayCaller): ErrorText {
        val detail = ServerErrorBody.read(message).readable
        return when {
            operation == PlayOperation.RELEASE_CHANGE -> releaseChange(status, message.orEmpty().lowercase(), detail, caller)
            operation == PlayOperation.INVITE_USER && status == 400 -> refusedInvite(message.orEmpty(), detail)
            operation.isUsers && status == 404 && isLocalRejection(message) -> ErrorText(invalidDeveloperId, detail)
            operation.isUsers -> ErrorText(statusText(status, operation, caller), detail)
            else -> ErrorText(statusText(status, operation, caller))
        }
    }

    val invalidDeveloperId: UiText
        get() = UiText.of(Res.string.the_developer_id_must_be_the_number_from)

    private fun releaseChange(status: Int, message: String, detail: String?, caller: PlayCaller): ErrorText = when {
        listOf("changesnotsentforreview", "not be sent for review", "must not be sent").any { it in message } -> {
            ErrorText(UiText.of(Res.string.google_play_requires_these_changes_to_be))
        }

        listOf("in review", "in_review", "being reviewed").any { it in message } -> {
            ErrorText(UiText.of(Res.string.another_change_to_this_app_is_in_review))
        }

        status in setOf(400, 409, 412, 422) -> {
            ErrorText(UiText.of(Res.string.google_play_rejected_this_change_nothing), detail)
        }

        else -> {
            ErrorText(statusText(status, PlayOperation.RELEASE_CHANGE, caller))
        }
    }

    private fun refusedInvite(message: String, detail: String?): ErrorText {
        val lower = message.lowercase()
        val isNoGoogleAccount = !isLocalRejection(message) && listOf("google account", "not a valid", "invalid email").any { it in lower }
        return if (isNoGoogleAccount) {
            ErrorText(UiText.of(Res.string.google_play_can_only_invite_google))
        } else {
            ErrorText(UiText.of(Res.string.google_play_couldnt_send_this_invitation), detail)
        }
    }

    @Suppress("CyclomaticComplexMethod")
    private fun statusText(status: Int, operation: PlayOperation, caller: PlayCaller): UiText = when {
        status == 400 && operation == PlayOperation.REPLY_TO_REVIEW -> {
            UiText.of(Res.string.google_play_rejected_this_reply_replies, REPLY_LIMIT)
        }

        status == 404 -> {
            notFound(operation)
        }

        status == 409 && operation == PlayOperation.INVITE_USER -> {
            UiText.of(Res.string.this_person_already_has_access_to_this)
        }

        status == 403 && operation.isUsers -> {
            developerAccountRefused(caller)
        }

        status == 403 -> {
            appRefused(caller)
        }

        status in 500..599 -> {
            UiText.of(Res.string.google_play_is_temporarily_unavailable)
        }

        else -> {
            UiText.of(Res.string.google_play_returned_an_unexpected_error, status)
        }
    }

    private fun notFound(operation: PlayOperation): UiText = when (operation) {
        PlayOperation.USER_CHANGE -> {
            UiText.of(Res.string.this_user_or_app_access_is_no_longer_on)
        }

        PlayOperation.USERS, PlayOperation.INVITE_USER -> {
            UiText.of(Res.string.google_play_found_no_developer_account)
        }

        PlayOperation.REPLY_TO_REVIEW -> {
            UiText.of(Res.string.this_review_is_no_longer_available_on)
        }

        PlayOperation.APP_CONTENT_READ, PlayOperation.RELEASE_CHANGE -> {
            UiText.of(Res.string.google_play_couldnt_load_this)
        }

        PlayOperation.GENERAL -> {
            UiText.of(Res.string.google_play_found_no_app_with_this)
        }
    }

    private fun developerAccountRefused(caller: PlayCaller): UiText = when (caller) {
        PlayCaller.ServiceAccount -> UiText.of(Res.string.google_play_refused_access_to_this_f27b)

        is PlayCaller.GoogleLogin -> caller.email?.let {
            UiText.of(Res.string.google_play_refused_access_to_this, it)
        } ?: UiText.of(Res.string.google_play_refused_access_to_this_037b)
    }

    private fun appRefused(caller: PlayCaller): UiText = when (caller) {
        PlayCaller.ServiceAccount -> UiText.of(Res.string.this_service_account_cant_access_this)

        is PlayCaller.GoogleLogin -> caller.email?.let {
            UiText.of(Res.string.the_google_account_cant_access_this_app, it)
        } ?: UiText.of(Res.string.the_signed_in_google_account_cant_access)
    }
}
