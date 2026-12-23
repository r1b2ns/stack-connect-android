package one.zerosixteen.stackconnect.core.sync.data

import one.zerosixteen.stackconnect.core.model.RevenueEvent
import one.zerosixteen.stackconnect.core.model.RevenueEventKind
import one.zerosixteen.stackconnect.core.model.RevenueEventProvider
import java.time.ZoneId
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlin.time.toJavaInstant
import kotlin.time.toKotlinInstant

enum class RevenueRange {
    /** Since midnight. */
    TODAY,

    /** The last 7 × 24 hours. */
    SEVEN_DAYS,
    ;

    fun start(now: Instant, zone: ZoneId): Instant = when (this) {
        TODAY -> {
            now
                .toJavaInstant()
                .atZone(zone)
                .toLocalDate()
                .atStartOfDay(zone)
                .toInstant()
                .toKotlinInstant()
        }

        SEVEN_DAYS -> {
            now - 7.days
        }
    }
}

/** @param thousandths of the currency, as Apple sends its prices; below zero for what was given back */
data class Money(val thousandths: Long, val currency: String)

/** @param amounts one for each currency, the one of the total first; empty where the alerts carry no price */
data class RevenueTile(val kind: RevenueEventKind, val count: Int, val amounts: List<Money>)

/**
 * The revenue alerts of one app in one period.
 *
 * App Store alerts carry the list price in the currency of the customer. The total is in the currency most of the sales have
 * and leaves the others out, since the app has no exchange rates. Test purchases are listed and counted, never added.
 *
 * @param total `null` on Google Play, whose alerts carry no price
 * @param salesCount new subscriptions, renewals and purchases
 * @param leavesOutCurrencies some sales or refunds are in another currency than the total
 * @param events of the period, the newest first
 */
data class RevenueSummary(
    val total: Money?,
    val salesCount: Int,
    val leavesOutCurrencies: Boolean,
    val tiles: List<RevenueTile>,
    val events: List<RevenueEvent>,
) {
    /** The newest of one kind, or of all. */
    fun rows(kind: RevenueEventKind?): List<RevenueEvent> = events.filter { kind == null || it.kind == kind }.take(MAX_ROWS)

    companion object {
        const val MAX_ROWS: Int = 15

        val kinds: List<RevenueEventKind> = RevenueEventKind.entries - RevenueEventKind.UNKNOWN

        /** @param localCurrency what the total is in when no event has a currency */
        fun of(events: List<RevenueEvent>, provider: RevenueEventProvider, since: Instant, localCurrency: String): RevenueSummary {
            val known = events.filter { it.kind != RevenueEventKind.UNKNOWN }
            val inRange = known.filter { it.date >= since }.sortedByDescending { it.date }
            val currency = if (provider == RevenueEventProvider.APP_STORE) mainCurrency(inRange, known, localCurrency) else null
            return RevenueSummary(
                total = currency?.let { Money(inRange.filter { event -> event.currency == it }.sumOf { it.counted }, it) },
                salesCount = inRange.count { it.kind.sign > 0 },
                leavesOutCurrencies = currency != null && inRange.any { it.isCounted && it.currency != currency },
                tiles = kinds.map { kind ->
                    val own = inRange.filter { it.kind == kind }
                    RevenueTile(kind, own.size, if (currency == null || kind.sign == 0) emptyList() else amounts(own, currency))
                },
                events = inRange,
            )
        }

        /** What most sales and refunds have, by the alphabet when two are even. The older ones decide when the period has none. */
        private fun mainCurrency(inRange: List<RevenueEvent>, all: List<RevenueEvent>, localCurrency: String): String =
            mostUsed(inRange.filter { it.isCounted })
                ?: mostUsed(all.filter { it.isCounted })
                ?: mostUsed(inRange)
                ?: mostUsed(all)
                ?: localCurrency

        private fun mostUsed(events: List<RevenueEvent>): String? = events
            .mapNotNull { it.currency }
            .groupingBy { it }
            .eachCount()
            .entries
            .minWithOrNull(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            ?.key

        private fun amounts(events: List<RevenueEvent>, currency: String): List<Money> = events
            .filter { it.isCounted }
            .groupBy { it.currency.orEmpty() }
            .map { (own, group) -> Money(group.sumOf { it.counted }, own) }
            .sortedWith(compareByDescending<Money> { it.currency == currency }.thenBy { it.currency })
            .ifEmpty { listOf(Money(0, currency)) }
    }
}

/** A sale or a refund of real money. */
private val RevenueEvent.isCounted: Boolean get() = kind.sign != 0 && !isSandbox && price != null && currency != null

private val RevenueEvent.counted: Long get() = if (isCounted) kind.sign * (price ?: 0) else 0

/** What the row of an event shows: also for a test purchase. */
val RevenueEvent.amount: Money?
    get() {
        val (own, code) = (price ?: return null) to (currency ?: return null)
        return if (kind.sign == 0) null else Money(kind.sign * own, code)
    }
