package one.zerosixteen.stackconnect.core.push.relay

import one.zerosixteen.stackconnect.core.common.AppError

/**
 * Why a call to the push service failed. [category] is a fixed word for the log and the analytics; with [isRetryable] the
 * same call can work later as it is.
 */
sealed class RelayError(val category: String, val isRetryable: Boolean = false, cause: Throwable? = null) :
    Exception(category, cause) {
    /** This build has no address of the push service: nothing was sent. */
    class NotConfigured : RelayError("not_configured")

    /** The device never registered, or its identity cannot be read now. */
    class NotRegistered : RelayError("not_registered")

    /** The push service no longer knows this device. */
    class Unauthorized : RelayError("unauthorized")

    class NotFound : RelayError("not_found")

    /** The push service does not do this yet (Android turned off, a host it does not know). */
    class NotSupported : RelayError("not_supported")

    class RateLimited : RelayError("rate_limited", isRetryable = true)

    class Rejected(val status: Int) : RelayError("rejected_$status")

    class Server(val status: Int) : RelayError("server_$status", isRetryable = true)

    class Offline : RelayError("offline", isRetryable = true)

    class Network(cause: Throwable? = null) : RelayError("network", isRetryable = true, cause)

    class InvalidResponse : RelayError("invalid_response")

    /** Google Play could not prove, or the push service did not accept, that this is a genuine copy on a genuine device. */
    class AttestationFailed : RelayError("attestation_failed", isRetryable = true)

    companion object {
        fun ofStatus(status: Int): RelayError? = when (status) {
            in 200..299 -> null
            401 -> Unauthorized()
            404 -> NotFound()
            429 -> RateLimited()
            501 -> NotSupported()
            in 400..499 -> Rejected(status)
            else -> Server(status)
        }
    }
}

fun Throwable.toRelayError(): RelayError = when (this) {
    is RelayError -> this
    is AppError.Offline -> RelayError.Offline()
    else -> RelayError.Network(this)
}
