package one.zerosixteen.stackconnect.core.sync.data

import one.zerosixteen.stackconnect.core.model.RevenueEvent
import one.zerosixteen.stackconnect.core.model.RevenueEventKind
import one.zerosixteen.stackconnect.core.model.RevenueEventProvider
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class RevenueSummaryTest {
    private val now = Instant.parse("2026-03-10T09:00:00Z")
    private var count = 0

    private fun event(
        kind: RevenueEventKind,
        price: Long? = null,
        currency: String? = null,
        isSandbox: Boolean = false,
        date: Instant = now - 1.minutes,
    ) = RevenueEvent(
        id = "e${count++}",
        provider = RevenueEventProvider.APP_STORE,
        accountId = "a",
        appId = "1",
        kind = kind,
        price = price,
        currency = currency,
        isSandbox = isSandbox,
        date = date,
    )

    private fun summary(vararg events: RevenueEvent, provider: RevenueEventProvider = RevenueEventProvider.APP_STORE) =
        RevenueSummary.of(events.toList(), provider, now - 7.days, "BRL")

    private fun RevenueSummary.amounts(kind: RevenueEventKind) = tiles.first { it.kind == kind }.amounts

    @Test
    fun `the total takes the refunds off and leaves other currencies out`() {
        val summary = summary(
            event(RevenueEventKind.NEW_SUBSCRIPTION, 9_990, "EUR"),
            event(RevenueEventKind.PURCHASE, 1_990, "EUR"),
            event(RevenueEventKind.PURCHASE, 2_990, "USD"),
            event(RevenueEventKind.REFUND, 1_990, "EUR"),
        )
        assertEquals(Money(9_990, "EUR"), summary.total)
        assertTrue(summary.leavesOutCurrencies)
        assertEquals(listOf(Money(1_990, "EUR"), Money(2_990, "USD")), summary.amounts(RevenueEventKind.PURCHASE))
        assertEquals(listOf(Money(-1_990, "EUR")), summary.amounts(RevenueEventKind.REFUND))
        assertEquals(listOf(Money(0, "EUR")), summary.amounts(RevenueEventKind.RENEWAL))
        assertEquals(3, summary.salesCount)
    }

    @Test
    fun `a test purchase is listed but never adds money nor picks the currency`() {
        val summary = summary(
            event(RevenueEventKind.PURCHASE, 9_990, "USD", isSandbox = true),
            event(RevenueEventKind.PURCHASE, 9_990, "USD", isSandbox = true),
            event(RevenueEventKind.CANCELLATION, 9_990, "USD"),
            event(RevenueEventKind.PURCHASE, 1_990, "JPY"),
        )
        assertEquals(Money(1_990, "JPY"), summary.total)
        assertFalse(summary.leavesOutCurrencies)
        assertEquals(3, summary.tiles.first { it.kind == RevenueEventKind.PURCHASE }.count)
        assertEquals(emptyList(), summary.amounts(RevenueEventKind.CANCELLATION))
    }

    @Test
    fun `two even currencies go by the alphabet and none at all by the device`() {
        val sales = arrayOf(event(RevenueEventKind.PURCHASE, 1, "USD"), event(RevenueEventKind.PURCHASE, 1, "EUR"))
        assertEquals("EUR", summary(*sales).total?.currency)
        assertEquals(Money(0, "BRL"), summary().total)
        // An empty period keeps the currency of the older sales.
        assertEquals(Money(0, "USD"), summary(event(RevenueEventKind.PURCHASE, 1, "USD", date = now - 20.days)).total)
    }

    @Test
    fun `google play has counts only`() {
        val summary = summary(event(RevenueEventKind.PURCHASE), provider = RevenueEventProvider.GOOGLE_PLAY)
        assertNull(summary.total)
        assertEquals(1, summary.salesCount)
        assertEquals(emptyList(), summary.amounts(RevenueEventKind.PURCHASE))
    }

    @Test
    fun `the rows are the newest fifteen of the kind`() {
        val events = (1..20).map { event(RevenueEventKind.RENEWAL, date = now - it.minutes) } + event(RevenueEventKind.REFUND)
        val summary = summary(*events.toTypedArray())
        assertEquals(events.take(15).map { it.id }, summary.rows(RevenueEventKind.RENEWAL).map { it.id })
        assertEquals(15, summary.rows(null).size)
        assertEquals(1, summary.rows(RevenueEventKind.REFUND).size)
    }

    @Test
    fun `today starts at midnight of the device`() {
        assertEquals(Instant.parse("2026-03-10T03:00:00Z"), RevenueRange.TODAY.start(now, ZoneId.of("America/Sao_Paulo")))
        assertEquals(now - 7.days, RevenueRange.SEVEN_DAYS.start(now, ZoneId.of("America/Sao_Paulo")))
    }

    @Test
    fun `a refund is shown as money given back`() {
        assertEquals(Money(-5, "EUR"), event(RevenueEventKind.REFUND, 5, "EUR", isSandbox = true).amount)
        assertNull(event(RevenueEventKind.BILLING_PROBLEM, 5, "EUR").amount)
    }
}
