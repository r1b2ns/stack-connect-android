package one.zerosixteen.stackconnect.core.rustcore

import io.github.r1b2ns.stackcore.CodeHostCapability
import io.github.r1b2ns.stackcore.CodeHostException
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.AppError.Refused.Reason
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.seconds

class CodeHostExceptionsTest {
    @Test
    fun failuresOfTheRequestAreThoseOfAnyService() {
        assertIs<AppError.Unauthorized>(CodeHostException.InvalidToken().toAppError())
        assertIs<AppError.Forbidden>(CodeHostException.MissingScope().toAppError())
        assertIs<AppError.NotFound>(CodeHostException.NotFound().toAppError())
        assertIs<AppError.Offline>(CodeHostException.Offline().toAppError())
        assertIs<AppError.Network>(CodeHostException.Network("timeout").toAppError())
        assertEquals(502, assertIs<AppError.Server>(CodeHostException.Server(502u).toAppError()).status)
        assertIs<AppError.InvalidResponse>(CodeHostException.InvalidResponse("x").toAppError())
        assertIs<AppError.Unsupported>(CodeHostException.Unsupported(CodeHostCapability.STARRING).toAppError())
        assertIs<AppError.Validation>(CodeHostException.InvalidArgument("x").toAppError())
        assertEquals(60.seconds, assertIs<AppError.RateLimited>(CodeHostException.RateLimited(60).toAppError()).retryAfter)
        assertNull(assertIs<AppError.RateLimited>(CodeHostException.RateLimited(null).toAppError()).retryAfter)
    }

    @Test
    fun refusalsKeepTheirReasonAndWhatSolvesThem() {
        val reasons = mapOf(
            CodeHostException.OrganizationNotFound() to Reason.HOST_NOT_FOUND,
            CodeHostException.InstanceNotFound() to Reason.HOST_NOT_FOUND,
            CodeHostException.AlreadyExists() to Reason.DUPLICATE_NAME,
            CodeHostException.OwnPullRequest() to Reason.OWN_PULL_REQUEST,
            CodeHostException.HeadChanged() to Reason.HEAD_CHANGED,
            CodeHostException.BypassUnsupported() to Reason.BYPASS_UNSUPPORTED,
            CodeHostException.MergeStillProcessing() to Reason.MERGE_STILL_PROCESSING,
            CodeHostException.MergeQueued() to Reason.MERGE_QUEUED,
            CodeHostException.NotAdmin() to Reason.NOT_ADMIN,
            CodeHostException.PlanRequired() to Reason.PLAN_REQUIRED,
            CodeHostException.NotApplied() to Reason.NOT_APPLIED,
            CodeHostException.SelfApprovalNotAllowed() to Reason.SELF_APPROVAL_NOT_ALLOWED,
            CodeHostException.NotAnApprover() to Reason.NOT_AN_APPROVER,
        )
        for ((error, reason) in reasons) assertEquals(reason, assertIs<AppError.Refused>(error.toAppError()).reason)

        val rejected = assertIs<AppError.Refused>(CodeHostException.Rejected("Name is too long").toAppError())
        assertEquals(Reason.REJECTED to "Name is too long", rejected.reason to rejected.detail)
        assertEquals(
            "Tags are protected",
            assertIs<AppError.Refused>(CodeHostException.BlockedByRule("Tags are protected").toAppError()).detail,
        )
        val signOn = assertIs<AppError.Refused>(CodeHostException.SsoRequired("https://example.com/sso").toAppError())
        assertEquals(Reason.SINGLE_SIGN_ON_REQUIRED to "https://example.com/sso", signOn.reason to signOn.link)
    }

    @Test
    fun aCallOfACodeHostNeverThrows() {
        val outcome: Outcome<Unit> = coreOutcomeOf { throw CodeHostException.NotFound() }
        assertIs<AppError.NotFound>(outcome.errorOrNull())
    }
}
