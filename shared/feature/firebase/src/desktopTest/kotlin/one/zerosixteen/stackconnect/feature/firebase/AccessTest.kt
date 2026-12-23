package one.zerosixteen.stackconnect.feature.firebase

import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.fakedata.FAKE_GOOGLE_LOGIN_ID
import one.zerosixteen.stackconnect.core.model.FirebaseCredentials
import one.zerosixteen.stackconnect.core.model.GoogleLoginGrant
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.providers.AccountIssue
import one.zerosixteen.stackconnect.core.providers.firebase.FirebaseConnection
import one.zerosixteen.stackconnect.core.providers.google.GoogleLogin
import one.zerosixteen.stackconnect.core.providers.google.GoogleSensitiveAccess
import one.zerosixteen.stackconnect.core.providers.google.GoogleSignInResult
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.secrets.SecretKeys
import one.zerosixteen.stackconnect.core.secrets.SecretStore
import one.zerosixteen.stackconnect.core.secrets.writeObject
import one.zerosixteen.stackconnect.core.sync.data.credentials
import one.zerosixteen.stackconnect.feature.firebase.apps.AppListViewModel
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseAccess
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseArea
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseFailure
import one.zerosixteen.stackconnect.feature.firebase.common.GrantResult
import one.zerosixteen.stackconnect.feature.firebase.common.compose
import one.zerosixteen.stackconnect.feature.firebase.config.ParameterListViewModel
import org.koin.core.parameter.parametersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock

private const val EMAIL = "ana@northwind.example"

class AccessTest {
    private suspend fun Demo.explain(error: AppError, area: FirebaseArea) =
        koin.get<FirebaseAccess>().explain(NORTHWIND, error, area, TRAILHEAD)

    /** The account signs in with Google instead of a key. */
    private suspend fun Demo.useGoogleLogin() {
        val secrets = koin.get<SecretStore>()
        secrets.writeObject(SecretKeys.credentials(NORTHWIND), FirebaseCredentials("", googleLoginId = FAKE_GOOGLE_LOGIN_ID))
        secrets.writeObject(
            SecretKeys.googleLogin(FAKE_GOOGLE_LOGIN_ID),
            GoogleLoginGrant(FAKE_GOOGLE_LOGIN_ID, EMAIL, "refresh", updatedAt = Clock.System.now()),
        )
    }

    @Test
    fun aMissingRoleNamesTheAccountAndWhereToGiveIt() = demoTest {
        val failure = assertIs<FirebaseFailure.Refused>(explain(AppError.Forbidden("no"), FirebaseArea.REMOTE_CONFIG))
        assertEquals("https://console.cloud.google.com/iam-admin/iam?project=$TRAILHEAD", failure.link?.url)
        val email = assertNotNull(failure.email)
        val message = assertNotNull(failure.request).compose()
        assertTrue(email in message.text)
        assertTrue(TRAILHEAD in message.subject)
    }

    @Test
    fun aDisabledApiCanOnlyBeTurnedOnInTheProjectOfTheUser() = demoTest {
        val error = AppError.Refused(AppError.Refused.Reason.API_DISABLED, link = "https://console.cloud.google.com/apis/x")
        val own = assertIs<FirebaseFailure.Refused>(explain(error, FirebaseArea.MESSAGING))
        assertEquals(error.link, own.link?.url)
        useGoogleLogin()
        assertIs<FirebaseFailure.Other>(explain(error, FirebaseArea.MESSAGING))
    }

    @Test
    fun aMissingPermissionIsAskedForOnlyWithTheFlag() = demoTest {
        val error = AppError.Refused(AppError.Refused.Reason.SCOPE_MISSING)
        useGoogleLogin()
        assertEquals(FirebaseFailure.Grant(FirebaseArea.ANALYTICS, EMAIL), explain(error, FirebaseArea.ANALYTICS))
        flags.enabled = emptySet()
        assertIs<FirebaseFailure.KeyRequired>(explain(error, FirebaseArea.ANALYTICS))
        assertIs<FirebaseFailure.SignIn>(explain(error, FirebaseArea.PROJECTS))
    }

