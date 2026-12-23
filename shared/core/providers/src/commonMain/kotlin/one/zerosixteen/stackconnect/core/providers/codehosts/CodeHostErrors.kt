package one.zerosixteen.stackconnect.core.providers.codehosts

import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.AppError.Refused.Reason
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.providers.errors.ErrorText
import one.zerosixteen.stackconnect.core.providers.errors.text
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_code_host_not_available
import one.zerosixteen.stackconnect.core.resources.answered_with_an_error_try_again_later
import one.zerosixteen.stackconnect.core.resources.asked_to_slow_down_try_again_in_a_few
import one.zerosixteen.stackconnect.core.resources.asked_to_slow_down_try_again_in_min
import one.zerosixteen.stackconnect.core.resources.azure_devops_doesnt_let_you_approve_a
import one.zerosixteen.stackconnect.core.resources.code_merge_error_head_changed
import one.zerosixteen.stackconnect.core.resources.code_merge_error_queued
import one.zerosixteen.stackconnect.core.resources.code_merge_error_still_processing
import one.zerosixteen.stackconnect.core.resources.code_new_tag_already_exists
import one.zerosixteen.stackconnect.core.resources.code_new_tag_blocked_azure
import one.zerosixteen.stackconnect.core.resources.code_new_tag_blocked_github
import one.zerosixteen.stackconnect.core.resources.code_new_tag_rejected
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_error_not_applied
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_error_rejected
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_error_rejected_message
import one.zerosixteen.stackconnect.core.resources.code_review_error_head_changed
import one.zerosixteen.stackconnect.core.resources.code_review_error_rejected
import one.zerosixteen.stackconnect.core.resources.code_review_error_rejected_with_message
import one.zerosixteen.stackconnect.core.resources.code_write_error_rejected
import one.zerosixteen.stackconnect.core.resources.couldnt_reach_try_again
import one.zerosixteen.stackconnect.core.resources.didnt_accept_this_token_check_that_its
import one.zerosixteen.stackconnect.core.resources.gitlab_doesnt_let_you_approve_your_own
import one.zerosixteen.stackconnect.core.resources.no_azure_devops_organization_with_this
import one.zerosixteen.stackconnect.core.resources.no_gitlab_instance_answered_at_this
import one.zerosixteen.stackconnect.core.resources.refused_the_webhook_try_again_later
import one.zerosixteen.stackconnect.core.resources.sent_an_answer_stackconnect_couldnt_read
import one.zerosixteen.stackconnect.core.resources.this_repository_isnt_reachable_anymore
import one.zerosixteen.stackconnect.core.resources.this_token_is_missing_a_permission_give
import one.zerosixteen.stackconnect.core.resources.this_token_is_missing_a_permission_give_5fdb
import one.zerosixteen.stackconnect.core.resources.your_azure_devops_account_cant_approve
import one.zerosixteen.stackconnect.core.resources.your_gitlab_account_cant_approve_this
import one.zerosixteen.stackconnect.core.resources.youre_offline_connect_to_the_internet
import kotlin.math.ceil
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.DurationUnit

/** Turns the answers of a code host into words that say what to do. */
class CodeHostErrors(private val host: CodeHostKind) {
    /** Where the call was made changes what "not found" means. */
    enum class Operation {
        /** Checking a token: the address or the organization may be wrong. */
        CONNECT,
        READ,

        /** Restarting, cancelling or starting a run. */
        CHANGE_RUN,

        /** Creating a tag or a release. */
        CREATE_TAG,

        /** Comments, reviews and issues. */
        REVIEW,
        MERGE,
        SETTINGS,
        APPROVE,
        WEBHOOK,
    }

    fun text(error: AppError, operation: Operation = Operation.READ): ErrorText = ErrorText(title(error, operation))

    @Suppress("CyclomaticComplexMethod")
    private fun title(error: AppError, operation: Operation): UiText = when (error) {
        is AppError.Offline -> {
            UiText.of(Res.string.youre_offline_connect_to_the_internet)
        }

        is AppError.Network -> {
            UiText.of(Res.string.couldnt_reach_try_again, host.displayName)
        }

        is AppError.Unauthorized -> {
            UiText.of(Res.string.didnt_accept_this_token_check_that_its, host.displayName)
        }

        is AppError.Forbidden -> {
            missingScope
        }

        is AppError.NotFound -> {
            notFound(operation)
        }

        is AppError.RateLimited -> {
            error.retryAfter?.takeIf { it.isPositive() }?.let { wait ->
                UiText.of(Res.string.asked_to_slow_down_try_again_in_min, host.displayName, wait.coerceAtLeast(1.minutes).roundedUpMinutes)
            } ?: UiText.of(Res.string.asked_to_slow_down_try_again_in_a_few, host.displayName)
        }

        is AppError.Server -> {
            if (operation == Operation.CHANGE_RUN && error.status in clientErrors) {
                rejected
            } else {
                UiText.of(Res.string.answered_with_an_error_try_again_later, host.displayName, error.status)
            }
        }

        is AppError.InvalidResponse -> {
            UiText.of(Res.string.sent_an_answer_stackconnect_couldnt_read, host.displayName)
        }

        is AppError.Refused -> {
            refused(error, operation)
        }

        is AppError.Validation -> {
            if (operation == Operation.CHANGE_RUN) rejected else error.sharedText
        }

        is AppError.Unsupported, is AppError.Storage, is AppError.Unknown -> {
            error.sharedText
        }
    }

