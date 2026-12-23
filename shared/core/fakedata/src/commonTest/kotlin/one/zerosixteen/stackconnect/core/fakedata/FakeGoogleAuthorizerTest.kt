package one.zerosixteen.stackconnect.core.fakedata

import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.providers.google.GoogleAuthorization
import one.zerosixteen.stackconnect.core.providers.google.GoogleAuthorizationRequest
import one.zerosixteen.stackconnect.core.providers.google.GoogleScopes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs

class FakeGoogleAuthorizerTest {
    private val request = GoogleAuthorizationRequest(GoogleScopes.signIn)

    @Test
    fun theFirstAnswerIsTheOneOfTheSwitch() = runTest {
        val mode = FakeDataMode.parse(mapOf("StackFakeData" to "YES", "StackFakeGoogleSignIn" to "partial", "StackFakeGoogleLogin" to "YES"))
        assertEquals(true to FakeGoogleAnswer.PARTIAL, mode.seedsGoogleLogin to mode.googleAnswer)
        val google = FakeGoogleAuthorizer(mode.googleAnswer)
        assertFalse(GoogleScopes.ANDROID_PUBLISHER in assertIs<GoogleAuthorization.Granted>(google.authorize(request)).scopes)
        assertEquals(GoogleScopes.signIn, assertIs<GoogleAuthorization.Granted>(google.authorize(request)).scopes)
        assertEquals(FakeGoogleAnswer.EVERYTHING, FakeDataMode.parse(mapOf("StackFakeData" to "YES")).googleAnswer)
    }

    @Test
    fun anotherAccountIsAnotherPerson() = runTest {
        val google = FakeGoogleAuthorizer()

        suspend fun who(isSwitching: Boolean) =
            assertIs<GoogleAuthorization.Granted>(google.authorize(GoogleAuthorizationRequest(GoogleScopes.signIn, isSwitching = isSwitching)))
                .identity
                ?.email
        assertEquals(FAKE_GOOGLE_EMAIL, who(isSwitching = false))
        assertEquals("casey.morgan@mail.example", who(isSwitching = true))
        assertEquals(FAKE_GOOGLE_EMAIL, who(isSwitching = true))
    }
}
