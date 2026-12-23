package one.zerosixteen.stackconnect.core.appstoreui

import java.text.NumberFormat
import java.util.Locale
import kotlin.time.Instant

/** Java has no relative times: the date says the same. */
actual fun Instant.ago(now: Instant): String = asDateTime()

actual fun Long.compact(): String = NumberFormat
    .getCompactNumberInstance(Locale.getDefault(), NumberFormat.Style.SHORT)
    .apply { maximumFractionDigits = 1 }
    .format(this)
