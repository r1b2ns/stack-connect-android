package one.zerosixteen.stackconnect.core.security

import one.zerosixteen.stackconnect.core.resources.UiText

/** How a check of the owner of the device ended. */
enum class OwnerCheck {
    SUCCESS,

    /** The user closed the prompt. */
    CANCELLED,

    /** Not recognized, too many tries, or nothing to check with. */
    FAILED,
}

/**
 * Asks who holds the device: fingerprint, face, or the PIN, pattern or password. Screens never call it: they go
 * through [AppLock], which knows that a prompt is not the user leaving the app.
 */
interface OwnerAuthenticator {
    /** Whether the device has a screen lock. The user can change that while the app runs, so ask each time. */
    val isAvailable: Boolean

    suspend fun authenticate(reason: UiText): OwnerCheck

    /** Opens the place where a screen lock is set. */
    fun openScreenLockSettings()
}

/** Where there is nothing to check with, as on the desktop: the app lock cannot be turned on. */
object NoOwnerAuthenticator : OwnerAuthenticator {
    override val isAvailable = false

    override suspend fun authenticate(reason: UiText) = OwnerCheck.FAILED

    override fun openScreenLockSettings() = Unit
}
