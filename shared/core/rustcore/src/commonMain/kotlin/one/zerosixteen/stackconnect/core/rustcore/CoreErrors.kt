package one.zerosixteen.stackconnect.core.rustcore

import io.github.r1b2ns.stackcore.CodeHostException
import io.github.r1b2ns.stackcore.GoogleApiException
import io.github.r1b2ns.stackcore.GoogleRefusal
import io.github.r1b2ns.stackcore.GoogleRefusalReason
import io.github.r1b2ns.stackcore.StackException
import io.github.r1b2ns.stackcore.WebhookErrorReason
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.AppError.Refused.Reason
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.outcomeOf
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Calls the core; its failures come back in the app's terms. */
inline fun <T> coreOutcomeOf(block: () -> T): Outcome<T> = outcomeOf {
    try {
        block()
    } catch (error: StackException) {
        throw error.toAppError()
    } catch (error: GoogleApiException) {
        throw error.toAppError()
    } catch (error: CodeHostException) {
        throw error.toAppError()
    }
}

fun StackException.toAppError(): AppError = when (this) {
    is StackException.InvalidCredentials -> AppError.Unauthorized(detail, isUnusable = true)
    is StackException.Auth -> AppError.Unauthorized(detail)
    is StackException.SessionExpired -> AppError.Refused(Reason.APPLE_SESSION_EXPIRED, detail)
    is StackException.PendingAgreements -> AppError.Refused(Reason.PENDING_AGREEMENTS, detail)
    is StackException.SubmissionNotRemovable -> AppError.Refused(Reason.SUBMISSION_NOT_REMOVABLE, detail)
    is StackException.ReleaseNotFound -> AppError.Refused(Reason.RELEASE_CHANGED, detail)
    is StackException.Network -> AppError.Network(this)
    is StackException.Http -> httpError(status.toInt(), detail)
    is StackException.Webhook -> webhookError(reason, status.toInt(), detail)
    is StackException.Decode -> AppError.InvalidResponse(detail, this)
    is StackException.Unsupported -> AppError.Unsupported(detail)
}

private fun httpError(status: Int, detail: String): AppError = when (status) {
    401 -> AppError.Unauthorized(detail)
    403 -> AppError.Forbidden(detail)
    404 -> AppError.NotFound(detail)
    429 -> AppError.RateLimited(retryAfter(detail), detail)
    else -> AppError.Server(status, detail = detail)
}

/** The core appends the header of the answer to its message. */
private fun retryAfter(detail: String): Duration? =
    Regex("""Retry-After: (\d+) s""")
        .find(detail)
        ?.groupValues
        ?.get(1)
        ?.toLongOrNull()
        ?.seconds

fun GoogleApiException.toAppError(): AppError = when (this) {
    is GoogleApiException.Core -> error.toAppError()
    is GoogleApiException.Refused -> refusal.toAppError()
    is GoogleApiException.InvalidArgument -> AppError.Validation(detail = detail)
    is GoogleApiException.MissingEtag -> AppError.InvalidResponse("The template came without its version")
    is GoogleApiException.VersionExpired -> AppError.Refused(Reason.VERSION_EXPIRED, version)
    is GoogleApiException.DuplicateName -> AppError.Refused(Reason.DUPLICATE_NAME, name)
    is GoogleApiException.ConditionNotFound -> AppError.Refused(Reason.CHANGED_ELSEWHERE, name)
    is GoogleApiException.NoAnalyticsProperty -> AppError.Refused(Reason.NO_ANALYTICS_PROPERTY)
}

private fun GoogleRefusal.toAppError(): AppError {
    fun refused(reason: Reason) = AppError.Refused(reason, message, activationUrl, requiredScope)
    return when (reason) {
        GoogleRefusalReason.UNAUTHORIZED -> {
            AppError.Unauthorized(message)
        }

        GoogleRefusalReason.SCOPE_INSUFFICIENT -> {
            refused(Reason.SCOPE_MISSING)
        }

        GoogleRefusalReason.API_DISABLED -> {
            refused(Reason.API_DISABLED)
        }

        GoogleRefusalReason.PERMISSION_DENIED -> {
            AppError.Forbidden(message)
        }

        GoogleRefusalReason.ORGANIZATION_POLICY -> {
            refused(Reason.ORGANIZATION_POLICY)
        }

        GoogleRefusalReason.NOT_FOUND -> {
            AppError.NotFound(message)
        }

        GoogleRefusalReason.CONFLICT -> {
            refused(Reason.CHANGED_ELSEWHERE)
        }

        GoogleRefusalReason.RATE_LIMITED -> {
            AppError.RateLimited(retryAfterSecs?.toLong()?.seconds, message)
        }

        GoogleRefusalReason.INVALID_REQUEST, GoogleRefusalReason.SERVER_ERROR, GoogleRefusalReason.OTHER -> {
            AppError.Server(status.toInt(), googleReason ?: googleStatus, message)
        }
    }
}

private fun webhookError(reason: WebhookErrorReason, status: Int, detail: String): AppError = when (reason) {
    WebhookErrorReason.TOO_MANY_WEBHOOKS -> AppError.Refused(Reason.TOO_MANY_WEBHOOKS, detail)
    WebhookErrorReason.INVALID_ATTRIBUTE -> AppError.Validation(detail = detail)
    WebhookErrorReason.FORBIDDEN -> AppError.Forbidden(detail)
    WebhookErrorReason.UNAUTHORIZED -> AppError.Unauthorized(detail)
    WebhookErrorReason.NOT_FOUND -> AppError.NotFound(detail)
    WebhookErrorReason.RATE_LIMITED -> AppError.RateLimited(retryAfter(detail), detail)
    WebhookErrorReason.SERVER_ERROR -> AppError.Server(status, detail = detail)
}
