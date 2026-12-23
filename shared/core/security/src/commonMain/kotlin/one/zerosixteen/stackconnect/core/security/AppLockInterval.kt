package one.zerosixteen.stackconnect.core.security

import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

/** How long the app can be away before it locks. [seconds] is what is stored and what a backup holds. */
enum class AppLockInterval(val duration: Duration, val analyticsValue: String) {
    IMMEDIATELY(Duration.ZERO, "immediately"),
    ONE_MINUTE(1.minutes, "one_minute"),
    FIVE_MINUTES(5.minutes, "five_minutes"),
    FIFTEEN_MINUTES(15.minutes, "fifteen_minutes"),
    ONE_HOUR(1.hours, "one_hour"),
    ;

    val seconds: Int get() = duration.inWholeSeconds.toInt()

    companion object {
        /** A value this version does not know locks at once: the strict choice. */
        fun fromSeconds(seconds: Int): AppLockInterval = entries.firstOrNull { it.seconds == seconds } ?: IMMEDIATELY
    }
}
