package one.zerosixteen.stackconnect.core.designsystem.search

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StackSearchTest {
    @Test
    fun caseAccentsAndSpacesDoNotCount() {
        assertTrue(StackSearch.matches(" jose ", "José Silva"))
        assertTrue(StackSearch.matches("JOSÉ", "jose silva"))
        assertFalse(StackSearch.matches("maria", "José Silva"))
    }

    @Test
    fun anyFieldCanMatchAndMissingOnesAreSkipped() {
        assertTrue(StackSearch.matches("acme", null, "com.example.acme"))
        assertFalse(StackSearch.matches("acme", null, null))
    }

    @Test
    fun anEmptyQueryKeepsEverythingInOrder() {
        val items = listOf("b", "a")
        assertFalse(StackSearch.isActive("  "))
        assertEquals(items, StackSearch.filter(items, "  ") { listOf(it) })
        assertEquals(listOf("a"), StackSearch.filter(items, "A") { listOf(it) })
    }
}
