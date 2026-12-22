package one.zerosixteen.stackconnect.core.rustcore

import io.github.r1b2ns.stackcore.StackException
import io.github.r1b2ns.stackcore.WebhookErrorReason
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class CoreErrorsTest {
    @Test
    fun httpStatusesBecomeTheErrorsTheAppActsOn() {
        fun http(status: Int) = StackException.Http(status.toUShort(), "detail").toAppError()

        assertIs<AppError.Unauthorized>(http(401))
        assertIs<AppError.Forbidden>(http(403))
        assertIs<AppError.NotFound>(http(404))
        assertIs<AppError.RateLimited>(http(429))
        assertEquals(503, assertIs<AppError.Server>(http(503)).status)
    }

    @Test
    fun refusalsKeepTheirReason() {
        fun reason(error: StackException) = assertIs<AppError.Refused>(error.toAppError()).reason

        assertEquals(AppError.Refused.Reason.PENDING_AGREEMENTS, reason(StackException.PendingAgreements("")))
        assertEquals(AppError.Refused.Reason.APPLE_SESSION_EXPIRED, reason(StackException.SessionExpired("")))
        assertEquals(AppError.Refused.Reason.RELEASE_CHANGED, reason(StackException.ReleaseNotFound("")))
        assertEquals(
            AppError.Refused.Reason.TOO_MANY_WEBHOOKS,
            reason(StackException.Webhook(WebhookErrorReason.TOO_MANY_WEBHOOKS, 409u, "")),
        )
    }

    @Test
    fun anOfflineCoreIsNotASignInProblem() {
        val outcome: Outcome<Unit> = coreOutcomeOf { throw StackException.Network("no route") }

        assertIs<AppError.Network>(outcome.errorOrNull())
    }
}
