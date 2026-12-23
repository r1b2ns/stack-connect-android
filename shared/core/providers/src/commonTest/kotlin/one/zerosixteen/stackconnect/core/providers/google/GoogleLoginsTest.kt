package one.zerosixteen.stackconnect.core.providers.google

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.flags.FlagSnapshot
import one.zerosixteen.stackconnect.core.flags.FlagSource
import one.zerosixteen.stackconnect.core.flags.ResolvedFlag
import one.zerosixteen.stackconnect.core.model.GoogleLoginGrant
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.cloud_messaging
import one.zerosixteen.stackconnect.core.resources.google_play_app_list
import one.zerosixteen.stackconnect.core.resources.google_play_releases_reviews_and_users
import one.zerosixteen.stackconnect.core.resources.google_returned_an_unexpected_answer_try
import one.zerosixteen.stackconnect.core.resources.no_connection_to_google_check_your
import one.zerosixteen.stackconnect.core.resources.remote_config
import one.zerosixteen.stackconnect.core.resources.you_signed_in_with_a_different_google
import one.zerosixteen.stackconnect.core.secrets.SecretKeys
import one.zerosixteen.stackconnect.core.secrets.SecretRead
import one.zerosixteen.stackconnect.core.secrets.readObject
import one.zerosixteen.stackconnect.core.secrets.writeObject
import one.zerosixteen.stackconnect.core.testing.FakePreferenceStore
import one.zerosixteen.stackconnect.core.testing.FakeSecretStore
import one.zerosixteen.stackconnect.core.testing.FixedClock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class GoogleLoginsTest {
    private val authorizer = ScriptedAuthorizer()
    private val secrets = FakeSecretStore()
    private val status = GoogleLoginStatus(FakePreferenceStore())
    private val clock = FixedClock()
    private val flags = object : FeatureFlags {
        override val changes = MutableStateFlow(sensitiveScopes(isOn = false))
    }
    private var identity: Outcome<GoogleIdentity> = Outcome.Success(ana)

    private fun TestScope.logins() =
        GoogleLogins(GoogleLoginDependencies(authorizer, { identity }, secrets, status, flags, clock, backgroundScope))

    private fun allowSensitiveScopes() {
        flags.changes.value = sensitiveScopes(isOn = true)
    }

    private suspend fun stored(id: String = ana.loginId) =
        (secrets.readObject<GoogleLoginGrant>(SecretKeys.googleLogin(id)) as? SecretRead.Found)?.value

    private suspend fun store(scopes: Set<String> = GoogleScopes.signIn, id: String = ana.loginId, email: String? = ana.email) =
        secrets.writeObject(
            SecretKeys.googleLogin(id),
            GoogleLoginGrant(id, email, grantedScopes = scopes.sorted(), updatedAt = clock.now()),
        )

    // Signing in

    @Test
    fun aSignInAsksForTheBaseScopesAndKeepsNoToken() = runTest {
        val result = logins().signIn(ProviderType.GOOGLE_PLAY)
        val login = assertIs<GoogleSignInResult.SignedIn>(result).login
        assertEquals(GoogleLogin(ana.loginId, ana.email), login)
        val request = authorizer.requests.single()
        assertEquals(GoogleScopes.signIn, request.scopes)
        assertNull(request.account)
        val grant = stored()
        assertEquals(GoogleScopes.signIn.sorted(), grant?.grantedScopes)
        assertEquals("", grant?.refreshToken)
        assertFalse(authorizer.issued.any { it in grant.toString() })
    }

    @Test
    fun aCheckboxLeftEmptyIsNamedForTheServiceThatNeedsIt() = runTest {
        authorizer.leftOut = setOf(GoogleScopes.ANDROID_PUBLISHER, GoogleScopes.FIREBASE_MESSAGING)
        val play = assertIs<GoogleSignInResult.SignedIn>(logins().signIn(ProviderType.GOOGLE_PLAY)).login
        assertEquals(listOf(UiText.of(Res.string.google_play_releases_reviews_and_users)), play.missingFeatures)
        assertFalse(play.isMissingRequiredAccess)
        val firebase = assertIs<GoogleSignInResult.SignedIn>(logins().signIn(ProviderType.FIREBASE)).login
        assertEquals(listOf(UiText.of(Res.string.cloud_messaging)), firebase.missingFeatures)
        assertFalse(firebase.isNew)
    }

    @Test
    fun withoutTheListOfAppsNothingCanBeAdded() = runTest {
        authorizer.leftOut = setOf(GoogleScopes.PLAY_REPORTING)
        val logins = logins()
        val login = assertIs<GoogleSignInResult.SignedIn>(logins.signIn(ProviderType.GOOGLE_PLAY)).login
        assertTrue(login.isMissingRequiredAccess)
        assertEquals(listOf(UiText.of(Res.string.google_play_app_list)), login.missingFeatures)

        authorizer.leftOut = emptySet()
        val granted = assertIs<GoogleSignInResult.SignedIn>(logins.grantMissingAccess(login, ProviderType.GOOGLE_PLAY)).login
        assertEquals(emptyList(), granted.missingFeatures)
        // The same person is asked, not whoever comes first.
        assertEquals(
            ana.loginId,
            authorizer.requests
                .last()
                .account
                ?.loginId,
        )
    }

    @Test
    fun anotherPersonDoesNotTakeTheLoginOver() = runTest {
        store()
        identity = Outcome.Success(GoogleIdentity("bo", "bo@northwind.example"))
        val failure = assertIs<GoogleSignInResult.Failed>(logins().signIn(ProviderType.FIREBASE, expectedLoginId = ana.loginId))
        assertEquals(UiText.of(Res.string.you_signed_in_with_a_different_google, ana.email.orEmpty()), failure.message)
        assertNull(stored("bo"))
    }

    @Test
    fun signingInAgainRenewsAnExpiredLoginWithTheScopesItHad() = runTest {
        allowSensitiveScopes()
        store(GoogleScopes.signIn + GoogleScopes.CLOUD_PLATFORM)
        status.markExpired(ana.loginId)
        val result = logins().signIn(ProviderType.FIREBASE, expectedLoginId = ana.loginId)
        assertFalse(assertIs<GoogleSignInResult.SignedIn>(result).login.isNew)
        assertTrue(GoogleScopes.CLOUD_PLATFORM in authorizer.requests.single().scopes)
        assertFalse(status.isExpired(ana.loginId))
    }

    @Test
    fun aClosedPageChangesNothing() = runTest {
        authorizer.next = GoogleAuthorization.Cancelled
        assertEquals(GoogleSignInResult.Cancelled, logins().signIn(ProviderType.FIREBASE))
        assertEquals(emptySet(), secrets.keys())
    }

    @Test
    fun aLoginThatNobodyCanNameIsNotKept() = runTest {
        identity = Outcome.Failure(AppError.Unauthorized())
        val failure = assertIs<GoogleSignInResult.Failed>(logins().signIn(ProviderType.FIREBASE))
        assertEquals(UiText.of(Res.string.google_returned_an_unexpected_answer_try), failure.message)
        // Play services would hand out the same dead token on the next try.
        assertEquals(authorizer.issued, authorizer.discarded)

        identity = Outcome.Failure(AppError.Network())
        val offline = assertIs<GoogleSignInResult.Failed>(logins().signIn(ProviderType.FIREBASE))
        assertEquals(UiText.of(Res.string.no_connection_to_google_check_your), offline.message)
        assertEquals(emptySet(), secrets.keys())
    }

    // Sensitive scopes

    @Test
    fun aSensitiveScopeIsAskedForOnlyWithTheFlag() = runTest {
        store()
        val logins = logins()
        assertFalse(logins.hasAccess(ana.loginId, GoogleSensitiveAccess.REMOTE_CONFIG))
        val refused = assertIs<GoogleSignInResult.Failed>(logins.requestAccess(ana.loginId, GoogleSensitiveAccess.REMOTE_CONFIG))
        assertEquals(AppError.Refused.Reason.FEATURE_OFF, assertIs<AppError.Refused>(refused.error).reason)
        assertEquals(emptyList(), authorizer.requests)

        allowSensitiveScopes()
        val granted = assertIs<GoogleSignInResult.SignedIn>(logins.requestAccess(ana.loginId, GoogleSensitiveAccess.REMOTE_CONFIG))
        assertEquals(emptyList(), granted.login.missingFeatures)
        assertEquals(GoogleScopes.signIn + GoogleScopes.CLOUD_PLATFORM, authorizer.requests.single().scopes)
        assertTrue(logins.hasAccess(ana.loginId, GoogleSensitiveAccess.REMOTE_CONFIG))
        assertFalse(logins.hasAccess(ana.loginId, GoogleSensitiveAccess.ANALYTICS))
    }

    @Test
    fun aSensitiveScopeLeftOutIsTold() = runTest {
        allowSensitiveScopes()
        store()
        authorizer.leftOut = setOf(GoogleScopes.CLOUD_PLATFORM)
        val result = assertIs<GoogleSignInResult.SignedIn>(logins().requestAccess(ana.loginId, GoogleSensitiveAccess.REMOTE_CONFIG))
        assertEquals(listOf(UiText.of(Res.string.remote_config)), result.login.missingFeatures)
        assertEquals(GoogleScopes.signIn.sorted(), stored()?.grantedScopes)
    }

    @Test
    fun aScopeAlreadyGrantedIsUsedWithoutTheFlagButNotAskedForAgain() = runTest {
        store(GoogleScopes.signIn + GoogleScopes.CLOUD_PLATFORM)
        val logins = logins()
        assertTrue(logins.hasAccess(ana.loginId, GoogleSensitiveAccess.REMOTE_CONFIG))
        logins.accessToken(ana.loginId)
        assertTrue(GoogleScopes.CLOUD_PLATFORM in authorizer.renewed.single().grantedScopes)
        logins.signIn(ProviderType.FIREBASE, expectedLoginId = ana.loginId)
        assertEquals(GoogleScopes.signIn, authorizer.requests.single().scopes)
    }

    @Test
    fun aLoginThatIsGoneHasToSignInNotToAllowMore() = runTest {
        allowSensitiveScopes()
        assertTrue(logins().hasAccess("gone", GoogleSensitiveAccess.ANALYTICS))
        val failure = assertIs<GoogleSignInResult.Failed>(logins().requestAccess("gone", GoogleSensitiveAccess.ANALYTICS))
        assertEquals(AppError.Refused.Reason.GOOGLE_SESSION_EXPIRED, assertIs<AppError.Refused>(failure.error).reason)
    }

    // Tokens

    @Test
    fun aTokenIsUsedUntilItIsAboutToExpire() = runTest {
        store()
        val logins = logins()
        val first = logins.accessToken(ana.loginId)
        clock.advanceBy(54.minutes)
        assertEquals(first, logins.accessToken(ana.loginId))
        clock.advanceBy(1.minutes)
        assertTrue(first != logins.accessToken(ana.loginId))
        assertEquals(2, authorizer.renewed.size)
    }

    @Test
    fun aTokenIsNotKeptLongerThanThePlatformSays() = runTest {
        store()
        authorizer.lifetime = 5.minutes + 30.seconds
        val logins = logins()
        logins.accessToken(ana.loginId)
        clock.advanceBy(31.seconds)
        logins.accessToken(ana.loginId)
        assertEquals(2, authorizer.renewed.size)
    }

    @Test
    fun everyoneWaitsForTheSameRenewal() = runTest {
        store()
        val gate = CompletableDeferred<Unit>()
        authorizer.gate = gate
        val logins = logins()
        val first = async { logins.accessToken(ana.loginId) }
        val others = List(4) { async { logins.accessToken(ana.loginId) } }
        runCurrent()
        // Who asked first may leave: the others still get their answer.
        first.cancel()
        gate.complete(Unit)
        assertEquals(1, others.map { it.await() }.toSet().size)
        assertEquals(1, authorizer.renewed.size)
    }

    @Test
    fun twoLoginsDoNotShareTokens() = runTest {
        store()
        store(id = "bo", email = "bo@northwind.example")
        val logins = logins()
        assertTrue(logins.accessToken(ana.loginId) != logins.accessToken("bo"))
        assertEquals(listOf(ana.email, "bo@northwind.example"), authorizer.renewed.map { it.email })
    }

    @Test
    fun aRefusedTokenIsNotGivenAgain() = runTest {
        store()
        val logins = logins()
        val first = logins.accessToken(ana.loginId)
        logins.invalidate(ana.loginId)
        assertTrue(first != logins.accessToken(ana.loginId))
    }

    @Test
    fun aGrantThatIsGoneMarksTheLoginAndASuccessHealsIt() = runTest {
        store()
        val logins = logins()
        authorizer.renewal = GoogleAuthorization.ConsentNeeded
        val refused = assertFailsWith<AppError.Refused> { logins.accessToken(ana.loginId) }
        assertEquals(AppError.Refused.Reason.GOOGLE_SESSION_EXPIRED, refused.reason)
        assertTrue(status.isExpired(ana.loginId))
        // What is known of the login stays: signing in again needs its e-mail.
        assertEquals(ana.email, stored()?.email)

        authorizer.renewal = null
        logins.accessToken(ana.loginId)
        assertFalse(status.isExpired(ana.loginId))
    }

    @Test
    fun aFailureThatIsNotAboutTheLoginDoesNotMarkIt() = runTest {
        store()
        val logins = logins()
        authorizer.renewal = GoogleAuthorization.Failed(GoogleAuthorizationFailure.NO_CONNECTION)
        assertFailsWith<AppError.Network> { logins.accessToken(ana.loginId) }
        authorizer.renewal = GoogleAuthorization.Failed(GoogleAuthorizationFailure.TEMPORARY)
        assertFailsWith<AppError.Server> { logins.accessToken(ana.loginId) }
        secrets.unreadable = SecretRead.Reason.LOCKED
        assertFailsWith<AppError.Storage> { logins.accessToken(ana.loginId) }
        assertFalse(status.isExpired(ana.loginId))
    }

    @Test
    fun aPermissionTakenBackAtGoogleIsNoticed() = runTest {
        store(GoogleScopes.signIn + GoogleScopes.ANALYTICS_READ_ONLY)
        authorizer.leftOut = setOf(GoogleScopes.ANALYTICS_READ_ONLY)
        val logins = logins()
        logins.accessToken(ana.loginId)
        assertFalse(logins.hasAccess(ana.loginId, GoogleSensitiveAccess.ANALYTICS))
    }

    @Test
    fun aRenewalThatBeganBeforeASignInDoesNotUndoIt() = runTest {
        allowSensitiveScopes()
        store()
        val gate = CompletableDeferred<Unit>()
        authorizer.gate = gate
        val logins = logins()
        val old = async { logins.accessToken(ana.loginId) }
        runCurrent()
        logins.requestAccess(ana.loginId, GoogleSensitiveAccess.REMOTE_CONFIG)
        gate.complete(Unit)
        val token = old.await()
        assertTrue(logins.hasAccess(ana.loginId, GoogleSensitiveAccess.REMOTE_CONFIG))
        assertTrue(token != logins.accessToken(ana.loginId))
    }

    // Leaving

    @Test
    fun signingOutForgetsTheLoginAndTellsGoogle() = runTest {
        store()
        status.markExpired(ana.loginId)
        val logins = logins()
        logins.signOut(ana.loginId)
        assertEquals(listOf(ana.loginId), authorizer.revoked.map { it.loginId })
        assertEquals(emptySet(), secrets.keys())
        assertFalse(status.isExpired(ana.loginId))
        assertFailsWith<AppError.Refused> { logins.accessToken(ana.loginId) }
    }

    @Test
    fun aGoogleThatDoesNotAnswerDoesNotHoldTheSignOut() = runTest {
        store()
        authorizer.onRevoke = { awaitCancellation() }
        logins().signOut(ana.loginId)
        assertEquals(emptySet(), secrets.keys())
    }

    @Test
    fun noSecretIsPrinted() {
        val granted = GoogleAuthorization.Granted("token-1", emptySet(), ana, refreshToken = "refresh-1")
        assertEquals("Granted(…)", granted.toString())
    }

    private companion object {
        fun sensitiveScopes(isOn: Boolean) =
            FlagSnapshot(mapOf(FeatureFlag.GOOGLE_SENSITIVE_SCOPES to ResolvedFlag(isOn, FlagSource.DEFAULT)))

        val ana = GoogleIdentity("ana", "ana@northwind.example")
    }
}

