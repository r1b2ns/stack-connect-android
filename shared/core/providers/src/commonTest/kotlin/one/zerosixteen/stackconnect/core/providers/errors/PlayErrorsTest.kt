package one.zerosixteen.stackconnect.core.providers.errors

import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.model.AccountAuthMethod
import one.zerosixteen.stackconnect.core.resources.UiText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlayErrorsTest {
    private val local = "local validation failed: developer ID \"abc\" is not numeric; request not sent to Google"
    private val login = PlayCaller.of(AccountAuthMethod.GOOGLE_SIGN_IN, "dev@example.com")

    @Test
    fun theKeyHidesItsParsingErrors() {
        assertNull(PlayErrors.text(AppError.Unauthorized("ASN.1 error at byte 12", isUnusable = true)).detail)
        assertEquals("Enable the API", PlayErrors.text(AppError.Unauthorized("  Enable the API\n")).detail)
        assertNull(PlayErrors.text(AppError.Unauthorized("  ")).detail)
    }

    @Test
    fun theCallerIsNamed() {
        assertEquals(PlayCaller.GoogleLogin(null), PlayCaller.of(AccountAuthMethod.GOOGLE_SIGN_IN, " "))
        for (error in listOf(AppError.Unauthorized(""), AppError.Forbidden(""))) {
            for (operation in listOf(PlayOperation.GENERAL, PlayOperation.INVITE_USER, PlayOperation.RELEASE_CHANGE)) {
                val titles = listOf(PlayCaller.ServiceAccount, PlayCaller.GoogleLogin(null), login)
                    .map { PlayErrors.text(error, operation, it).title }
                assertEquals(3, titles.distinct().size)
                assertEquals(listOf<Any>("dev@example.com"), assertIs<UiText.Resource>(titles.last()).arguments)
            }
        }
    }

    @Test
    fun aQuotaIsNeverAPermissionProblem() {
        val quota = AppError.RateLimited(
            detail = "Quota exceeded [RESOURCE_EXHAUSTED]; this is a Google Play API quota/rate limit, not a permission problem",
        )
        assertEquals("Quota exceeded [RESOURCE_EXHAUSTED]", PlayErrors.text(quota, PlayOperation.USERS).detail)
        assertEquals(PlayErrors.text(quota).title, PlayErrors.text(quota, PlayOperation.RELEASE_CHANGE).title)
        assertFalse(PlayErrors.asksForDeveloperId(quota))
    }

    @Test
    fun aRejectedDeveloperIdSaysWhatItLooksLike() {
        assertEquals(
            ErrorText(PlayErrors.invalidDeveloperId, local),
            PlayErrors.text(AppError.NotFound(local), PlayOperation.USERS),
        )
        assertNotEquals(PlayErrors.invalidDeveloperId, PlayErrors.text(AppError.NotFound("Not found"), PlayOperation.USERS).title)
        assertTrue(PlayErrors.asksForDeveloperId(AppError.NotFound(local)))
        assertTrue(PlayErrors.asksForDeveloperId(AppError.Unauthorized("x cannot access the developer account 12")))
        assertFalse(PlayErrors.asksForDeveloperId(AppError.Unauthorized("Token revoked")))
    }

    @Test
    fun onlyUsersShowTheServerText() {
        assertEquals("Internal", PlayErrors.text(AppError.Server(500, detail = "Internal"), PlayOperation.USER_CHANGE).detail)
        assertNull(PlayErrors.text(AppError.Server(500, detail = "Internal")).detail)
    }

    @Test
    fun releaseChangesRecognizeTheReview() {
        fun text(status: Int, message: String) = PlayErrors.text(AppError.Server(status, detail = message), PlayOperation.RELEASE_CHANGE)
        val rejected = text(400, "Version code 3 is used")
        assertEquals("Version code 3 is used", rejected.detail)
        val sending = text(400, "Changes cannot be sent: set changesNotSentForReview")
        val reviewing = text(409, "The app is being reviewed")
        assertEquals(3, setOf(rejected.title, sending.title, reviewing.title).size)
        assertNull(sending.detail)
        assertNull(reviewing.detail)
    }

    @Test
    fun invitesNeedAGoogleAccount() {
        fun text(message: String) = PlayErrors.text(AppError.Server(400, detail = message), PlayOperation.INVITE_USER)
        val refused = text("a@x.example is not a valid Google Account")
        assertNull(refused.detail)
        val checked = text("\"a@x\" is not a valid e-mail address; request not sent to Google")
        assertNotEquals(refused.title, checked.title)
        assertTrue(checked.detail != null)
    }

    @Test
    fun theDetailsOfARejectedIdShowEveryCharacter() {
        val call = PlayUsersCall(PlayUsersCall.Method.LIST, "12 3\u200B", callerEmail = "bot@example.iam.gserviceaccount.com")
        val lines = playErrorDetails(
            AppError.NotFound(local),
            PlayOperation.GENERAL,
            call,
        ).map { (it as UiText.Resource).arguments.firstOrNull() }
        assertEquals("developers.users.list", lines.first())
        assertTrue(404 in lines && local in lines)
        assertTrue("\"12 3\u200B\"" in lines && 5 in lines && "U+0020, U+200B" in lines)
        assertEquals("bot@example.iam.gserviceaccount.com", lines.last())
        assertEquals(4, playErrorDetails(AppError.Network(IllegalStateException("timed out")), PlayOperation.REPLY_TO_REVIEW).size)
    }

    @Test
    fun resourcePaths() {
        fun path(method: PlayUsersCall.Method) = PlayUsersCall(method, "1", "a@x.example", "com.x.one").resourcePath
        assertEquals("developers/1/users", path(PlayUsersCall.Method.INVITE))
        assertEquals("developers/1/users/a@x.example", path(PlayUsersCall.Method.DELETE))
        assertEquals("developers/1/users/a@x.example/grants/com.x.one", path(PlayUsersCall.Method.SET_GRANT))
        assertEquals(PlayOperation.USER_CHANGE, PlayUsersCall(PlayUsersCall.Method.DELETE_GRANT, "1").operation)
    }

    @Test
    fun secretsAreRemoved() {
        val keyId = "0123456789abcdef0123456789abcdef01234567"
        val leaky = "token ya29.a0AfB_byC-secret and Bearer abc.def-ghi {\"private_key_id\": \"$keyId\", \"private_key\": " +
            "\"-----BEGIN PRIVATE KEY-----\\nMIIEfake\\n-----END PRIVATE KEY-----\\n\"} access_token=sekret&x=1 " +
            "eyJhbGciOi.eyJzdWIi.c2lnbmF0 key $keyId bot@example.iam.gserviceaccount.com"
        val clean = withoutSecrets(leaky)
        for (secret in listOf("ya29.", "abc.def-ghi", keyId, "MIIEfake", "PRIVATE KEY", "sekret", "eyJhbGciOi")) {
            assertFalse(secret in clean, secret)
        }
        assertTrue("bot@example.iam.gserviceaccount.com" in clean)
    }
}
