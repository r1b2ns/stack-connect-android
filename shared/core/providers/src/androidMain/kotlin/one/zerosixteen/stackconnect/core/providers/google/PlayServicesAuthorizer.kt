package one.zerosixteen.stackconnect.core.providers.google

import android.accounts.Account
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationClient
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.auth.api.identity.RevokeAccessRequest
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.model.GoogleLoginGrant
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.time.Duration.Companion.hours

/** The grant of a login is kept by Google Play services, not by the app: there is no refresh token. */
class PlayServicesAuthorizer internal constructor(
    private val main: CoroutineDispatcher,
    private val client: () -> AuthorizationClient,
    private val isAvailable: () -> Boolean,
    private val show: suspend (PendingIntent) -> ConsentResult,
) : GoogleAuthorizer {
    /** @param clientId only says that this build has one: Google finds the client by the app and the key it is signed with */
    constructor(context: Context, clientId: String?, main: CoroutineDispatcher, page: GoogleConsentPage) : this(
        main = main,
        client = { Identity.getAuthorizationClient(context.applicationContext) },
        isAvailable = { GoogleOAuthClient.isValid(clientId) && hasPlayServices(context) },
        show = page::show,
    )

    private val log = StackLog.tag("GoogleSignIn")
    private val identity by lazy { client() }
    private val page = Mutex()

    override val isConfigured: Boolean by lazy { isAvailable() }

    override suspend fun authorize(request: GoogleAuthorizationRequest): GoogleAuthorization = page.withLock {
        withContext(main) {
            val email = request.account?.email
            val answer = if (email == null) ask(request.scopes, email = null) else askAnew(request.scopes, email)
            when {
                answer is Answer.Page -> read(answer.intent)

                // The account is no longer on the device: the page can add it.
                answer is Answer.NoAccount -> choose(request.scopes)

                else -> answer.toAuthorization()
            }
        }
    }

    private suspend fun choose(scopes: Set<String>): GoogleAuthorization = when (val answer = ask(scopes, email = null)) {
        is Answer.Page -> read(answer.intent)
        Answer.NoAccount -> GoogleAuthorization.Failed(GoogleAuthorizationFailure.INCOMPLETE)
        else -> answer.toAuthorization()
    }

    private suspend fun read(intent: PendingIntent): GoogleAuthorization = when (val result = show(intent)) {
        ConsentResult.Closed -> GoogleAuthorization.Cancelled
        ConsentResult.DidNotOpen -> GoogleAuthorization.Failed(GoogleAuthorizationFailure.PAGE_DID_NOT_OPEN)
        is ConsentResult.Answered -> readAnswer(result.data)
    }

    private fun readAnswer(data: Intent): GoogleAuthorization = try {
        identity.getAuthorizationResultFromIntent(data).toAnswer().toAuthorization()
    } catch (error: ApiException) {
        error.toAnswer().toAuthorization()
    }

    override suspend fun renew(grant: GoogleLoginGrant): GoogleAuthorization {
        // Without a name Google would answer for whichever account it used last.
        val email = grant.email ?: return GoogleAuthorization.ConsentNeeded
        return when (val answer = askAnew(grant.grantedScopes.toSet(), email)) {
            is Answer.Granted -> answer.toAuthorization(isNew = true)
            is Answer.Page, Answer.NoAccount -> GoogleAuthorization.ConsentNeeded
            is Answer.Failed, Answer.Cancelled -> answer.toAuthorization()
        }
    }

    /**
     * Play services keeps tokens and does not say how old one is, so the one it has is dropped first. What it answers then
     * comes from Google: a token with its whole hour ahead, or the news that the access was taken back.
     */
    private suspend fun askAnew(scopes: Set<String>, email: String): Answer {
        val known = ask(scopes, email)
        if (known !is Answer.Granted) return known
        discard(known.token)
        return ask(scopes, email)
    }

    private suspend fun ask(scopes: Set<String>, email: String?): Answer {
        val request = AuthorizationRequest
            .builder()
            .setRequestedScopes(scopes.map(::Scope))
            .apply {
                if (email == null) setPrompt(AuthorizationRequest.Prompt.SELECT_ACCOUNT) else setAccount(googleAccount(email))
            }.build()
        return try {
            identity.authorize(request).await().toAnswer()
        } catch (error: ApiException) {
            error.toAnswer()
        }
    }

    override suspend fun discard(token: String) = attempt("drop a token") {
        identity.clearToken(ClearTokenRequest.builder().setToken(token).build()).await()
    }

    /** Google ends everything this app was given by the person, whatever the scopes of the request. */
    override suspend fun revoke(grant: GoogleLoginGrant) {
        val account = googleAccount(grant.email ?: return)
        val scopes = grant.grantedScopes.map(::Scope)
        attempt("revoke the access") {
            identity
                .revokeAccess(
                    RevokeAccessRequest
                        .builder()
                        .setAccount(account)
                        .setScopes(scopes)
                        .build(),
                ).await()
        }
    }

    private inline fun attempt(what: String, block: () -> Unit) = try {
        block()
    } catch (error: ApiException) {
        log.w { "Google Play services could not $what: ${error.statusCode}" }
    }

    private sealed interface Answer {
        class Granted(val token: String, val scopes: Set<String>) : Answer

        class Page(val intent: PendingIntent) : Answer

        data object NoAccount : Answer

        data object Cancelled : Answer

        class Failed(val reason: GoogleAuthorizationFailure) : Answer
    }

    private fun AuthorizationResult.toAnswer(): Answer {
        val page = pendingIntent
        val token = accessToken
        return when {
            hasResolution() && page != null -> Answer.Page(page)
            token.isNullOrEmpty() -> Answer.Failed(GoogleAuthorizationFailure.INCOMPLETE)
            else -> Answer.Granted(token, grantedScopes.orEmpty().toSet())
        }
    }

    /** The message is not used: it is not for the user, and it can name the account. */
    private fun ApiException.toAnswer(): Answer {
        if (statusCode != CommonStatusCodes.CANCELED) log.w { "Google Play services answered $statusCode" }
        return when (statusCode) {
            CommonStatusCodes.CANCELED -> {
                Answer.Cancelled
            }

            CommonStatusCodes.SIGN_IN_REQUIRED, CommonStatusCodes.INVALID_ACCOUNT -> {
                Answer.NoAccount
            }

            CommonStatusCodes.NETWORK_ERROR, CommonStatusCodes.TIMEOUT -> {
                Answer.Failed(GoogleAuthorizationFailure.NO_CONNECTION)
            }

            // No OAuth client for this package and signing key, or no Play services.
            CommonStatusCodes.DEVELOPER_ERROR, CommonStatusCodes.API_NOT_CONNECTED -> {
                Answer.Failed(GoogleAuthorizationFailure.NOT_AVAILABLE)
            }

            else -> {
                Answer.Failed(GoogleAuthorizationFailure.TEMPORARY)
            }
        }
    }

    private fun Answer.toAuthorization(isNew: Boolean = false): GoogleAuthorization = when (this) {
        is Answer.Granted -> GoogleAuthorization.Granted(token, scopes, lifetime = TOKEN_LIFETIME.takeIf { isNew })
        is Answer.Page, Answer.NoAccount -> GoogleAuthorization.ConsentNeeded
        Answer.Cancelled -> GoogleAuthorization.Cancelled
        is Answer.Failed -> GoogleAuthorization.Failed(reason)
    }

    private companion object {
        const val GOOGLE_ACCOUNT = "com.google"

        /** "Access tokens […] have a lifespan of one hour", says Google's guide. Its answer has no time in it. */
        val TOKEN_LIFETIME = 1.hours

        fun googleAccount(email: String) = Account(email, GOOGLE_ACCOUNT)

        fun hasPlayServices(context: Context): Boolean =
            when (GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context)) {
                ConnectionResult.SUCCESS,
                ConnectionResult.SERVICE_VERSION_UPDATE_REQUIRED,
                ConnectionResult.SERVICE_UPDATING,
                -> true

                else -> false
            }
    }
}

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { waiting ->
    addOnCompleteListener(Runnable::run) { task ->
        val error = task.exception
        when {
            task.isCanceled -> waiting.cancel()
            error != null -> waiting.resumeWithException(error)
            else -> waiting.resume(task.result)
        }
    }
}