    @Suppress("CyclomaticComplexMethod")
    private fun refused(error: AppError.Refused, operation: Operation): UiText = when (error.reason) {
        Reason.SCOPE_MISSING -> {
            missingScope
        }

        Reason.HOST_NOT_AVAILABLE -> {
            UiText.of(Res.string.android_code_host_not_available, host.displayName)
        }

        Reason.HOST_NOT_FOUND -> {
            notFound(Operation.CONNECT)
        }

        Reason.REJECTED -> {
            rejected(error.detail?.takeIf { it.isNotBlank() }, operation)
        }

        Reason.DUPLICATE_NAME -> {
            UiText.of(Res.string.code_new_tag_already_exists)
        }

        Reason.BLOCKED_BY_RULE -> {
            if (host == CodeHostKind.AZURE_DEV_OPS) {
                UiText.of(Res.string.code_new_tag_blocked_azure)
            } else {
                UiText.of(Res.string.code_new_tag_blocked_github)
            }
        }

        Reason.HEAD_CHANGED -> {
            UiText.of(
                if (operation ==
                    Operation.MERGE
                ) {
                    Res.string.code_merge_error_head_changed
                } else {
                    Res.string.code_review_error_head_changed
                },
            )
        }

        Reason.MERGE_STILL_PROCESSING -> {
            UiText.of(Res.string.code_merge_error_still_processing, host.displayName)
        }

        Reason.MERGE_QUEUED -> {
            UiText.of(Res.string.code_merge_error_queued, host.displayName)
        }

        Reason.NOT_APPLIED -> {
            UiText.of(Res.string.code_repo_settings_error_not_applied, host.displayName)
        }

        Reason.SELF_APPROVAL_NOT_ALLOWED -> {
            UiText.of(
                if (host == CodeHostKind.AZURE_DEV_OPS) {
                    Res.string.azure_devops_doesnt_let_you_approve_a
                } else {
                    Res.string.gitlab_doesnt_let_you_approve_your_own
                },
            )
        }

        Reason.NOT_AN_APPROVER -> {
            UiText.of(
                if (host == CodeHostKind.AZURE_DEV_OPS) {
                    Res.string.your_azure_devops_account_cant_approve
                } else {
                    Res.string.your_gitlab_account_cant_approve_this
                },
            )
        }

        else -> {
            error.sharedText
        }
    }

    /** What the host said is worth more than any words of the app. */
    private fun rejected(message: String?, operation: Operation): UiText = when (operation) {
        Operation.CHANGE_RUN -> {
            rejected
        }

        Operation.SETTINGS -> {
            message?.let { UiText.of(Res.string.code_repo_settings_error_rejected_message, host.displayName, it) }
                ?: UiText.of(Res.string.code_repo_settings_error_rejected, host.displayName)
        }

        Operation.CREATE_TAG -> {
            message?.let(UiText::Plain) ?: UiText.of(Res.string.code_new_tag_rejected, host.displayName)
        }

        Operation.WEBHOOK -> {
            UiText.of(Res.string.refused_the_webhook_try_again_later, host.displayName)
        }

        Operation.REVIEW, Operation.MERGE -> {
            message?.let { UiText.of(Res.string.code_review_error_rejected_with_message, host.displayName, it) }
                ?: UiText.of(Res.string.code_review_error_rejected, host.displayName)
        }

        Operation.CONNECT, Operation.READ, Operation.APPROVE -> {
            message?.let(UiText::Plain) ?: UiText.of(Res.string.code_new_tag_rejected, host.displayName)
        }
    }

    private val rejected: UiText get() = UiText.of(Res.string.code_write_error_rejected, host.displayName)

    private val missingScope: UiText
        get() = if (host == CodeHostKind.AZURE_DEV_OPS) {
            UiText.of(Res.string.this_token_is_missing_a_permission_give_5fdb)
        } else {
            UiText.of(Res.string.this_token_is_missing_a_permission_give)
        }

    private fun notFound(operation: Operation): UiText = when {
        operation == Operation.CONNECT && host == CodeHostKind.AZURE_DEV_OPS -> {
            UiText.of(Res.string.no_azure_devops_organization_with_this)
        }

        operation == Operation.CONNECT && host == CodeHostKind.GITLAB -> {
            UiText.of(Res.string.no_gitlab_instance_answered_at_this)
        }

        else -> {
            UiText.of(Res.string.this_repository_isnt_reachable_anymore)
        }
    }

    private val Duration.roundedUpMinutes: Int get() = ceil(toDouble(DurationUnit.MINUTES)).toInt()

    private companion object {
        val clientErrors = 400..499
    }
}

private val AppError.sharedText: UiText get() = text.title
