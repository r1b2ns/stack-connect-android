package one.zerosixteen.stackconnect.core.providers.google

import android.app.Activity
import android.app.PendingIntent
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult
import androidx.test.core.app.ApplicationProvider
import com.google.android.gms.auth.api.identity.AuthorizationClient
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.RevokeAccessRequest
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Status
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.model.GoogleLoginGrant
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class PlayServicesAuthorizerTest {
    private val google = FakePlayServices()
    private var page: ConsentResult = ConsentResult.Closed
    private var pages = 0
    private val scopes = setOf(GoogleScopes.FIREBASE, GoogleScopes.PLAY_REPORTING)
    private val ana =
        GoogleLoginGrant("ana", "ana@northwind.example", grantedScopes = scopes.sorted(), updatedAt = Instant.fromEpochSeconds(0))

    private fun TestScope.authorizer() = PlayServicesAuthorizer(UnconfinedTestDispatcher(testScheduler), { google }, { true }) {
        pages++
        page
    }

    @Test
    fun aNewLoginChoosesTheAccountOnThePage() = runTest {
        google.answers += google.page()
        page = ConsentResult.Answered(Intent())
        google.fromPage = { result("token", scopes.take(1)) }
        val granted = assertIs<GoogleAuthorization.Granted>(authorizer().authorize(GoogleAuthorizationRequest(scopes)))
        assertEquals(scopes.take(1).toSet(), granted.scopes)
        // It can come from the cache of Play services: nobody knows how old it is.
        assertNull(granted.lifetime)
        val request = google.requests.single()
        assertEquals(AuthorizationRequest.Prompt.SELECT_ACCOUNT, request.prompt)
        assertNull(request.account)
        assertEquals(scopes, request.requestedScopes.map { it.scopeUri }.toSet())
    }

    @Test
    fun aClosedPageIsACancel() = runTest {
        google.answers += google.page()
        assertEquals(GoogleAuthorization.Cancelled, authorizer().authorize(GoogleAuthorizationRequest(scopes)))
    }

    @Test
    fun aRefusalOfThePageIsRead() = runTest {
        page = ConsentResult.Answered(Intent())
        mapOf(
            CommonStatusCodes.CANCELED to GoogleAuthorization.Cancelled,
            CommonStatusCodes.NETWORK_ERROR to GoogleAuthorization.Failed(GoogleAuthorizationFailure.NO_CONNECTION),
            CommonStatusCodes.DEVELOPER_ERROR to GoogleAuthorization.Failed(GoogleAuthorizationFailure.NOT_AVAILABLE),
            CommonStatusCodes.INTERNAL_ERROR to GoogleAuthorization.Failed(GoogleAuthorizationFailure.TEMPORARY),
        ).forEach { (code, expected) ->
            google.answers += google.page()
            google.fromPage = { throw ApiException(Status(code)) }
            assertEquals(expected, authorizer().authorize(GoogleAuthorizationRequest(scopes)))
        }
    }

    @Test
    fun moreAccessIsAskedOfTheSameAccount() = runTest {
        google.answers += google.page()
        page = ConsentResult.Answered(Intent())
        google.fromPage = { result("token", scopes) }
        authorizer().authorize(GoogleAuthorizationRequest(scopes, ana))
        assertEquals(
            "ana@northwind.example",
            google.requests
                .single()
                .account
                ?.name,
        )
        assertEquals(
            "com.google",
            google.requests
                .single()
                .account
                ?.type,
        )
    }

    @Test
    fun anAccountThatLeftTheDeviceCanBeAddedOnThePage() = runTest {
        google.answers += google.failure(CommonStatusCodes.INVALID_ACCOUNT)
        google.answers += google.page()
        authorizer().authorize(GoogleAuthorizationRequest(scopes, ana))
        assertEquals(1, pages)
        assertEquals(AuthorizationRequest.Prompt.SELECT_ACCOUNT, google.requests.last().prompt)
    }

    @Test
    fun aRenewalDropsTheTokenOfTheCacheAndShowsNothing() = runTest {
        google.answers += Tasks.forResult(result("old", scopes))
        google.answers += Tasks.forResult(result("new", scopes))
        val granted = assertIs<GoogleAuthorization.Granted>(authorizer().renew(ana))
        assertEquals("new", granted.token)
        assertEquals(1.hours, granted.lifetime)
        assertEquals(listOf("old"), google.cleared)
        assertEquals(listOf<String?>("ana@northwind.example", "ana@northwind.example"), google.requests.map { it.account?.name })
        assertEquals(0, pages)
    }

    @Test
    fun aRenewalThatNeedsThePageSaysSoWithoutOpeningIt() = runTest {
        // The cache still had a token, and the user took the access back meanwhile.
        google.answers += Tasks.forResult(result("old", scopes))
        google.answers += google.page()
        assertEquals(GoogleAuthorization.ConsentNeeded, authorizer().renew(ana))
        google.answers += google.failure(CommonStatusCodes.SIGN_IN_REQUIRED)
        assertEquals(GoogleAuthorization.ConsentNeeded, authorizer().renew(ana))
        assertEquals(0, pages)
        // Without a name it would be the token of someone else.
        assertEquals(GoogleAuthorization.ConsentNeeded, authorizer().renew(ana.copy(email = null)))
        assertEquals(3, google.requests.size)
    }

    @Test
    fun aRenewalWithoutNetworkIsNotAnExpiredLogin() = runTest {
        google.answers += google.failure(CommonStatusCodes.NETWORK_ERROR)
        assertEquals(GoogleAuthorization.Failed(GoogleAuthorizationFailure.NO_CONNECTION), authorizer().renew(ana))
    }

    @Test
    fun revokingNamesTheAccountAndNeverFails() = runTest {
        authorizer().revoke(ana)
        assertEquals(
            "ana@northwind.example",
            google.revoked
                .single()
                .account.name,
        )
        google.revokeFails = true
        authorizer().revoke(ana)
    }

    @Test
    fun whatComesBackFromThePageIsTold() {
        assertEquals(ConsentResult.Closed, consentResult(Activity.RESULT_CANCELED, null))
        assertEquals(ConsentResult.DidNotOpen, consentResult(Activity.RESULT_OK, null))
        assertIs<ConsentResult.Answered>(consentResult(Activity.RESULT_CANCELED, Intent()))
        val broken = Intent().putExtra(StartIntentSenderForResult.EXTRA_SEND_INTENT_EXCEPTION, "x")
        assertEquals(ConsentResult.DidNotOpen, consentResult(Activity.RESULT_CANCELED, broken))
    }
}

