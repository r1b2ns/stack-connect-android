package one.zerosixteen.stackconnect.core.providers.errors

import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.AppError.Refused.Reason
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.access_was_denied
import one.zerosixteen.stackconnect.core.resources.an_item_with_the_same_value_already
import one.zerosixteen.stackconnect.core.resources.android_code_host_single_sign_on
import one.zerosixteen.stackconnect.core.resources.android_result_unknown
import one.zerosixteen.stackconnect.core.resources.app_store_connect_has_agreements_waiting
import one.zerosixteen.stackconnect.core.resources.code_merge_error_bypass_unsupported
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_error_not_admin
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_error_plan
import one.zerosixteen.stackconnect.core.resources.code_review_error_head_changed
import one.zerosixteen.stackconnect.core.resources.code_review_error_own_pull_request
import one.zerosixteen.stackconnect.core.resources.couldnt_reach_the_server_check_your
import one.zerosixteen.stackconnect.core.resources.no_credentials_found_for_this_account_a55d
import one.zerosixteen.stackconnect.core.resources.no_google_analytics_property_linked_to
import one.zerosixteen.stackconnect.core.resources.no_internet_connection_this_action_isnt
import one.zerosixteen.stackconnect.core.resources.remote_config_history_expired_message
import one.zerosixteen.stackconnect.core.resources.something_went_wrong_try_again
import one.zerosixteen.stackconnect.core.resources.the_accounts_credentials_were_rejected
import one.zerosixteen.stackconnect.core.resources.the_item_wasnt_found_it_may_have_been
import one.zerosixteen.stackconnect.core.resources.the_request_failed_http
import one.zerosixteen.stackconnect.core.resources.the_server_didnt_accept_the_accounts
import one.zerosixteen.stackconnect.core.resources.the_server_returned_an_unexpected
import one.zerosixteen.stackconnect.core.resources.the_service_is_temporarily_unavailable
import one.zerosixteen.stackconnect.core.resources.this_action_isnt_supported
import one.zerosixteen.stackconnect.core.resources.this_app_already_has_10_webhooks_the
import one.zerosixteen.stackconnect.core.resources.this_change_conflicts_with_the_items
import one.zerosixteen.stackconnect.core.resources.this_needs_a_google_permission_you_didnt
import one.zerosixteen.stackconnect.core.resources.this_release_changed_on_google_play
import one.zerosixteen.stackconnect.core.resources.this_review_submission_cant_be_removed
import one.zerosixteen.stackconnect.core.resources.too_many_requests_wait_a_moment_and_try
import one.zerosixteen.stackconnect.core.resources.you_dont_have_permission_to_do_this
import one.zerosixteen.stackconnect.core.resources.your_apple_id_session_expired_sign_in
import one.zerosixteen.stackconnect.core.resources.your_google_sign_in_expired_or_was_16fd

/**
 * What to tell the user about a failure. [title] is one sentence that is enough alone; [detail] is what the service said
 * about it, in the language it said it.
 */
data class ErrorText(val title: UiText, val detail: String? = null) {
    companion object {
        /** What the service said, or [fallback] when nobody could read it. */
        internal fun ofServer(message: String?, fallback: UiText): ErrorText = when (val body = ServerErrorBody.read(message)) {
            is ServerErrorBody.Structured -> ErrorText(UiText.Plain(body.title), body.detail)
            is ServerErrorBody.PlainText -> ErrorText(UiText.Plain(body.text))
            ServerErrorBody.Unreadable -> ErrorText(fallback)
        }

        /** [lead] explains; what the service said goes below it, unless it was written for people. */
        internal fun ofLead(lead: UiText, message: String?): ErrorText = when (val body = ServerErrorBody.read(message)) {
            is ServerErrorBody.Structured -> ErrorText(UiText.Plain(body.title), body.detail)
            is ServerErrorBody.PlainText -> ErrorText(lead, body.text)
            ServerErrorBody.Unreadable -> ErrorText(lead)
        }
    }
}

/**
 * The text of a failure for any service. The screens of the App Store and of Google Play use [AppStoreErrors] and
 * [PlayErrors], which know what those services mean.
 */
val AppError.text: ErrorText
    get() = when (this) {
        is AppError.Offline -> ErrorText(UiText.of(Res.string.no_internet_connection_this_action_isnt))
        is AppError.Network -> ErrorText(UiText.of(Res.string.couldnt_reach_the_server_check_your))
        is AppError.Unauthorized -> unauthorizedText
        is AppError.Forbidden -> ErrorText.ofServer(detail, httpStatusText(403))
        is AppError.NotFound -> ErrorText.ofServer(detail, httpStatusText(404))
        is AppError.RateLimited -> ErrorText.ofServer(detail, httpStatusText(429))
        is AppError.Server -> ErrorText.ofServer(detail, httpStatusText(status))
        is AppError.InvalidResponse -> ErrorText(UiText.of(Res.string.the_server_returned_an_unexpected))
        is AppError.Unsupported -> ErrorText.ofLead(UiText.of(Res.string.this_action_isnt_supported), detail)
        is AppError.Refused -> refusedText
        is AppError.Validation -> ErrorText.ofServer(detail, genericErrorText)
        is AppError.Storage, is AppError.Unknown -> ErrorText(genericErrorText)
    }

