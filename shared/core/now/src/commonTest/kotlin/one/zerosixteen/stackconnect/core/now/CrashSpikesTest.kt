package one.zerosixteen.stackconnect.core.now

import one.zerosixteen.stackconnect.core.model.FirebaseVersionStability
import one.zerosixteen.stackconnect.core.model.FirebaseVersionStabilityRow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CrashSpikesTest {
    private fun row(version: String, users: Long, rate: Double?) = FirebaseVersionStabilityRow(version, "iOS", users, rate)

    private fun spikes(current: List<FirebaseVersionStabilityRow>, previous: List<FirebaseVersionStabilityRow> = emptyList()) =
        CrashSpikes.of(FirebaseVersionStability(now, now, current, previous))

    @Test
    fun aVersionIsComparedWithTheOneBefore() {
        val spike = spikes(listOf(row("4.10.0", 1_000, 0.97), row("4.9.0", 500, 0.99))).single()
        assertEquals("4.10.0" to "4.9.0", spike.appVersion to spike.baselineVersion)
        assertEquals(30, spike.affectedUsers)
    }

    @Test
    fun theDaysBeforeAndTheOtherVersionsAreTheNextBest() {
        assertEquals("4.1", spikes(listOf(row("4.2", 1_000, 0.97)), listOf(row("4.1", 500, 0.99))).single().baselineVersion)
        assertNull(spikes(listOf(row("4.2", 1_000, 0.97), row("4.3", 900, 0.99))).single().baselineVersion)
    }

    @Test
    fun aSmallDropOrTooFewUsersAreNotASpike() {
        assertEquals(emptyList(), spikes(listOf(row("2", 1_000, 0.985), row("1", 500, 0.99))), "Not twice as many crashes")
        assertEquals(emptyList(), spikes(listOf(row("2", 1_000, 0.996), row("1", 500, 0.999))), "Less than one point")
        assertEquals(emptyList(), spikes(listOf(row("2", 49, 0.5), row("1", 500, 0.99))))
        assertEquals(1, spikes(listOf(row("2", 1_000, 0.98), row("1", 500, 0.99))).size, "Exactly twice and one point")
    }
}
