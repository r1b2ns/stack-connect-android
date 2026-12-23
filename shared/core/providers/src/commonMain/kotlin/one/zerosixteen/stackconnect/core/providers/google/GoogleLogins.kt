package one.zerosixteen.stackconnect.core.providers.google

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.AppError.Refused.Reason
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.common.outcomeOf
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.flags.GoogleScopePolicy
import one.zerosixteen.stackconnect.core.model.GoogleLoginGrant
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.google_couldnt_complete_the_request
import one.zerosixteen.stackconnect.core.resources.google_returned_an_unexpected_answer_try
import one.zerosixteen.stackconnect.core.resources.no_connection_to_google_check_your
import one.zerosixteen.stackconnect.core.resources.service_account_key_required
import one.zerosixteen.stackconnect.core.resources.something_went_wrong_try_again
import one.zerosixteen.stackconnect.core.resources.you_signed_in_with_a_different_google
import one.zerosixteen.stackconnect.core.resources.you_signed_in_with_a_different_google_3b1b
import one.zerosixteen.stackconnect.core.resources.your_google_sign_in_expired_or_was_38f4
import one.zerosixteen.stackconnect.core.secrets.SecretKeys
import one.zerosixteen.stackconnect.core.secrets.SecretRead
import one.zerosixteen.stackconnect.core.secrets.SecretStore
import one.zerosixteen.stackconnect.core.secrets.readObject
import one.zerosixteen.stackconnect.core.secrets.writeObject
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class GoogleLoginDependencies(
    val authorizer: GoogleAuthorizer,
    val identities: GoogleIdentities,
    val secrets: SecretStore,
    val status: GoogleLoginStatus,
    val flags: FeatureFlags,
    val clock: Clock,
    /** A renewal belongs to everyone who waits for it, not to the one who asked first. */
    val scope: CoroutineScope,
)

/**
 * The Google logins of this device: who they are and what they allowed is in secure storage, their access tokens are only
 * in memory. Never logs a token, an e-mail or an id.
 */
