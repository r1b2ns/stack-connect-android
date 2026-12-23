package one.zerosixteen.stackconnect.core.rustcore

import io.github.r1b2ns.stackcore.GoogleApiException
import io.github.r1b2ns.stackcore.GoogleRefusal
import io.github.r1b2ns.stackcore.GoogleRefusalReason
import io.github.r1b2ns.stackcore.StackException
import io.github.r1b2ns.stackcore.WebhookErrorReason
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.seconds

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

    @Test
    fun aRateLimitKeepsItsPause() {
        val error = assertIs<AppError.RateLimited>(StackException.Http(429u, "quota. Retry-After: 90 s").toAppError())
        assertEquals(90.seconds, error.retryAfter)
    }

    @Test
    fun googleRefusalsKeepWhatSolvesThem() {
        fun refused(reason: GoogleRefusalReason) = GoogleApiException
            .Refused(GoogleRefusal(reason, 403u, "no", null, null, "https://example.com/enable", "scope", "GET x", null))
            .toAppError()
        val disabled = assertIs<AppError.Refused>(refused(GoogleRefusalReason.API_DISABLED))
        assertEquals(AppError.Refused.Reason.API_DISABLED, disabled.reason)
        assertEquals("https://example.com/enable", disabled.link)
        assertIs<AppError.Forbidden>(refused(GoogleRefusalReason.PERMISSION_DENIED))
        assertIs<AppError.Network>(GoogleApiException.Core(StackException.Network("x")).toAppError())
    }
}
