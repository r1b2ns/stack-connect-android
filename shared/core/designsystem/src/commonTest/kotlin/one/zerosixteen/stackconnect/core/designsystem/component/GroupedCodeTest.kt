package one.zerosixteen.stackconnect.core.designsystem.component

import kotlin.test.Test
import kotlin.test.assertEquals

class GroupedCodeTest {
    @Test
    fun aCodeIsReadInGroups() {
        assertEquals("123 456", groupedCode("123456"))
        assertEquals("123 456 7", groupedCode("1234567"))
        assertEquals("1234 5678", groupedCode("12345678"))
    }
}
