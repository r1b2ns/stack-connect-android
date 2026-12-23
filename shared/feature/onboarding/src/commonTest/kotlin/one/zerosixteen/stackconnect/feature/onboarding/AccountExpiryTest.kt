package one.zerosixteen.stackconnect.feature.onboarding

import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.feature.onboarding.expiry.ExpiryKind
import one.zerosixteen.stackconnect.feature.onboarding.expiry.nextExpiring
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

class AccountExpiryTest {
    private val now = Instant.parse("2026-01-15T12:00:00Z")

    private fun account(id: String, endsIn: Duration?, name: String = "Account $id") =
        AccountModel(id, name, ProviderType.APPLE, now, expirationDate = endsIn?.let { now + it })

    private fun next(vararg accounts: AccountModel, warned: Set<String> = emptySet()) = nextExpiring(accounts.toList(), warned, now)

    @Test
    fun anExpiredAccountGoesBeforeOneThatIsAboutTo() {
        val next = next(account("soon", 1.hours), account("late", (-1).hours), account("early", (-2).hours))
        assertEquals("early" to ExpiryKind.EXPIRED, next?.id to next?.kind)
    }

    @Test
    fun theNameDecidesBetweenTheSameDates() {
        assertEquals("b", next(account("a", 2.hours, "Zeta"), account("b", 2.hours, "alpha"))?.id)
    }

    @Test
    fun onlyTheLastDayCounts() {
        assertEquals(ExpiryKind.EXPIRING_SOON, next(account("a", 24.hours))?.kind)
        assertNull(next(account("a", 25.hours), account("b", null)))
    }

    @Test
    fun oneIsToldOnceForEachDateUntilItExpires() {
        val account = account("a", 2.hours)
        val warned = setOf("a|${account.expirationDate?.toEpochMilliseconds()}")
        assertNull(next(account, warned = warned))
        assertEquals("a", next(account("a", 3.hours), warned = warned)?.id)
        assertEquals("a", next(account("a", (-1).hours), warned = setOf("a|${(now - 1.hours).toEpochMilliseconds()}"))?.id)
    }
}