    @Test
    fun aPermissionIsAskedForWhereItIsNeeded() = demoTest {
        val access = koin.get<FirebaseAccess>()
        // A key has every permission.
        assertNull(access.missingAccess(NORTHWIND, FirebaseArea.REMOTE_CONFIG))
        useGoogleLogin()
        assertNull(access.missingAccess(NORTHWIND, FirebaseArea.MESSAGING))
        assertIs<AppError.Refused>(access.missingAccess(NORTHWIND, FirebaseArea.ANALYTICS))

        var reads = 0
        answer { connection ->
            reads++
            connection
        }
        val model = keep(koin.get<ParameterListViewModel> { parametersOf(NORTHWIND, TRAILHEAD) })
        model.state.until { it.load.failure == FirebaseFailure.Grant(FirebaseArea.REMOTE_CONFIG, EMAIL) }
        assertEquals(0, reads, "Google is not asked for what it cannot give")
        model.grantAccess()
        model.state.until { it.load.failure == null && !it.load.isSyncing && reads > 0 }
        assertEquals(setOf(GoogleSensitiveAccess.REMOTE_CONFIG), google.granted)
    }

    @Test
    fun theScreenReadsAgainAfterTheAccountSignedInAgain() = demoTest {
        useGoogleLogin()
        val expired = AppError.Refused(AppError.Refused.Reason.GOOGLE_SESSION_EXPIRED)
        val preferences = koin.get<PreferenceStore>()
        preferences.set(PreferenceKeys.expiredGoogleLoginIds, setOf(FAKE_GOOGLE_LOGIN_ID))
        answer { real ->
            object : FirebaseConnection by real {
                override suspend fun apps(projectId: String) = Outcome.Failure(expired)
            }
        }
        val model = keep(koin.get<AppListViewModel> { parametersOf(NORTHWIND, TRAILHEAD) })
        model.state.until { it.load.failure is FirebaseFailure.SignIn }
        answer { it }
        // As the wizard does it: the new login first, then the mark goes.
        useGoogleLogin()
        preferences.set(PreferenceKeys.expiredGoogleLoginIds, emptySet())
        model.state.until { it.load.failure == null && !it.load.isSyncing && !it.apps.isNullOrEmpty() }
    }

    @Test
    fun aPermissionThatIsNotGivenIsExplained() = demoTest {
        val access = koin.get<FirebaseAccess>()

        suspend fun grant(result: GoogleSignInResult): GrantResult {
            google.result = result
            return access.grant(NORTHWIND, FirebaseArea.ANALYTICS)
        }
        useGoogleLogin()
        assertEquals(GrantResult.Refused(null), grant(GoogleSignInResult.Cancelled))
        val left = GoogleLogin(FAKE_GOOGLE_LOGIN_ID, null, listOf(UiText.Plain("Analytics")), isNew = false)
        assertEquals(AnalyticsErrorCategory.SCOPE_DENIED, assertIs<GrantResult.Refused>(grant(GoogleSignInResult.SignedIn(left))).category)
        val expired = AppError.Refused(AppError.Refused.Reason.GOOGLE_SESSION_EXPIRED)
        assertIs<GrantResult.SignInNeeded>(grant(GoogleSignInResult.Failed(UiText.Plain("Expired"), expired)))
        val offline = grant(GoogleSignInResult.Failed(UiText.Plain("Offline"), AppError.Network()))
        assertEquals(UiText.Plain("Offline"), assertIs<GrantResult.Refused>(offline).message)
    }

    @Test
    fun theBannerFollowsTheAccount() = demoTest {
        val access = koin.get<FirebaseAccess>()
        assertEquals(emptyList(), access.observeIssues(NORTHWIND).first())
        useGoogleLogin()
        koin.get<PreferenceStore>().set(PreferenceKeys.expiredGoogleLoginIds, setOf(FAKE_GOOGLE_LOGIN_ID))
        access.observeIssues(NORTHWIND).until { it == listOf(AccountIssue.SIGN_IN_EXPIRED) }
        koin.get<SecretStore>().delete(SecretKeys.credentials(NORTHWIND))
        access.observeIssues(NORTHWIND).until { it == listOf(AccountIssue.MISSING_CREDENTIALS) }
    }
}
