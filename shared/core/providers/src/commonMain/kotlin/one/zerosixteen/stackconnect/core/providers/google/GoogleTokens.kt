package one.zerosixteen.stackconnect.core.providers.google

import io.github.r1b2ns.stackcore.AccessTokenProvider
import kotlinx.coroutines.CancellationException
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.rustcore.toTokenException

/** Access tokens of the "Sign in with Google" logins. The OAuth flow implements it. */
interface GoogleAccessTokens {
    /**
     * A token that is still valid, renewed if needed. Throws [AppError]: `Refused(GOOGLE_SESSION_EXPIRED)` when the user
     * has to sign in again, `Offline` or `Network` when Google was not reached.
     */
    suspend fun accessToken(loginId: String): String

    /** Google refused the token: the next call gets another one. */
    suspend fun invalidate(loginId: String)
}

/**
 * Gives the core the tokens of one Google login. The core can only carry a text back, so the real reason of a refusal is
 * kept here and [explain] puts it in place of the core's error.
 */
internal class GoogleLoginTokens(val loginId: String, private val tokens: GoogleAccessTokens) : AccessTokenProvider {
    @Volatile
    private var lastFailure: AppError? = null

    override suspend fun accessToken(accountId: String): String = try {
        tokens.accessToken(loginId).also { lastFailure = null }
    } catch (cancellation: CancellationException) {
        throw AppError.Network(cancellation).toTokenException("The token request was cancelled")
    } catch (error: AppError) {
        lastFailure = error
        throw error.toTokenException(MARKER)
    }

    suspend fun <T> explain(outcome: Outcome<T>): Outcome<T> {
        val refusal = (outcome as? Outcome.Failure)?.error as? AppError.Unauthorized ?: return outcome
        if (refusal.detail?.contains(MARKER) == true) {
            return Outcome.Failure(lastFailure ?: AppError.Refused(AppError.Refused.Reason.GOOGLE_SESSION_EXPIRED))
        }
        // The service itself refused a token that looked valid.
        tokens.invalidate(loginId)
        return outcome
    }

    private companion object {
        const val MARKER = "[stackconnect-google-sign-in]"
    }
}

/** Until the app can sign in with Google: every login answers that it has to sign in again. */
internal object NoGoogleSignIn : GoogleAccessTokens {
    override suspend fun accessToken(loginId: String): String =
        throw AppError.Refused(AppError.Refused.Reason.GOOGLE_SESSION_EXPIRED)

    override suspend fun invalidate(loginId: String) = Unit
}
