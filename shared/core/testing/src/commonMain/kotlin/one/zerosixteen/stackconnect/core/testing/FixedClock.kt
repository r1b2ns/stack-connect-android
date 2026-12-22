package one.zerosixteen.stackconnect.core.testing

import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant

/** Stands still until told to move. */
class FixedClock(private var instant: Instant = Instant.parse("2026-01-15T12:00:00Z")) : Clock {
    override fun now(): Instant = instant

    fun advanceBy(duration: Duration) {
        instant += duration
    }
}
