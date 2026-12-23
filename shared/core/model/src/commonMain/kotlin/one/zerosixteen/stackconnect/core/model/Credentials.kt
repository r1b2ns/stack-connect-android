package one.zerosixteen.stackconnect.core.model

import kotlinx.serialization.Serializable
import kotlin.time.Instant

// What holds a secret says only its name: a log or a crash report may print it, also from within another class.

/**
 * Which Apple ID session, and which of its teams, a session account uses. Not secret: the session blob stays in
 * its own secure storage item.
 */
@Serializable
data class AppleWebSessionReference(
    /** The Apple ID e-mail, normalized (trimmed and lower case). */
    val appleId: String,
    /** The App Store Connect team (`AppleTeam.providerId`). */
    val teamId: Long,
    /** The team's display name when the account was added. */
    val teamName: String,
)

/**
 * An App Store Connect account's secure storage item (`credentials.<accountId>`): the API key (`.p8`, Key ID,
 * Issuer ID), or, for an account added with "Sign in with Apple ID", a reference to the Apple ID's web session
 * (`webSession`).
 */
@Serializable
data class AppleCredentials(
    /** Empty for a web session account. */
    val issuerId: String,
    /** Empty for a web session account. */
    val privateKeyId: String,
    /** Empty for a web session account. */
    val privateKey: String,
    /** The Apple ID session this account uses; null for an API key. */
    val webSession: AppleWebSessionReference? = null,
) {
    override fun toString(): String = "AppleCredentials(…)"
}

/**
 * A Firebase account's secure storage item (`credentials.<accountId>`): the service-account JSON, or a "Sign in
 * with Google" login (`source`).
 */
@Serializable
data class FirebaseCredentials(
    /** The whole service-account key file; empty for a Google sign-in account. */
    val serviceAccountJson: String,
    /** The Google login (`GoogleLoginGrant.loginId`); null for a service account. */
    val googleLoginId: String? = null,
) {
    override fun toString(): String = "FirebaseCredentials(…)"
}

/**
 * A Google Play account's secure storage item (`credentials.<accountId>`): the service-account JSON, or a "Sign
 * in with Google" login (`source`).
 */
@Serializable
data class GooglePlayCredentials(
    /** The whole service-account key file; empty for a Google sign-in account. */
    val serviceAccountJson: String,
    /** The Google login (`GoogleLoginGrant.loginId`); null for a service account. */
    val googleLoginId: String? = null,
) {
    override fun toString(): String = "GooglePlayCredentials(…)"
}

/**
 * A code host account's credentials: a personal access token, plus the GitLab instance or the Azure DevOps
 * organization it belongs to. Stored as one secure storage item under `credentials.{accountId}`, like every
 * other account's credentials.
 */
@Serializable
data class CodeHostCredentials(
    val host: CodeHostKind,
    val token: String,
    /** GitLab: the instance (`https://gitlab.com` or a self-managed one). null on the other hosts. */
    val instanceUrl: String? = null,
    /** Azure DevOps: the organization (`dev.azure.com/{organization}`). null on the other hosts. */
    val organization: String? = null,
) {
    override fun toString(): String = "CodeHostCredentials(…)"
}

/**
 * What survives a relaunch for one Google login: the granted scopes and the account e-mail. Access tokens stay in
 * memory (`GoogleLogins`).
 */
@Serializable
data class GoogleLoginGrant(
    /** Google's stable user ID (`sub`): the login's key on the device. */
    val loginId: String,
    val email: String? = null,
    /** Empty on Android: Google Play services keeps the grant and gives no refresh token. */
    val refreshToken: String = "",
    val grantedScopes: List<String> = emptyList(),
    /** Set while the consent screen is in Testing (7-day refresh tokens). */
    val refreshTokenExpiresAt: Instant? = null,
    val updatedAt: Instant,
) {
    override fun toString(): String = "GoogleLoginGrant(…)"
}

/**
 * This device on the relay, answered by `POST /v1/devices` and kept in secure storage
 * (`PushRelayIdentityStore`). `deviceSecret` authenticates every other call (`Authorization: Bearer`); the relay
 * stores only its hash.
 */
@Serializable
data class PushRelayIdentity(
    val ownerId: String,
    val deviceId: String,
    val deviceSecret: String,
    val environment: PushRelayEnvironment,
) {
    override fun toString(): String = "PushRelayIdentity(…)"
}

/**
 * A two-factor (TOTP) account of the Authenticator. Stored whole — secret and metadata — as ONE secure storage
 * item per account device-only.
 */
@Serializable
data class AuthenticatorAccount(
    val id: String,
    /** The service ("GitHub", "Apple ID"). */
    val issuer: String,
    /** The login at that service ("dana@northwind.example"). */
    val accountName: String,
    /** The raw HMAC key (Base32, as the setup key is written). */
    val secret: String,
    val algorithm: OtpAlgorithm = OtpAlgorithm.SHA1,
    val digits: Int = 6,
    val period: Int = 30,
    /** Position in the codes list (ascending). */
    val sortOrder: Int,
    /** `AccountModel.id` of the connected StackConnect account this code signs in to, if the user linked one. */
    val linkedAccountId: String? = null,
    val createdAt: Instant,
) {
    override fun toString(): String = "AuthenticatorAccount(…)"
}

@Serializable(with = PushRelayEnvironment.Serializer::class)
enum class PushRelayEnvironment(override val raw: String) : RawValued {
    SANDBOX("sandbox"),
    PRODUCTION("production"),
    ;

    internal object Serializer : RawEnumSerializer<PushRelayEnvironment>("PushRelayEnvironment", entries, PRODUCTION)
}

@Serializable(with = OtpAlgorithm.Serializer::class)
enum class OtpAlgorithm(override val raw: String) : RawValued {
    SHA1("SHA1"),
    SHA256("SHA256"),
    SHA512("SHA512"),
    ;

    internal object Serializer : RawEnumSerializer<OtpAlgorithm>("OtpAlgorithm", entries, SHA1)
}