internal val genericErrorText: UiText get() = UiText.of(Res.string.something_went_wrong_try_again)

private val AppError.Unauthorized.unauthorizedText: ErrorText
    get() = when {
        isUnusable -> ErrorText.ofLead(UiText.of(Res.string.the_accounts_credentials_were_rejected), detail)
        ServerErrorBody.read(detail) == ServerErrorBody.Unreadable -> ErrorText(httpStatusText(401))
        else -> ErrorText.ofLead(UiText.of(Res.string.access_was_denied), detail)
    }

@Suppress("CyclomaticComplexMethod")
private val AppError.Refused.refusedText: ErrorText
    get() = when (reason) {
        Reason.PENDING_AGREEMENTS -> ErrorText.ofLead(
            UiText.of(Res.string.app_store_connect_has_agreements_waiting),
            detail,
        )

        Reason.APPLE_SESSION_EXPIRED -> ErrorText(UiText.of(Res.string.your_apple_id_session_expired_sign_in))

        Reason.SUBMISSION_NOT_REMOVABLE -> ErrorText.ofLead(
            UiText.of(Res.string.this_review_submission_cant_be_removed),
            detail,
        )

        Reason.RELEASE_CHANGED -> ErrorText(UiText.of(Res.string.this_release_changed_on_google_play))

        Reason.TOO_MANY_WEBHOOKS -> ErrorText(
            UiText.of(Res.string.this_app_already_has_10_webhooks_the),
        )

        Reason.API_DISABLED, Reason.ORGANIZATION_POLICY, Reason.NOT_ALLOWED_BY_ACCOUNT -> ErrorText.ofServer(detail, httpStatusText(403))

        Reason.SCOPE_MISSING -> ErrorText(UiText.of(Res.string.this_needs_a_google_permission_you_didnt))

        Reason.CHANGED_ELSEWHERE -> ErrorText(httpStatusText(409))

        Reason.RESULT_UNKNOWN -> ErrorText(UiText.of(Res.string.android_result_unknown))

        Reason.VERSION_EXPIRED -> ErrorText(UiText.of(Res.string.remote_config_history_expired_message))

        Reason.DUPLICATE_NAME -> ErrorText(UiText.of(Res.string.an_item_with_the_same_value_already))

        Reason.NO_ANALYTICS_PROPERTY -> ErrorText(UiText.of(Res.string.no_google_analytics_property_linked_to))

        Reason.GOOGLE_SESSION_EXPIRED -> ErrorText(
            UiText.of(Res.string.your_google_sign_in_expired_or_was_16fd),
        )

        Reason.MISSING_CREDENTIALS -> ErrorText(UiText.of(Res.string.no_credentials_found_for_this_account_a55d))

        Reason.FEATURE_OFF, Reason.HOST_NOT_AVAILABLE -> ErrorText(UiText.of(Res.string.this_action_isnt_supported))

        // Code hosts: `CodeHostErrors` knows the host and says more.

        Reason.HOST_NOT_FOUND -> ErrorText(UiText.of(Res.string.couldnt_reach_the_server_check_your))

        Reason.SINGLE_SIGN_ON_REQUIRED -> ErrorText(UiText.of(Res.string.android_code_host_single_sign_on))

        Reason.REJECTED, Reason.MERGE_STILL_PROCESSING, Reason.MERGE_QUEUED, Reason.NOT_APPLIED -> ErrorText.ofServer(
            detail,
            genericErrorText,
        )

        Reason.BLOCKED_BY_RULE, Reason.SELF_APPROVAL_NOT_ALLOWED, Reason.NOT_AN_APPROVER -> ErrorText.ofServer(detail, httpStatusText(403))

        Reason.OWN_PULL_REQUEST -> ErrorText(UiText.of(Res.string.code_review_error_own_pull_request))

        Reason.HEAD_CHANGED -> ErrorText(UiText.of(Res.string.code_review_error_head_changed))

        Reason.BYPASS_UNSUPPORTED -> ErrorText(UiText.of(Res.string.code_merge_error_bypass_unsupported))

        Reason.NOT_ADMIN -> ErrorText(UiText.of(Res.string.code_repo_settings_error_not_admin))

        Reason.PLAN_REQUIRED -> ErrorText(UiText.of(Res.string.code_repo_settings_error_plan))
    }

internal fun httpStatusText(status: Int): UiText = when (status) {
    401 -> UiText.of(Res.string.the_server_didnt_accept_the_accounts)
    403 -> UiText.of(Res.string.you_dont_have_permission_to_do_this)
    404 -> UiText.of(Res.string.the_item_wasnt_found_it_may_have_been)
    409 -> UiText.of(Res.string.this_change_conflicts_with_the_items)
    429 -> UiText.of(Res.string.too_many_requests_wait_a_moment_and_try)
    in 500..599 -> UiText.of(Res.string.the_service_is_temporarily_unavailable)
    else -> UiText.of(Res.string.the_request_failed_http, status)
}
