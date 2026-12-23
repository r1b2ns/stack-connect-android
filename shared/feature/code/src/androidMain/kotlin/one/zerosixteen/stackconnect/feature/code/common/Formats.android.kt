package one.zerosixteen.stackconnect.feature.code.common

import android.icu.text.CompactDecimalFormat
import android.text.format.DateFormat
import android.text.format.DateUtils
import one.zerosixteen.stackconnect.core.resources.format
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.time.Instant

internal actual fun Instant.ago(now: Instant): String = DateUtils
    .getRelativeTimeSpanString(toEpochMilliseconds(), maxOf(now, this).toEpochMilliseconds(), DateUtils.MINUTE_IN_MILLIS)
    .toString()

internal actual fun localized(skeleton: String): DateTimeFormatter {
    val locale = Locale.getDefault()
    return DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)
}

internal actual fun Int.compact(): String = CompactDecimalFormat
    .getInstance(Locale.getDefault(), CompactDecimalFormat.CompactStyle.SHORT)
    .apply { maximumFractionDigits = 1 }
    .format(this)
