package one.zerosixteen.stackconnect.feature.projects

import kotlinx.coroutines.runBlocking
import one.zerosixteen.stackconnect.core.fakedata.FakeAccountIds
import one.zerosixteen.stackconnect.core.fakedata.FakeDataMode
import one.zerosixteen.stackconnect.core.model.RevenueEventKind
import one.zerosixteen.stackconnect.core.model.RevenueEventProvider
import one.zerosixteen.stackconnect.core.navigation.RevenueRoute
import one.zerosixteen.stackconnect.core.resources.resolve
import one.zerosixteen.stackconnect.core.sync.data.Money
import one.zerosixteen.stackconnect.core.sync.data.RevenueRange
import one.zerosixteen.stackconnect.feature.projects.revenue.RevenueGate
import one.zerosixteen.stackconnect.feature.projects.revenue.RevenueViewModel
import one.zerosixteen.stackconnect.feature.projects.revenue.formatted
import one.zerosixteen.stackconnect.feature.projects.revenue.localCurrency
import one.zerosixteen.stackconnect.feature.projects.revenue.revenueTime
import org.koin.core.parameter.parametersOf
import java.time.ZoneId
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private const val TRAILHEAD_APP = "6479201101"

class RevenueTest {
    private fun Demo.revenue(accountId: String = FakeAccountIds.APP_STORE, appId: String = TRAILHEAD_APP) =
        keep(koin.get<RevenueViewModel> { parametersOf(RevenueRoute(accountId, appId)) })

    @Test
    fun theDemoAppListsItsSales() = demoTest {
        val model = revenue()
        val state = model.state.until { !it.isLoading && it.appName.isNotEmpty() }
        assertNull(state.gate)
        assertEquals("Trailhead", state.appName)
        model.setRange(RevenueRange.SEVEN_DAYS)
        val week = model.state.until { it.range == RevenueRange.SEVEN_DAYS && it.summary.events.isNotEmpty() }
        assertNotNull(week.summary.total)

        model.toggleFilter(RevenueEventKind.REFUND)
        val filtered = model.state.until { it.filter == RevenueEventKind.REFUND }
        assertTrue(filtered.summary.rows(filtered.filter).all { it.kind == RevenueEventKind.REFUND })
        model.toggleFilter(RevenueEventKind.REFUND)
        model.state.until { it.filter == null }
        model.toggleFilter(RevenueEventKind.PURCHASE)
        model.setRange(RevenueRange.TODAY)
        assertNull(model.state.until { it.range == RevenueRange.TODAY }.filter)

        model.open(week.summary.events.first())
        assertNotNull(model.state.until { it.event != null }.event)
        model.closeEvent()
        model.state.until { it.event == null }
    }

    @Test
    fun googlePlayCountsSalesWithoutAPrice() = demoTest {
        val state = revenue(FakeAccountIds.GOOGLE_PLAY, "com.northwind.trailhead").state.until { !it.isLoading }
        assertEquals(RevenueEventProvider.GOOGLE_PLAY, state.provider)
        assertEquals("com.northwind.trailhead", state.appName)
        assertNull(state.summary.total)
    }

    @Test
    fun withoutAlertsItSaysHowToGetThem() = demoTest {
        assertEquals(RevenueGate.ALERTS_OFF, revenue(appId = "6479201102").state.until { !it.isLoading }.gate)
    }

    @Test
    fun anAppleIdSessionNeedsAKey() = demoTest(FakeDataMode(isEnabled = true, seedsAppleIdSession = true)) {
        assertEquals(
            RevenueGate.NEEDS_API_KEY,
            revenue(FakeAccountIds.PERSONAL_APP_STORE, "1").state.until { !it.isLoading }.gate,
        )
    }

    @Test
    fun moneyIsWrittenAsTheCurrencyWants() {
        assertEquals("€11.98", Money(11_980, "EUR").formatted(Locale.US))
        assertEquals("\u2212€11.98", Money(-11_980, "EUR").formatted(Locale.US))
        assertEquals("¥600", Money(600_000, "JPY").formatted(Locale.US))
        assertEquals("1.99 COINS", Money(1_990, "COINS").formatted(Locale.US))
        assertEquals("BRL", localCurrency(Locale.forLanguageTag("pt-BR")))
        assertEquals("USD", localCurrency(Locale.ROOT))
    }

    @Test
    fun aTimeIsShorterTheNewerItIs() {
        Locale.setDefault(Locale.US)
        val zone = ZoneId.of("UTC")
        val now = Instant.parse("2026-12-09T15:00:00Z")

        fun text(date: Instant) = runBlocking { revenueTime(date, now, zone).resolve() }
        assertEquals("Now", text(now - 20.seconds))
        assertEquals("12 min ago", text(now - 12.minutes))
        assertEquals("Yesterday", text(now - 20.hours))
        assertEquals("Mon 7", text(now - 2.days))
        assertFalse(text(now - 2.hours).contains("ago"))
    }
}