@Suppress("TooManyFunctions")
class GoogleLogins(private val dependencies: GoogleLoginDependencies) :
    GoogleAccountSignIn,
    GoogleAccessTokens {
    private val log = StackLog.tag("GoogleSignIn")
    private val authorizer get() = dependencies.authorizer

    private class Token(val value: String, val expiresAt: Instant)

    private val mutex = Mutex()
    private val tokens = mutableMapOf<String, Token>()
    private val renewals = mutableMapOf<String, Deferred<Outcome<String>>>()

    /** Counts what the user changed, so that a renewal that began before does not undo it. */
    private val changes = mutableMapOf<String, Int>()

    override val isConfigured: Boolean get() = authorizer.isConfigured

    // Signing in

    override suspend fun signIn(provider: ProviderType, expectedLoginId: String?, choosesAccount: Boolean): GoogleSignInResult {
        val known = expectedLoginId?.let { stored(it) }
        return authorize(
            GoogleScopes.signIn + known?.grantedScopes.orEmpty(),
            known,
            expectedLoginId,
            choosesAccount,
        ) { granted -> missing(provider, granted) }
    }

    override suspend fun grantMissingAccess(login: GoogleLogin, provider: ProviderType): GoogleSignInResult =
        signIn(provider, expectedLoginId = login.loginId)

    /** A login that is not here has to sign in, not to allow more. */
    override suspend fun hasAccess(loginId: String, access: GoogleSensitiveAccess): Boolean =
        stored(loginId)?.let { access.scope in it.grantedScopes } ?: true

    override suspend fun requestAccess(loginId: String, access: GoogleSensitiveAccess): GoogleSignInResult {
        val known = stored(loginId)
        return when {
            access.scope !in requestable(setOf(access.scope)) -> {
                failed(UiText.of(Res.string.service_account_key_required), AppError.Refused(Reason.FEATURE_OFF))
            }

            known == null -> {
                failed(UiText.of(Res.string.your_google_sign_in_expired_or_was_38f4), AppError.Refused(Reason.GOOGLE_SESSION_EXPIRED))
            }

            else -> {
                authorize(GoogleScopes.identity + known.grantedScopes + access.scope, known, loginId, choosesAccount = false) { granted ->
                    Missing(listOfNotNull(UiText.of(access.title).takeIf { access.scope !in granted }), isRequired = false)
                }
            }
        }
    }

    private class Missing(val features: List<UiText>, val isRequired: Boolean)

    private fun missing(provider: ProviderType, granted: Set<String>): Missing {
        val features = GoogleFeature.entries.filter { it.provider == provider && it.scope !in granted }
        return Missing(features.map { UiText.of(it.title) }, features.any { it.isRequired })
    }

    private fun requestable(scopes: Set<String>) = GoogleScopePolicy.requestable(scopes, dependencies.flags.changes.value)

    /** @param known the login, when it is still on this device. One without an e-mail cannot be named to Google. */
    private suspend fun authorize(
        scopes: Set<String>,
        known: GoogleLoginGrant?,
        expectedLoginId: String?,
        choosesAccount: Boolean,
        missing: (Set<String>) -> Missing,
    ): GoogleSignInResult {
        val wanted = requestable(scopes)
        val account = known?.takeUnless { choosesAccount || it.email == null }
        log.i { "Asking Google for ${wanted.size} scopes, known login: ${known != null}" }
        return when (val answer = authorizer.authorize(GoogleAuthorizationRequest(wanted, account, isSwitching = choosesAccount))) {
            is GoogleAuthorization.Granted -> {
                keep(answer, answer.scopes.ifEmpty { wanted }, expectedLoginId, known?.email, missing)
            }

            GoogleAuthorization.Cancelled -> {
                GoogleSignInResult.Cancelled
            }

            GoogleAuthorization.ConsentNeeded -> {
                GoogleAuthorizationFailure.INCOMPLETE.result()
            }

            is GoogleAuthorization.Failed -> {
                log.w { "The authorization failed: ${answer.reason}" }
                answer.reason.result()
            }
        }
    }

    private suspend fun keep(
        answer: GoogleAuthorization.Granted,
        granted: Set<String>,
        expectedLoginId: String?,
        expectedEmail: String?,
        missing: (Set<String>) -> Missing,
    ): GoogleSignInResult {
        val identity = when (val read = answer.identity?.let { Outcome.Success(it) } ?: dependencies.identities.of(answer.token)) {
            is Outcome.Success -> {
                read.value
            }

            is Outcome.Failure -> {
                // A platform can hand out a token of its cache that Google no longer takes.
                if (read.error is AppError.Unauthorized) authorizer.discard(answer.token)
                return failed(identityText(read.error), read.error)
            }
        }
        if (expectedLoginId != null && identity.loginId != expectedLoginId) {
            log.w { "Another Google account was chosen" }
            val text = expectedEmail?.let { UiText.of(Res.string.you_signed_in_with_a_different_google, it) }
                ?: UiText.of(Res.string.you_signed_in_with_a_different_google_3b1b)
            return failed(text, AppError.Forbidden())
        }
        val before = stored(identity.loginId)
        val grant = GoogleLoginGrant(
            loginId = identity.loginId,
            email = identity.email ?: before?.email,
            refreshToken = answer.refreshToken ?: before?.refreshToken.orEmpty(),
            grantedScopes = granted.sorted(),
            updatedAt = dependencies.clock.now(),
        )
        val saved = outcomeOf { save(grant, answer) }
        if (saved is Outcome.Failure) return failed(UiText.of(Res.string.something_went_wrong_try_again), saved.error)
        val left = missing(granted)
        log.i { "Signed in, new login: ${before == null}, features left out: ${left.features.size}" }
        return GoogleSignInResult.SignedIn(GoogleLogin(grant.loginId, grant.email, left.features, left.isRequired, isNew = before == null))
    }

    private suspend fun save(grant: GoogleLoginGrant, answer: GoogleAuthorization.Granted) {
        dependencies.secrets.writeObject(SecretKeys.googleLogin(grant.loginId), grant)
        mutex.withLock {
            changed(grant.loginId)
            answer.lifetime?.let { tokens[grant.loginId] = Token(answer.token, dependencies.clock.now() + it) }
        }
        dependencies.status.markValid(grant.loginId)
    }

    /** What is in memory of a login is of another grant now. Inside the [mutex]. */
    private fun changed(loginId: String) {
        tokens.remove(loginId)
        renewals.remove(loginId)
        changes[loginId] = changes.getOrElse(loginId) { 0 } + 1
    }

    private fun identityText(error: AppError): UiText = UiText.of(
        when (error) {
            is AppError.Network, is AppError.Offline -> Res.string.no_connection_to_google_check_your
            is AppError.Server -> Res.string.google_couldnt_complete_the_request
            else -> Res.string.google_returned_an_unexpected_answer_try
        },
    )

    private fun GoogleAuthorizationFailure.result() = failed(UiText.of(text), toAppError())

    private fun failed(text: UiText, error: AppError) = GoogleSignInResult.Failed(text, error)

    private suspend fun stored(loginId: String): GoogleLoginGrant? =
        (dependencies.secrets.readObject<GoogleLoginGrant>(SecretKeys.googleLogin(loginId)) as? SecretRead.Found)?.value

    // Tokens

    override suspend fun accessToken(loginId: String): String {
        val renewal = mutex.withLock {
            tokens[loginId]?.takeIf { it.expiresAt - dependencies.clock.now() > RENEW_BEFORE }?.let { return it.value }
            renewals[loginId] ?: start(loginId).also { renewals[loginId] = it }
        }
        return renewal.await().getOrThrow()
    }

    private fun start(loginId: String): Deferred<Outcome<String>> {
        val change = changes[loginId]
        return dependencies.scope.async {
            outcomeOf { renew(loginId, change).getOrThrow() }.also {
                mutex.withLock {
                    if (changes[loginId] ==
                        change
                    ) {
                        renewals.remove(loginId)
                    }
                }
            }
        }
    }

    private suspend fun renew(loginId: String, change: Int?): Outcome<String> {
        val grant = when (val read = dependencies.secrets.readObject<GoogleLoginGrant>(SecretKeys.googleLogin(loginId))) {
            is SecretRead.Found -> {
                read.value
            }

            is SecretRead.Missing -> {
                return Outcome.Failure(expired())
            }

            // Behind the lock of the device nothing is wrong with the login.
            is SecretRead.Unreadable -> {
                val isLocked = read.reason == SecretRead.Reason.LOCKED
                return Outcome.Failure(if (isLocked) AppError.Storage(read.cause) else expired())
            }
        }
        return when (val answer = authorizer.renew(grant)) {
            is GoogleAuthorization.Granted -> {
                keep(answer, grant, change)
                Outcome.Success(answer.token)
            }

            GoogleAuthorization.ConsentNeeded -> {
                if (isUnchanged(loginId, change)) dependencies.status.markExpired(loginId)
                Outcome.Failure(expired())
            }

            GoogleAuthorization.Cancelled -> {
                Outcome.Failure(AppError.Network())
            }

            is GoogleAuthorization.Failed -> {
                log.w { "The token was not renewed: ${answer.reason}" }
                Outcome.Failure(answer.reason.toAppError())
            }
        }
    }

    private suspend fun keep(answer: GoogleAuthorization.Granted, grant: GoogleLoginGrant, change: Int?) {
        if (!isUnchanged(grant.loginId, change)) return
        // The user can take one permission back on the page of their Google account.
        val scopes = answer.scopes.sorted().ifEmpty { grant.grantedScopes }
        val refreshToken = answer.refreshToken ?: grant.refreshToken
        if (scopes != grant.grantedScopes || refreshToken != grant.refreshToken) {
            val renewed = grant.copy(grantedScopes = scopes, refreshToken = refreshToken, updatedAt = dependencies.clock.now())
            // The token is good even if this cannot be written now.
            val _ = outcomeOf { dependencies.secrets.writeObject(SecretKeys.googleLogin(grant.loginId), renewed) }
        }
        val expiresAt = dependencies.clock.now() + (answer.lifetime ?: TOKEN_LIFETIME)
        mutex.withLock { if (changes[grant.loginId] == change) tokens[grant.loginId] = Token(answer.token, expiresAt) }
        dependencies.status.markValid(grant.loginId)
        log.i { "Access token renewed" }
    }

    private suspend fun isUnchanged(loginId: String, change: Int?) = mutex.withLock { changes[loginId] == change }

    private fun expired() = AppError.Refused(Reason.GOOGLE_SESSION_EXPIRED)

    override suspend fun invalidate(loginId: String) = mutex.withLock {
        val _ = tokens.remove(loginId)
    }

    // Leaving

    override suspend fun signOut(loginId: String) {
        val grant = stored(loginId)
        mutex.withLock { changed(loginId) }
        dependencies.secrets.delete(SecretKeys.googleLogin(loginId))
        dependencies.status.markValid(loginId)
        // Google may be out of reach. The login is gone from here all the same.
        if (grant != null) withTimeoutOrNull(REVOKE_TIMEOUT) { authorizer.revoke(grant) }
        log.i { "Signed out" }
    }

    private companion object {
        /** What Google says of every access token. Used when a platform does not tell the lifetime of a new one. */
        val TOKEN_LIFETIME = 1.hours

        /** More than the minute of iOS: the lifetime above counts from the answer, not from Google's clock. */
        val RENEW_BEFORE = 5.minutes
        val REVOKE_TIMEOUT = 10.seconds
    }
}
