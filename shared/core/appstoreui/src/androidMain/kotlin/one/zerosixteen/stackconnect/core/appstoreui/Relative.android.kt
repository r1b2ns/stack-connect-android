package one.zerosixteen.stackconnect.core.appstoreui

import android.icu.text.CompactDecimalFormat
import android.icu.text.RelativeDateTimeFormatter
import android.icu.text.RelativeDateTimeFormatter.AbsoluteUnit
import android.icu.text.RelativeDateTimeFormatter.Direction
import android.text.format.DateUtils
import java.util.Locale
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** "Now" for the first minute, which would be "0 minutes ago". */
actual fun Instant.ago(now: Instant): String = if (now - this < 1.minutes) {
    RelativeDateTimeFormatter.getInstance().format(Direction.PLAIN, AbsoluteUnit.NOW)
} else {
    DateUtils.getRelativeTimeSpanString(toEpochMilliseconds(), now.toEpochMilliseconds(), DateUtils.MINUTE_IN_MILLIS).toString()
}

actual fun Long.compact(): String = CompactDecimalFormat
    .getInstance(Locale.getDefault(), CompactDecimalFormat.CompactStyle.SHORT)
    .apply { maximumFractionDigits = 1 }
    .format(this)
