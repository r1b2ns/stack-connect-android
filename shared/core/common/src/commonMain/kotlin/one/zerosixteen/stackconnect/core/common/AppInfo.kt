package one.zerosixteen.stackconnect.core.common

/** What this build is, given by the application module. */
data class AppInfo(
    val applicationId: String,
    val versionName: String,
    val versionCode: Int,
    val isDebug: Boolean,
    val osVersion: String,
    /** Google Play installed this copy, not a file from somewhere else. */
    val isFromStore: Boolean = true,
) {
    /**
     * Push and tips need Google Play: it sells them, and the push service takes only the copies it installed. Elsewhere the
     * app does not show them. A debug build always does, to work on them.
     */
    val hasPaidExtras: Boolean get() = isDebug || isFromStore

    /** The page of the app in the store. A debug build has none of its own. */
    val storePage: String get() = "https://play.google.com/store/apps/details?id=" + applicationId.removeSuffix(".debug")
}

/**
 * Private values of the build (`local.properties`), `null` when the build has none: the feature that needs one
 * then reports itself as unavailable. Never log them.
 */
data class PrivateConfig(
    val pushRelayUrl: String? = null,
    val googleOAuthClientId: String? = null,
) {
    override fun toString(): String = "PrivateConfig(relay=${pushRelayUrl != null}, googleOAuth=${googleOAuthClientId != null})"
}
