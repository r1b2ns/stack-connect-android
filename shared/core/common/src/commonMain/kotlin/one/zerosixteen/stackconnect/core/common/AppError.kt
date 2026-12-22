package one.zerosixteen.stackconnect.core.common

import kotlin.time.Duration

/**
 * Why an operation failed, in terms the app acts on. Services map their own failures to one of these; the text
 * shown to the user comes from resources, never from [message].
 */
sealed class AppError(message: String?, cause: Throwable? = null) : Exception(message, cause) {
    /** No validated connection: the call was not made. */
    class Offline : AppError("offline")

    /** The call was made and never got an answer. */
    class Network(cause: Throwable? = null) : AppError("network", cause)

    /** The credentials are wrong, expired or revoked. */
    class Unauthorized(val detail: String? = null) : AppError(detail)

    /** The credentials are right but do not allow this. */
    class Forbidden(val detail: String? = null) : AppError(detail)

    class NotFound(val detail: String? = null) : AppError(detail)

    class RateLimited(val retryAfter: Duration? = null) : AppError("rate limited")

    class Server(val status: Int, val code: String? = null, val detail: String? = null) : AppError(detail)

    /** Refused for a [reason] the app explains or acts on by itself. */
    class Refused(val reason: Reason, val detail: String? = null) : AppError(detail) {
        enum class Reason {
            /** The Account Holder has an agreement to accept. */
            PENDING_AGREEMENTS,

            /** The Apple ID has to sign in again. */
            APPLE_SESSION_EXPIRED,

            /** The API cannot clear this review submission, only the website can. */
            SUBMISSION_NOT_REMOVABLE,

            /** The release changed since it was read: reload the track. */
            RELEASE_CHANGED,

            /** The app already has as many webhooks as App Store Connect allows. */
            TOO_MANY_WEBHOOKS,
        }
    }

    /** Refused before the call: an input is missing or malformed. */
    class Validation(val field: String? = null, val detail: String? = null) : AppError(detail)

    /** The database, the preferences or the secret store could not be read or written. */
    class Storage(cause: Throwable? = null) : AppError("storage", cause)

    class Unknown(cause: Throwable? = null) : AppError(cause?.message, cause)
}

fun Throwable.toAppError(): AppError = this as? AppError ?: AppError.Unknown(this)
