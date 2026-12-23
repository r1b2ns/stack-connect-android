package one.zerosixteen.stackconnect.feature.firebase

import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.model.FirebaseCredentials
import one.zerosixteen.stackconnect.core.model.GoogleLoginGrant
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.providers.AccountIssue
import one.zerosixteen.stackconnect.core.secrets.SecretKeys
import one.zerosixteen.stackconnect.core.secrets.SecretStore
import one.zerosixteen.stackconnect.core.secrets.writeObject
import one.zerosixteen.stackconnect.core.sync.data.credentials
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseAccess
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseArea
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseFailure
import one.zerosixteen.stackconnect.feature.firebase.common.compose
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock

class AccessTest {
    private suspend fun Demo.explain(error: AppError, area: FirebaseArea) =
        koin.get<FirebaseAccess>().explain(NORTHWIND, error, area, TRAILHEAD)

    /** The account signs in with Google instead of a key. */
    private suspend fun Demo.useGoogleLogin() {
        val secrets = koin.get<SecretStore>()
        secrets.writeObject(SecretKeys.credentials(NORTHWIND), FirebaseCredentials("", googleLoginId = "login"))
        secrets.writeObject(
            SecretKeys.googleLogin("login"),
            GoogleLoginGrant("login", "ana@northwind.example", "refresh", updatedAt = Clock.System.now()),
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
        assertEquals(FirebaseFailure.Grant(FirebaseArea.ANALYTICS), explain(error, FirebaseArea.ANALYTICS))
        flags.enabled = emptySet()
        assertIs<FirebaseFailure.KeyRequired>(explain(error, FirebaseArea.ANALYTICS))
        assertIs<FirebaseFailure.SignIn>(explain(error, FirebaseArea.PROJECTS))
    }

    @Test
    fun theBannerFollowsTheAccount() = demoTest {
        val access = koin.get<FirebaseAccess>()
        assertNull(access.observeIssue(NORTHWIND).first())
        useGoogleLogin()
        koin.get<PreferenceStore>().set(PreferenceKeys.expiredGoogleLoginIds, setOf("login"))
        access.observeIssue(NORTHWIND).until { it == AccountIssue.SIGN_IN_EXPIRED }
        koin.get<SecretStore>().delete(SecretKeys.credentials(NORTHWIND))
        access.observeIssue(NORTHWIND).until { it == AccountIssue.MISSING_CREDENTIALS }
    }
}
