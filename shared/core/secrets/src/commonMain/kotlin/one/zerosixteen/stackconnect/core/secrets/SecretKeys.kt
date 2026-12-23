package one.zerosixteen.stackconnect.core.secrets

/** Names of the stored secrets, the same as on iOS. */
object SecretKeys {
    const val AUTHENTICATOR_PREFIX = "otp."
    private const val APPLE_SESSION_PREFIX = "appleSession."
    private const val APPLE_PASSWORD_PREFIX = "applePassword."
    private const val GOOGLE_LOGIN_PREFIX = "googleLogin."

    /** What belongs to a login that several accounts can share. */
    val loginPrefixes = listOf(APPLE_SESSION_PREFIX, APPLE_PASSWORD_PREFIX, GOOGLE_LOGIN_PREFIX)

    const val PUSH_RELAY_IDENTITY = "pushRelay.identity"
    const val PUSH_RELAY_LAST_TOKEN = "pushRelay.lastAlertToken"
    const val NETWORK_AUDIT_SECRETS_KEY = "networkAudit.secretsKey"

    fun credentials(accountId: String): String = "credentials.$accountId"

    fun appleSession(appleId: String): String = "$APPLE_SESSION_PREFIX${normalizeAppleId(appleId)}"

    /** Saved only if the user asks for it, always with [SecretProtection.WHEN_UNLOCKED]. */
    fun applePassword(appleId: String): String = "$APPLE_PASSWORD_PREFIX${normalizeAppleId(appleId)}"

    fun googleLogin(loginId: String): String = "$GOOGLE_LOGIN_PREFIX$loginId"

    /** The Google login whose secret is stored as [key], `null` for any other secret. */
    fun googleLoginId(key: String): String? = key.takeIf { it.startsWith(GOOGLE_LOGIN_PREFIX) }?.removePrefix(GOOGLE_LOGIN_PREFIX)

    fun authenticator(id: String): String = "$AUTHENTICATOR_PREFIX$id"

    /** "Delete All Accounts" keeps this device's identity on the relay. */
    fun survivesFactoryReset(key: String): Boolean = key == PUSH_RELAY_IDENTITY

    private fun normalizeAppleId(appleId: String): String = appleId.trim().lowercase()
}
