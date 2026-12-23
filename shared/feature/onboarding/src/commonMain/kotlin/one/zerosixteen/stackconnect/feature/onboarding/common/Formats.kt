package one.zerosixteen.stackconnect.feature.onboarding.common

import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.time.Instant
import kotlin.time.toJavaInstant

/** `Dec 23, 2026, 9:41 AM`, as the user's region writes it. */
internal fun Instant.asDateAndTime(): String =
    DateTimeFormatter
        .ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
        .withZone(ZoneId.systemDefault())
        .format(toJavaInstant())
