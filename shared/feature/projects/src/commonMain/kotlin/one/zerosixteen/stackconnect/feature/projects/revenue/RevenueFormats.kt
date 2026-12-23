package one.zerosixteen.stackconnect.feature.projects.revenue

import kotlinx.coroutines.flow.catch
import one.zerosixteen.stackconnect.core.appstoreui.asTime
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.min_ago
import one.zerosixteen.stackconnect.core.resources.now
import one.zerosixteen.stackconnect.core.resources.yesterday
import one.zerosixteen.stackconnect.core.sync.data.Money
import java.text.NumberFormat
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Currency
import java.util.Locale
import kotlin.math.abs
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlin.time.toJavaInstant

private const val THOUSANDTHS = 1_000.0
private const val MINUS = "\u2212"

/** `€11.98`, or `−€11.98` with the minus sign of the typographers. A code nobody knows is written as it is. */
internal fun Money.formatted(locale: Locale = Locale.getDefault()): String {
    val known = currencyOf(currency)
    val format = if (known == null) NumberFormat.getNumberInstance(locale) else NumberFormat.getCurrencyInstance(locale)
    if (known != null) {
        format.currency = known
        format.minimumFractionDigits = known.defaultFractionDigits.coerceAtLeast(0)
        format.maximumFractionDigits = known.defaultFractionDigits.coerceAtLeast(0)
    }
    val amount = format.format(abs(thousandths) / THOUSANDTHS).let { if (known == null) "$it $currency" else it }
    return if (thousandths < 0) MINUS + amount else amount
}

private fun currencyOf(code: String?): Currency? = try {
    code?.let(Currency::getInstance)
} catch (_: IllegalArgumentException) {
    null
}

/** What the user pays with, for a total without any sale. */
internal fun localCurrency(locale: Locale = Locale.getDefault()): String = try {
    Currency.getInstance(locale)?.currencyCode
} catch (_: IllegalArgumentException) {
    null
} ?: "USD"

/** `Now`, `12 min ago`, `14:05`, `Yesterday` or `Mon 8`. */
internal fun revenueTime(date: Instant, now: Instant, zone: ZoneId = ZoneId.systemDefault()): UiText {
    val day = date.toJavaInstant().atZone(zone).toLocalDate()
    val today = now.toJavaInstant().atZone(zone).toLocalDate()
    val age = now - date
    return when {
        day == today && age < 1.minutes -> UiText.of(Res.string.now)
        day == today && age < 1.hours -> UiText.of(Res.string.min_ago, age.inWholeMinutes.toInt())
        day == today -> UiText.Plain(date.asTime())
        day == today.minusDays(1) -> UiText.of(Res.string.yesterday)
        else -> UiText.Plain(DateTimeFormatter.ofPattern("EEE d", Locale.getDefault()).format(day))
    }
}
