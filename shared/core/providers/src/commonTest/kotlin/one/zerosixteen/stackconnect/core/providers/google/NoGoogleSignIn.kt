package one.zerosixteen.stackconnect.core.providers.google

import one.zerosixteen.stackconnect.core.common.AppError

/** Without the sign-in: every login answers that it has to sign in again. */
internal object NoGoogleSignIn : GoogleAccessTokens {
    override suspend fun accessToken(loginId: String): String =
        throw AppError.Refused(AppError.Refused.Reason.GOOGLE_SESSION_EXPIRED)

    override suspend fun invalidate(loginId: String) = Unit
}
