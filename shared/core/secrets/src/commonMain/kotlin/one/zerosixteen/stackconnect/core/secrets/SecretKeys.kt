package one.zerosixteen.stackconnect.core.secrets

/** Names of the stored secrets, the same as on iOS. */
object SecretKeys {
    const val AUTHENTICATOR_PREFIX = "otp."
    const val PUSH_RELAY_IDENTITY = "pushRelay.identity"
    const val PUSH_RELAY_LAST_TOKEN = "pushRelay.lastAlertToken"
    const val NETWORK_AUDIT_SECRETS_KEY = "networkAudit.secretsKey"

    fun credentials(accountId: String): String = "credentials.$accountId"

    fun appleSession(appleId: String): String = "appleSession.${normalizeAppleId(appleId)}"

    /** Saved only if the user asks for it, always with [SecretProtection.WHEN_UNLOCKED]. */
    fun applePassword(appleId: String): String = "applePassword.${normalizeAppleId(appleId)}"

    fun googleLogin(loginId: String): String = "googleLogin.$loginId"

    fun authenticator(id: String): String = "$AUTHENTICATOR_PREFIX$id"

    /** "Delete All Accounts" keeps this device's identity on the relay. */
    fun survivesFactoryReset(key: String): Boolean = key == PUSH_RELAY_IDENTITY

    private fun normalizeAppleId(appleId: String): String = appleId.trim().lowercase()
}