private fun result(token: String?, scopes: Collection<String>, page: PendingIntent? = null) =
    AuthorizationResult(null, token, null, scopes.toList(), null, page, null)

/** Answers in the order the test wrote. */
private class FakePlayServices : AuthorizationClient {
    val answers = ArrayDeque<Task<AuthorizationResult>>()
    val requests = mutableListOf<AuthorizationRequest>()
    val cleared = mutableListOf<String>()
    val revoked = mutableListOf<RevokeAccessRequest>()
    var revokeFails = false
    var fromPage: () -> AuthorizationResult = { error("The page was not read") }

    fun page(): Task<AuthorizationResult> {
        val intent = PendingIntent.getActivity(ApplicationProvider.getApplicationContext(), 0, Intent("page"), PendingIntent.FLAG_IMMUTABLE)
        return Tasks.forResult(result(null, emptyList(), intent))
    }

    fun failure(code: Int): Task<AuthorizationResult> = Tasks.forException(ApiException(Status(code)))

    override fun authorize(request: AuthorizationRequest): Task<AuthorizationResult> {
        requests += request
        return answers.removeFirst()
    }

    override fun getAuthorizationResultFromIntent(data: Intent?): AuthorizationResult = fromPage()

    override fun clearToken(request: ClearTokenRequest): Task<Void> {
        cleared += request.token
        return Tasks.forResult(null)
    }

    override fun revokeAccess(request: RevokeAccessRequest): Task<Void> {
        revoked += request
        return if (revokeFails) Tasks.forException(ApiException(Status(CommonStatusCodes.NETWORK_ERROR))) else Tasks.forResult(null)
    }

    override fun getApiKey(): Nothing = error("Not used")
}
