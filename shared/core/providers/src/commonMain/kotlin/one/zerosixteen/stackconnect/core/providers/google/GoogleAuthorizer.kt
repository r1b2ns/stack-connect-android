package one.zerosixteen.stackconnect.core.providers.google

import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.model.GoogleLoginGrant
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.couldnt_open_the_google_sign_in_page_try
import one.zerosixteen.stackconnect.core.resources.google_blocked_the_sign_in_your
import one.zerosixteen.stackconnect.core.resources.google_couldnt_complete_the_request
import one.zerosixteen.stackconnect.core.resources.google_sign_in_didnt_complete_try_again
import one.zerosixteen.stackconnect.core.resources.no_connection_to_google_check_your
import one.zerosixteen.stackconnect.core.resources.sign_in_with_google_isnt_available_in
import org.jetbrains.compose.resources.StringResource
import kotlin.time.Duration

/**
 * How a platform gets access from Google: the only part of the sign-in that knows about Play services. A browser with
 * PKCE can take its place: it answers with the identity, the lifetime and the refresh token, which are kept in the grant.
 */
interface GoogleAuthorizer {
    /** Whether this build and this device have what it takes. If not, "Sign in with Google" is hidden. */
    val isConfigured: Boolean

    /** Shows the page of Google when the user has something to decide there. */
    suspend fun authorize(request: GoogleAuthorizationRequest): GoogleAuthorization

    /** Another token for a login, without any screen. Works in the background. */
    suspend fun renew(grant: GoogleLoginGrant): GoogleAuthorization

    /** [token] is not used any more, also not from a cache of the platform. */
    suspend fun discard(token: String)

    /** Ends the access at Google. Best effort: it never throws. */
    suspend fun revoke(grant: GoogleLoginGrant)
}

/**
 * @param account the login that signs in again or allows more; `null` lets the user choose one
 * @param isSwitching the user asked for another account than the one before (`prompt=select_account` of a browser)
 */
class GoogleAuthorizationRequest(val scopes: Set<String>, val account: GoogleLoginGrant? = null, val isSwitching: Boolean = false)

/** @param loginId `sub`, which never changes, unlike the e-mail. */
data class GoogleIdentity(val loginId: String, val email: String?)

sealed interface GoogleAuthorization {
    /**
     * @param scopes everything the user has allowed so far; empty when Google does not say
     * @param identity `null` when the platform does not say who it was: the token then tells it
     * @param lifetime of the token; `null` when unknown, so that this token is not kept
     */
    class Granted(
        val token: String,
        val scopes: Set<String>,
        val identity: GoogleIdentity? = null,
        val lifetime: Duration? = null,
        val refreshToken: String? = null,
    ) : GoogleAuthorization {
        override fun toString(): String = "Granted(…)"
    }

    /** Only a page of Google can give the access. The answer of [GoogleAuthorizer.renew] for a grant that is gone. */
    data object ConsentNeeded : GoogleAuthorization

    /** The user closed the page. */
    data object Cancelled : GoogleAuthorization

    data class Failed(val reason: GoogleAuthorizationFailure) : GoogleAuthorization
}

enum class GoogleAuthorizationFailure(val text: StringResource) {
    /** No OAuth client for this app and the key it is signed with, or no Play services. */
    NOT_AVAILABLE(Res.string.sign_in_with_google_isnt_available_in),
    PAGE_DID_NOT_OPEN(Res.string.couldnt_open_the_google_sign_in_page_try),

    /** By the organization of the user. */
    BLOCKED(Res.string.google_blocked_the_sign_in_your),
    INCOMPLETE(Res.string.google_sign_in_didnt_complete_try_again),
    NO_CONNECTION(Res.string.no_connection_to_google_check_your),
    TEMPORARY(Res.string.google_couldnt_complete_the_request),
    ;

    fun toAppError(): AppError = when (this) {
        NOT_AVAILABLE -> AppError.Unsupported()
        BLOCKED -> AppError.Forbidden()
        NO_CONNECTION -> AppError.Network()
        TEMPORARY -> AppError.Server(status = 503)
        PAGE_DID_NOT_OPEN, INCOMPLETE -> AppError.Unknown()
    }
}

/** For a build or a platform without the sign-in. */
object GoogleAuthorizerNotConfigured : GoogleAuthorizer {
    private val notAvailable = GoogleAuthorization.Failed(GoogleAuthorizationFailure.NOT_AVAILABLE)

    override val isConfigured = false

    override suspend fun authorize(request: GoogleAuthorizationRequest) = notAvailable

    override suspend fun renew(grant: GoogleLoginGrant) = GoogleAuthorization.ConsentNeeded

    override suspend fun discard(token: String) = Unit

    override suspend fun revoke(grant: GoogleLoginGrant) = Unit
}

/** The OAuth client of this app at Google. Its id comes from the private configuration of the build, never from the code. */
object GoogleOAuthClient {
    private const val SUFFIX = ".apps.googleusercontent.com"

    fun isValid(clientId: String?): Boolean = clientId?.trim().orEmpty().let { it.endsWith(SUFFIX) && it.length > SUFFIX.length }
}
