package one.zerosixteen.stackconnect.core.common

import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertSame

class OutcomeTest {
    @Test
    fun valueBecomesSuccess() = assertEquals(3, outcomeOf { 1 + 2 }.getOrNull())

    @Test
    fun appErrorsAreKeptAsTheyAre() {
        val error = AppError.Forbidden("no")

        assertSame(error, outcomeOf { throw error }.errorOrNull())
    }

    @Test
    fun otherExceptionsBecomeUnknown() {
        val cause = IllegalStateException("boom")

        assertSame(cause, assertIs<AppError.Unknown>(outcomeOf { throw cause }.errorOrNull()).cause)
    }

    @Test
    fun cancellationIsNeverSwallowed() {
        assertFailsWith<CancellationException> { outcomeOf { throw CancellationException("stop") } }
    }

    @Test
    fun mapKeepsTheFailure() {
        val failure: Outcome<Int> = Outcome.Failure(AppError.Offline())

        assertSame(failure, failure.map { it + 1 })
        assertEquals(Outcome.Success(2), Outcome.Success(1).map { it + 1 })
    }

    @Test
    fun privateConfigNeverPrintsItsValues() {
        assertFalse("secret" in PrivateConfig(pushRelayUrl = "https://secret.example", googleOAuthClientId = "secret").toString())
    }
}
