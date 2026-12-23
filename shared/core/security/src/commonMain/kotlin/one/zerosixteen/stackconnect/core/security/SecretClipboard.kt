package one.zerosixteen.stackconnect.core.security

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Copies what should not stay around: one-time codes and stored credentials. */
interface SecretClipboard {
    /** Whether the system tells the user that something was copied. If not, the screen does. */
    val confirmsCopies: Boolean

    /**
     * Copies [text] without a preview of it, and empties the clipboard after [clearAfter]. That is a best effort: the
     * system decides when an app in the background runs.
     */
    fun copy(text: String, clearAfter: Duration)

    companion object {
        val CODE_LIFETIME = 60.seconds
        val CREDENTIAL_LIFETIME = 120.seconds
    }
}
