package one.zerosixteen.stackconnect.core.providers

import java.time.OffsetDateTime
import java.time.format.DateTimeFormatterBuilder
import java.time.format.DateTimeParseException
import kotlin.time.Instant

/** The dates of the services, with or without fractions and with any offset. `null` when it is not a date. */
internal fun parseCoreDate(text: String?): Instant? = try {
    text?.let { value -> OffsetDateTime.parse(value.trim(), format).toInstant().let { Instant.fromEpochSeconds(it.epochSecond, it.nano) } }
} catch (_: DateTimeParseException) {
    null
}

// App Store Connect writes offsets without a colon (`-0700`).
private val format = DateTimeFormatterBuilder()
    .append(java.time.format.DateTimeFormatter.ISO_LOCAL_DATE_TIME)
    .optionalStart()
    .appendOffset("+HH:MM", "Z")
    .optionalEnd()
    .optionalStart()
    .appendOffset("+HHMM", "Z")
    .optionalEnd()
    .toFormatter()

/** Whole seconds: Google refuses some fractions. */
internal fun Instant.toCoreDate(): String = Instant.fromEpochSeconds(epochSeconds).toString()
