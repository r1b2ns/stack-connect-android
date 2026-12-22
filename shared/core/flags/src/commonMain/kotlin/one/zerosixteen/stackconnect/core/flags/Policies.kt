package one.zerosixteen.stackconnect.core.flags

import one.zerosixteen.stackconnect.core.model.ProviderType

/** What the flags mean for accounts. Screens ask here, not the flag. */
class AccountPolicies(private val flags: FlagSnapshot, private val hasGoogleOAuthClient: Boolean) {
    fun canAddAccounts(provider: ProviderType): Boolean = when (provider) {
        ProviderType.GOOGLE_PLAY -> flags.isEnabled(FeatureFlag.GOOGLE_PLAY_ACCOUNTS)
        ProviderType.UNKNOWN -> false
        else -> true
    }

    /** Turning a provider off never hides accounts that exist. */
    fun showsProvider(provider: ProviderType, existing: Collection<ProviderType>): Boolean =
        canAddAccounts(provider) || provider in existing

    /** For a new account; an existing one can always sign in again. */
    fun offersGoogleSignIn(provider: ProviderType): Boolean {
        if (!hasGoogleOAuthClient || !flags.isEnabled(FeatureFlag.GOOGLE_SIGN_IN)) return false
        return when (provider) {
            ProviderType.GOOGLE_PLAY -> flags.isEnabled(FeatureFlag.GOOGLE_PLAY_SIGN_IN)
            ProviderType.FIREBASE -> true
            else -> false
        }
    }

    fun offersAppleIdSignIn(): Boolean = flags.isEnabled(FeatureFlag.APPLE_ID_SIGN_IN)
}

object GoogleScopePolicy {
    val sensitiveScopes: Set<String> = setOf(
        "https://www.googleapis.com/auth/cloud-platform",
        "https://www.googleapis.com/auth/analytics.readonly",
    )

    /** What the app may ask for. A scope already granted is used whatever the flag says. */
    fun requestable(scopes: Set<String>, flags: FlagSnapshot): Set<String> =
        if (flags.isEnabled(FeatureFlag.GOOGLE_SENSITIVE_SCOPES)) scopes else scopes - sensitiveScopes
}

object ReleaseWritePolicy {
    /** An account limited to some packages can only write to those; an empty scope means every app. */
    fun canWrite(flags: FlagSnapshot, accountPackages: List<String>?, packageName: String, canEdit: Boolean): Boolean =
        flags.isEnabled(FeatureFlag.GOOGLE_PLAY_RELEASE_WRITES) && canEdit &&
            (accountPackages.isNullOrEmpty() || packageName in accountPackages)
}
