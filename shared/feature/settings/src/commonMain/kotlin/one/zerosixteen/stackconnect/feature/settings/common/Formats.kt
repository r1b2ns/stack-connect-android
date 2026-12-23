package one.zerosixteen.stackconnect.feature.settings.common

import java.text.DateFormat
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale
import kotlin.time.Instant

internal fun Instant.asDateAndTime(): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(toEpochMilliseconds()))

internal fun Instant.asTime(): String = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(toEpochMilliseconds()))

internal fun Instant.asDate(): String = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(toEpochMilliseconds()))

/** With milliseconds, to tell apart what happened at almost the same time. */
internal fun Instant.asExactTime(): String {
    val format = DateFormat.getTimeInstance(DateFormat.MEDIUM)
    // After the seconds: `AM` or `PM` may follow them.
    (format as? SimpleDateFormat)?.applyPattern(format.toPattern().replaceFirst("ss", "ss.SSS"))
    return "${asDate()}, ${format.format(Date(toEpochMilliseconds()))}"
}

/** `Monday, 14 July`, in the order of the language. */
internal fun LocalDate.asWeekday(): String {
    val locale = Locale.getDefault()
    val full = (DateFormat.getDateInstance(DateFormat.FULL, locale) as? SimpleDateFormat)?.toPattern() ?: "EEEE, d MMMM"
    val pattern = full.replace(yearPattern, "").trim()
    return format(DateTimeFormatter.ofPattern(pattern, locale)).replaceFirstChar { it.titlecase(locale) }
}

/** The year of a date with the words around it: `, y`, ` 'de' y`, `y年`. */
private val yearPattern = Regex("""(\s*,)?\s*('de'\s*)?\s*y+\s*(年|년|г\.?|'г'\.?|'р'\.?)?""")

private const val KILO = 1000.0

/** `610 B`, `1.8 KB`: 1 KB is 1000 bytes, as Android counts them. */
internal fun Long.asByteCount(): String {
    if (this < KILO) return "$this B"
    var size = this / KILO
    val unit = listOf("KB", "MB", "GB").first { name -> (size < KILO || name == "GB").also { if (!it) size /= KILO } }
    // One decimal says enough, and none when it is zero.
    val number = String.format(Locale.getDefault(), if (size % 1 < 0.05) "%.0f" else "%.1f", size)
    return "$number $unit"
}
