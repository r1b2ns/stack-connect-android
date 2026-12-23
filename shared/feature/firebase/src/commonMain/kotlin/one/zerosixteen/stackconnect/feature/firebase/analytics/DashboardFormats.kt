package one.zerosixteen.stackconnect.feature.firebase.analytics

import kotlinx.coroutines.flow.catch
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_ga_minutes
import one.zerosixteen.stackconnect.core.resources.android_ga_seconds
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Currency
import java.util.Locale
import kotlin.math.roundToLong

internal fun Long.formatted(): String = NumberFormat.getIntegerInstance().format(this)

/** @param this from 0 to 1 */
internal fun Double.asPercent(decimals: Int): String =
    NumberFormat.getPercentInstance().apply { maximumFractionDigits = decimals }.format(this)

/** A currency Java does not know is written with its code. */
internal fun money(amount: Double, code: String): String = try {
    NumberFormat.getCurrencyInstance().apply { currency = Currency.getInstance(code) }.format(amount)
} catch (_: IllegalArgumentException) {
    "$code ${NumberFormat.getNumberInstance().format(amount)}"
}

/** "2m 14s" */
internal fun duration(seconds: Double): UiText {
    val total = seconds.roundToLong().toInt()
    val minutes = total / SECONDS
    return if (minutes == 0) {
        UiText.of(Res.string.android_ga_seconds, total)
    } else {
        UiText.of(Res.string.android_ga_minutes, minutes, total % SECONDS)
    }
}

/** "Oct 26", as the language orders it; the text itself when it is no date. */
internal fun shortDay(date: String): String = try {
    val locale = Locale.getDefault()
    DateTimeFormatter.ofPattern(if (locale.country == "US") "MMM d" else "d MMM", locale).format(LocalDate.parse(date))
} catch (_: DateTimeParseException) {
    date
}

private const val SECONDS = 60
