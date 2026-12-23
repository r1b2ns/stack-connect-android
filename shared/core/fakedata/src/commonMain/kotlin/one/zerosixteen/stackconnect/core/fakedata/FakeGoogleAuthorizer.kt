package one.zerosixteen.stackconnect.core.fakedata

import kotlinx.coroutines.delay
import one.zerosixteen.stackconnect.core.model.GoogleLoginGrant
import one.zerosixteen.stackconnect.core.providers.google.GoogleAuthorization
import one.zerosixteen.stackconnect.core.providers.google.GoogleAuthorizationFailure
import one.zerosixteen.stackconnect.core.providers.google.GoogleAuthorizationRequest
import one.zerosixteen.stackconnect.core.providers.google.GoogleAuthorizer
import one.zerosixteen.stackconnect.core.providers.google.GoogleIdentity
import one.zerosixteen.stackconnect.core.providers.google.GoogleScopes
import kotlin.time.Duration.Companion.milliseconds

/** The Google login of the demo: it sees the apps and the projects of Northwind. */
const val FAKE_GOOGLE_LOGIN_ID = "demo-google-login"
const val FAKE_GOOGLE_EMAIL = "jordan.avery@mail.example"

/**
 * Google without Google. Who signs in is Jordan Avery, who sees the demo. "Use another Google account" goes on to Casey
 * Morgan, who sees nothing, and back. The first answer can be another one: see [FakeGoogleAnswer].
 */
class FakeGoogleAuthorizer(private var next: FakeGoogleAnswer = FakeGoogleAnswer.EVERYTHING) : GoogleAuthorizer {
    private var last: GoogleIdentity? = null
    private var tokens = 0

    override val isConfigured = true

    override suspend fun authorize(request: GoogleAuthorizationRequest): GoogleAuthorization {
        delay(LATENCY)
        val answer = next
        next = FakeGoogleAnswer.EVERYTHING
        val leftOut = when (answer) {
            FakeGoogleAnswer.EVERYTHING -> emptySet()
            FakeGoogleAnswer.PARTIAL -> setOf(GoogleScopes.FIREBASE_MESSAGING, GoogleScopes.ANDROID_PUBLISHER)
            FakeGoogleAnswer.DENIED -> request.scopes - GoogleScopes.identity
            FakeGoogleAnswer.CANCELLED -> return GoogleAuthorization.Cancelled
            FakeGoogleAnswer.OFFLINE -> return GoogleAuthorization.Failed(GoogleAuthorizationFailure.NO_CONNECTION)
        }
        val account = request.account
        val identity = when {
            account != null -> GoogleIdentity(account.loginId, account.email)
            request.isSwitching && last == jordan -> casey
            else -> jordan
        }
        last = identity
        return GoogleAuthorization.Granted(token(), account?.grantedScopes.orEmpty().toSet() + (request.scopes - leftOut), identity)
    }

    override suspend fun renew(grant: GoogleLoginGrant) = GoogleAuthorization.Granted(token(), grant.grantedScopes.toSet())

    override suspend fun discard(token: String) = Unit

    override suspend fun revoke(grant: GoogleLoginGrant) = Unit

    private fun token() = "demo-token-${++tokens}"

    companion object {
        private val LATENCY = 900.milliseconds
        private val jordan = GoogleIdentity(FAKE_GOOGLE_LOGIN_ID, FAKE_GOOGLE_EMAIL)
        private val casey = GoogleIdentity("demo-google-login-2", "casey.morgan@mail.example")
    }
}

/** What the first page of Google of the demo gives back. [raw] is the value of the launch switch. */
enum class FakeGoogleAnswer(val raw: String) {
    EVERYTHING("everything"),

    /** Jordan left the optional checkboxes empty. */
    PARTIAL("partial"),

    /** Jordan left every checkbox empty. */
    DENIED("denied"),
    CANCELLED("cancelled"),
    OFFLINE("offline"),
}
