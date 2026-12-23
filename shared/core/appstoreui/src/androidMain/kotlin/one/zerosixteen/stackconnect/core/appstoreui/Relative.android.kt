package one.zerosixteen.stackconnect.core.appstoreui

import android.icu.text.CompactDecimalFormat
import android.text.format.DateUtils
import java.util.Locale
import kotlin.time.Instant

actual fun Instant.ago(now: Instant): String = DateUtils
    .getRelativeTimeSpanString(toEpochMilliseconds(), maxOf(now, this).toEpochMilliseconds(), DateUtils.MINUTE_IN_MILLIS)
    .toString()

actual fun Long.compact(): String = CompactDecimalFormat
    .getInstance(Locale.getDefault(), CompactDecimalFormat.CompactStyle.SHORT)
    .apply { maximumFractionDigits = 1 }
    .format(this)
