package one.zerosixteen.stackconnect.feature.code.common

import one.zerosixteen.stackconnect.core.resources.format
import java.text.NumberFormat
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.time.toJavaInstant

internal const val MISSING = "–"

/** `1.2K`, in the way of the locale. */
internal expect fun Int.compact(): String

/** The part of a SHA that people read. */
internal val String.shortSha: String get() = take(SHORT_SHA)

/** "5 minutes ago", in the language of the app. The state is read again when the screen loads. */
internal expect fun Instant.ago(now: Instant = Clock.System.now()): String

internal fun Instant.asDateTime(): String =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).at(this)

internal fun Instant.asTime(): String = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).at(this)

/** Weekday, month and day; the year too when it is another one. */
internal fun LocalDate.asDayTitle(today: LocalDate): String {
    val pattern = if (year == today.year) "EEEEMMMMd" else "EEEEMMMMdy"
    return localized(pattern).format(this)
}

internal expect fun localized(skeleton: String): DateTimeFormatter

internal fun Instant.day(): LocalDate = toJavaInstant().atZone(ZoneId.systemDefault()).toLocalDate()

private fun DateTimeFormatter.at(instant: Instant): String =
    withLocale(Locale.getDefault()).withZone(ZoneId.systemDefault()).format(instant.toJavaInstant())

private const val SHORT_SHA = 7

/** "820 B", "1.8 KB". */
internal fun Long.asFileSize(): String {
    var size = toDouble()
    var unit = 0
    while (size >= KILO && unit < sizeUnits.lastIndex) {
        size /= KILO
        unit++
    }
    return NumberFormat.getInstance(Locale.getDefault()).apply { maximumFractionDigits = 1 }.format(size) + " " + sizeUnits[unit]
}

private const val KILO = 1_000
private val sizeUnits = listOf("B", "KB", "MB", "GB")