/** Google as a test wants it to answer. It grants what is asked, without [leftOut]. */
internal class ScriptedAuthorizer : GoogleAuthorizer {
    override var isConfigured = true
    var leftOut: Set<String> = emptySet()
    var next: GoogleAuthorization? = null
    var renewal: GoogleAuthorization? = null
    var lifetime: Duration? = null
    var gate: CompletableDeferred<Unit>? = null
    var onRevoke: suspend () -> Unit = {}

    val requests = mutableListOf<GoogleAuthorizationRequest>()
    val renewed = mutableListOf<GoogleLoginGrant>()
    val issued = mutableListOf<String>()
    val discarded = mutableListOf<String>()
    val revoked = mutableListOf<GoogleLoginGrant>()

    private fun token() = "token-${issued.size + 1}".also(issued::add)

    override suspend fun authorize(request: GoogleAuthorizationRequest): GoogleAuthorization {
        requests += request
        return next ?: GoogleAuthorization.Granted(token(), request.scopes - leftOut)
    }

    override suspend fun renew(grant: GoogleLoginGrant): GoogleAuthorization {
        renewed += grant
        gate?.await()
        return renewal ?: GoogleAuthorization.Granted(token(), grant.grantedScopes.toSet() - leftOut, lifetime = lifetime)
    }

    override suspend fun discard(token: String) {
        discarded += token
    }

    override suspend fun revoke(grant: GoogleLoginGrant) {
        revoked += grant
        onRevoke()
    }
}
