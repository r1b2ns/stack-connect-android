package one.zerosixteen.stackconnect.core.providers.errors

import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.AppError.Refused.Reason
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.an_item_with_the_same_value_already
import one.zerosixteen.stackconnect.core.resources.one_of_the_fields_has_an_invalid_value
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class AppStoreErrorsTest {
    private fun body(code: String, detail: String = "", title: String = "") =
        """{"errors":[{"status":"409","code":"$code","title":"$title","detail":"$detail"}]}"""

    private fun conflict(code: String, detail: String = "") = AppError.Server(409, detail = body(code, detail))

    private val limit = AppError.Server(
        409,
        detail = """{"errors":[{"status":"409","code":"STATE_ERROR.ENTITY_STATE_INVALID","title":"Not in valid state.",
            "detail":"This resource cannot be reviewed, please check associated errors to see why.","meta":{"associatedErrors":{
            "/apps/1":[{"code":"STATE_ERROR.CONCURRENT_REVIEW_SUBMISSION_LIMIT_EXCEEDED","detail":"maximum limit=5"}]}}}]}""",
    )

    @Test
    fun agreementsAreFoundByCodeOrByWord() {
        assertTrue(AppStoreErrors.isPendingAgreement(AppError.Refused(Reason.PENDING_AGREEMENTS)))
        assertTrue(AppStoreErrors.isPendingAgreement(AppError.Forbidden(body("FORBIDDEN.REQUIRED_AGREEMENTS_MISSING_OR_EXPIRED"))))
        assertTrue(AppStoreErrors.isPendingAgreement(AppError.Forbidden(body("OTHER", "Your Paid Apps Agreement is pending."))))
        assertFalse(AppStoreErrors.isPendingAgreement(AppError.Forbidden(body("FORBIDDEN_ERROR", "Not permitted."))))
        assertFalse(AppStoreErrors.isPendingAgreement(AppError.Unauthorized(body("OTHER", "agreement"))))
        assertFalse(AppStoreErrors.isPendingAgreement(AppError.Server(500, detail = body("OTHER", "agreement"))))
    }

    @Test
    fun forbiddenNeedsTheStatusAndTheCode() {
        assertTrue(AppStoreErrors.isForbidden(AppError.Forbidden(body("FORBIDDEN_ERROR"))))
        assertFalse(AppStoreErrors.isForbidden(AppError.Forbidden(body("CONFLICT_ERROR"))))
        assertFalse(AppStoreErrors.isForbidden(AppError.Unauthorized(body("FORBIDDEN_ERROR"))))
    }

    @Test
    fun theSubmissionLimitIsBelowAGeneralCode() {
        assertTrue(AppStoreErrors.isConcurrentSubmissionLimit(limit))
        assertFalse(AppStoreErrors.isConcurrentSubmissionLimit(conflict("CONFLICT_ERROR")))
        assertEquals(listOf<Any>(5), assertIs<UiText.Resource>(AppStoreErrors.text(limit)).arguments)
    }

    @Test
    fun rolesKeepTheWordsOfApple() {
        for (detail in listOf(
            "The user can't have provisioning privilege.",
            "The 'CREATE_APPS' role cannot be assigned.",
            "Only these roles are allowed for this user: READ_ONLY, SALES, DEVELOPER.",
        )) {
            assertEquals(UiText.Plain(detail), AppStoreErrors.text(conflict("ENTITY_ERROR.ATTRIBUTE.INVALID", detail)))
        }
        assertEquals(
            UiText.of(Res.string.one_of_the_fields_has_an_invalid_value),
            AppStoreErrors.text(conflict("ENTITY_ERROR.ATTRIBUTE.INVALID")),
        )
        assertEquals(UiText.of(Res.string.an_item_with_the_same_value_already), AppStoreErrors.text(conflict("CONFLICT_ERROR")))
    }

    @Test
    fun certificatesNameTheProfileType() {
        val detail = "There are no current certificates on this team compatible with MAC_APP_DIRECT profiles"
        assertEquals(listOf<Any>("Mac Direct"), assertIs<UiText.Resource>(AppStoreErrors.text(conflict("X", detail))).arguments)
        assertEquals("Watch App Store", profileTypeName("WATCH_APP_STORE"))
    }

    @Test
    fun capabilitiesNameTheFeature() {
        val detail = "The bundle does not allow changes to the 'Push Notifications' feature"
        assertEquals(listOf<Any>("Push Notifications"), assertIs<UiText.Resource>(AppStoreErrors.text(conflict("X", detail))).arguments)
    }

    @Test
    fun anUnknownAnswerShowsWhatAppleSaid() {
        assertEquals(UiText.Plain("Try later"), AppStoreErrors.text(AppError.Server(418, detail = body("NEW", "Try later"))))
        assertEquals(
            ErrorText(UiText.Plain("Not allowed"), "Because"),
            AppStoreErrors.verbatim(AppError.Server(409, detail = body("NEW", "Because", "Not allowed"))),
        )
    }
}
