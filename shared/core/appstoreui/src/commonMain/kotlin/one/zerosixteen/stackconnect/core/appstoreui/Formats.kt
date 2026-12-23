package one.zerosixteen.stackconnect.core.appstoreui

import java.text.NumberFormat
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.time.Instant
import kotlin.time.toJavaInstant

/** What stands for a value that is missing. */
const val MISSING = "–"

fun Instant.asDate(): String = format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))

fun Instant.asDateTime(): String = format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT))

fun Instant.asTime(): String = format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))

private fun Instant.format(format: DateTimeFormatter) =
    format.withLocale(Locale.getDefault()).withZone(ZoneId.systemDefault()).format(toJavaInstant())

/** The language of an App Store locale in the language of the app, or the code when nobody knows it. */
fun languageName(locale: String?): String {
    if (locale.isNullOrEmpty()) return MISSING
    val name = Locale.forLanguageTag(locale).getDisplayName(Locale.getDefault())
    return if (name.isEmpty() ||
        name.equals(locale, ignoreCase = true)
    ) {
        locale
    } else {
        name.replaceFirstChar { it.titlecase(Locale.getDefault()) }
    }
}

/** The country of a review: App Store Connect uses three letters, Google Play may use two. */
fun countryName(territory: String?): String? {
    if (territory.isNullOrEmpty()) return null
    val code = if (territory.length == 2) territory.uppercase() else twoLetters[territory.uppercase()] ?: return territory
    return region(code).getDisplayCountry(Locale.getDefault()).ifEmpty { territory }
}

private fun region(code: String): Locale = Locale.Builder().setRegion(code).build()

private val twoLetters: Map<String, String> by lazy {
    Locale.getISOCountries().associateBy { region(it).isO3Country }
}

fun Int.formatted(): String = NumberFormat.getIntegerInstance().format(this)

fun Double.withOneDecimal(): String = NumberFormat
    .getNumberInstance()
    .apply {
        minimumFractionDigits = 1
        maximumFractionDigits = 1
    }.format(this)

/** `6.7`, or `11` without a decimal, as the locale writes it. */
fun inches(size: Double): String = NumberFormat.getNumberInstance().apply { maximumFractionDigits = 1 }.format(size)
