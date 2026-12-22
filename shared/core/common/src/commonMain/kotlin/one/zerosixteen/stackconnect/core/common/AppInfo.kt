package one.zerosixteen.stackconnect.core.common

/** What this build is, given by the application module. */
data class AppInfo(
    val applicationId: String,
    val versionName: String,
    val versionCode: Int,
    val isDebug: Boolean,
    val osVersion: String,
)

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
