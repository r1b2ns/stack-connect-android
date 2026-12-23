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

    /**
     * The credentials are wrong, expired or revoked, or the service does not let them in at all. With
     * [isUnusable] the key file or the password itself cannot be used, so asking again will not help.
     */
    class Unauthorized(val detail: String? = null, val isUnusable: Boolean = false) : AppError(detail)

    /** The credentials are right but do not allow this. */
    class Forbidden(val detail: String? = null) : AppError(detail)

    class NotFound(val detail: String? = null) : AppError(detail)

    class RateLimited(val retryAfter: Duration? = null, val detail: String? = null) : AppError("rate limited")

    class Server(val status: Int, val code: String? = null, val detail: String? = null) : AppError(detail)

    /** The service answered something this version of the app cannot read. */
    class InvalidResponse(val detail: String? = null, cause: Throwable? = null) : AppError(detail, cause)

    /** The service has no such operation. */
    class Unsupported(val detail: String? = null) : AppError(detail)

    /**
     * Refused for a [reason] the app explains or acts on by itself. [link] is the page that solves it and
     * [requiredScope] the Google permission that is missing, when the service names them.
     */
    class Refused(
        val reason: Reason,
        val detail: String? = null,
        val link: String? = null,
        val requiredScope: String? = null,
    ) : AppError(detail) {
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

            /** The Google Cloud project has this API turned off. */
            API_DISABLED,

            /** The Google sign-in has to grant one more permission. */
            SCOPE_MISSING,

            /** A policy of the Google organization forbids it. */
            ORGANIZATION_POLICY,

            /** Someone else changed it since it was read: load it again and repeat the change. */
            CHANGED_ELSEWHERE,

            /** A change was sent and its answer never came: it may have been made. Read again before repeating it. */
            RESULT_UNKNOWN,

            /** The service no longer keeps this version. */
            VERSION_EXPIRED,

            DUPLICATE_NAME,

            /** The Firebase project is not linked to Google Analytics. */
            NO_ANALYTICS_PROPERTY,

            /** The Google login has to sign in again. */
            GOOGLE_SESSION_EXPIRED,

            /** Nothing is stored to sign in with: the account has to be connected again. */
            MISSING_CREDENTIALS,

            /** What the user shared or allowed in this app excludes it; the service was not asked. */
            NOT_ALLOWED_BY_ACCOUNT,

            /** Turned off in this version of the app. */
            FEATURE_OFF,

            // Code hosts.

            /** The account is of a host only a newer version of the app knows: nothing was sent. */
            HOST_NOT_AVAILABLE,

            /** No server of this host answers at the address, or the organization does not exist. */
            HOST_NOT_FOUND,

            /** The organization wants the token authorized for single sign-on: the link is where to do it. */
            SINGLE_SIGN_ON_REQUIRED,

            /** The host did not take the change as it stands; the detail is what it said. */
            REJECTED,

            /** A rule of the repository forbids it (a ruleset, a protected tag). */
            BLOCKED_BY_RULE,

            /** Nobody approves or rejects their own pull request. */
            OWN_PULL_REQUEST,

            /** The branch has commits the person did not see: load the pull request again. */
            HEAD_CHANGED,

            /** This server cannot merge while bypassing the rules. Nothing was merged. */
            BYPASS_UNSUPPORTED,

            /** The host took the merge and has not finished it: load the pull request again later. */
            MERGE_STILL_PROCESSING,

            /** The pull request went to the merge queue. */
            MERGE_QUEUED,

            /** The person's role in the repository does not allow it. */
            NOT_ADMIN,

            /** The plan of the repository does not include it. */
            PLAN_REQUIRED,

            /** The host answered that all is well and kept the old value. */
            NOT_APPLIED,

            /** The environment does not let who started a run approve it. */
            SELF_APPROVAL_NOT_ALLOWED,

            /** The person is not an approver of the environment. */
            NOT_AN_APPROVER,
        }
    }

    /** Refused before the call: an input is missing or malformed. */
    class Validation(val field: String? = null, val detail: String? = null) : AppError(detail)

    /** The database, the preferences or the secret store could not be read or written. */
    class Storage(cause: Throwable? = null) : AppError("storage", cause)

    class Unknown(cause: Throwable? = null) : AppError(cause?.message, cause)
}

fun Throwable.toAppError(): AppError = this as? AppError ?: AppError.Unknown(this)
