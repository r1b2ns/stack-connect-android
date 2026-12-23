package one.zerosixteen.stackconnect.core.providers.google

import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.sign_in_with_google_isnt_available_in

/** A person who signed in with Google. What was granted stays in secure storage, under [loginId]. */
data class GoogleLogin(
    val loginId: String,
    val email: String?,
    /** What does not work because its checkbox was left empty on the page of Google. */
    val missingFeatures: List<UiText> = emptyList(),
    /** Without this access there is nothing to list: ask for it before anything else. */
    val isMissingRequiredAccess: Boolean = false,
    /** Signed in for the first time on this device. */
    val isNew: Boolean = true,
)

sealed interface GoogleSignInResult {
    data class SignedIn(val login: GoogleLogin) : GoogleSignInResult

    /** The user closed the page of Google. */
    data object Cancelled : GoogleSignInResult

    data class Failed(val message: UiText, val error: AppError) : GoogleSignInResult
}

/** Signs a person in on the page of Google and keeps the login. Several accounts can use one login. */
interface GoogleAccountSignIn {
    /** Whether this build has what it takes (an OAuth client). If not, "Sign in with Google" is hidden. */
    val isConfigured: Boolean

    /**
     * @param expectedLoginId the login of the account that signs in again: another one is refused
     * @param choosesAccount lets the user choose the Google account also when the login is known. A new login always does
     */
    suspend fun signIn(provider: ProviderType, expectedLoginId: String? = null, choosesAccount: Boolean = false): GoogleSignInResult

    /** Asks again for what was left out. */
    suspend fun grantMissingAccess(login: GoogleLogin, provider: ProviderType): GoogleSignInResult

    /** `false` when the login is known not to have it: ask with [requestAccess] instead of calling the service. */
    suspend fun hasAccess(loginId: String, access: GoogleSensitiveAccess): Boolean

    /**
     * Asks for the scope of one screen, on top of what was granted. If the user leaves it out it is in
     * [GoogleLogin.missingFeatures]. While the flag of the sensitive scopes is off nothing is asked, and it fails.
     */
    suspend fun requestAccess(loginId: String, access: GoogleSensitiveAccess): GoogleSignInResult

    /** Forgets the login on this device and ends its access at Google. Only when no account uses it. */
    suspend fun signOut(loginId: String)
}

object GoogleSignInNotConfigured : GoogleAccountSignIn {
    override val isConfigured = false

    override suspend fun signIn(provider: ProviderType, expectedLoginId: String?, choosesAccount: Boolean) = failure()

    override suspend fun grantMissingAccess(login: GoogleLogin, provider: ProviderType) = failure()

    override suspend fun hasAccess(loginId: String, access: GoogleSensitiveAccess) = true

    override suspend fun requestAccess(loginId: String, access: GoogleSensitiveAccess) = failure()

    override suspend fun signOut(loginId: String) = Unit

    private fun failure() = GoogleSignInResult.Failed(UiText.of(Res.string.sign_in_with_google_isnt_available_in), AppError.Unsupported())
}
