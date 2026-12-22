package one.zerosixteen.stackconnect.core.rustcore

import io.github.r1b2ns.stackcore.StackException
import io.github.r1b2ns.stackcore.WebhookErrorReason
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.AppError.Refused.Reason
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.outcomeOf

/** Calls the core; its failures come back in the app's terms. */
inline fun <T> coreOutcomeOf(block: () -> T): Outcome<T> = outcomeOf {
    try {
        block()
    } catch (error: StackException) {
        throw error.toAppError()
    }
}

fun StackException.toAppError(): AppError = when (this) {
    is StackException.InvalidCredentials -> AppError.Unauthorized(detail)
    is StackException.Auth -> AppError.Unauthorized(detail)
    is StackException.SessionExpired -> AppError.Refused(Reason.APPLE_SESSION_EXPIRED, detail)
    is StackException.PendingAgreements -> AppError.Refused(Reason.PENDING_AGREEMENTS, detail)
    is StackException.SubmissionNotRemovable -> AppError.Refused(Reason.SUBMISSION_NOT_REMOVABLE, detail)
    is StackException.ReleaseNotFound -> AppError.Refused(Reason.RELEASE_CHANGED, detail)
    is StackException.Network -> AppError.Network(this)
    is StackException.Http -> httpError(status.toInt(), detail)
    is StackException.Webhook -> webhookError(reason, status.toInt(), detail)
    is StackException.Decode -> AppError.Unknown(this)
    is StackException.Unsupported -> AppError.Unknown(this)
}

private fun httpError(status: Int, detail: String): AppError = when (status) {
    401 -> AppError.Unauthorized(detail)
    403 -> AppError.Forbidden(detail)
    404 -> AppError.NotFound(detail)
    429 -> AppError.RateLimited()
    else -> AppError.Server(status, detail = detail)
}

private fun webhookError(reason: WebhookErrorReason, status: Int, detail: String): AppError = when (reason) {
    WebhookErrorReason.TOO_MANY_WEBHOOKS -> AppError.Refused(Reason.TOO_MANY_WEBHOOKS, detail)
    WebhookErrorReason.INVALID_ATTRIBUTE -> AppError.Validation(detail = detail)
    WebhookErrorReason.FORBIDDEN -> AppError.Forbidden(detail)
    WebhookErrorReason.UNAUTHORIZED -> AppError.Unauthorized(detail)
    WebhookErrorReason.NOT_FOUND -> AppError.NotFound(detail)
    WebhookErrorReason.RATE_LIMITED -> AppError.RateLimited()
    WebhookErrorReason.SERVER_ERROR -> AppError.Server(status, detail = detail)
}
