package one.zerosixteen.stackconnect.feature.code.common

import one.zerosixteen.stackconnect.core.resources.format
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.time.Instant

/** Java has no relative times: the date says the same. */
internal actual fun Instant.ago(now: Instant): String = asDateTime()

internal actual fun localized(skeleton: String): DateTimeFormatter =
    DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(Locale.getDefault())

internal actual fun Int.compact(): String = NumberFormat
    .getCompactNumberInstance(Locale.getDefault(), NumberFormat.Style.SHORT)
    .apply { maximumFractionDigits = 1 }
    .format(this)
