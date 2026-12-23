package one.zerosixteen.stackconnect.core.model

import kotlin.test.Test
import kotlin.test.assertEquals

class VersionNumbersTest {
    @Test
    fun comparesPartByPart() {
        val sorted = listOf("4.9.0", "beta", "4.10", "4.10.1", null, "10").sortedWith(VersionNumbers)
        assertEquals(listOf(null, "beta", "4.9.0", "4.10", "4.10.1", "10"), sorted)
        assertEquals(0, VersionNumbers.compare("1.0", "1.0.0"))
    }

    @Test
    fun suggestsTheNextMinorVersion() {
        assertEquals("4.11.0", VersionNumbers.next(listOf("4.9.0", "4.10.3", "beta")))
        assertEquals("3.1.0", VersionNumbers.next(listOf("3")))
        assertEquals("1.0.0", VersionNumbers.next(listOf("beta")))
    }
}
