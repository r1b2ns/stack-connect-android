package one.zerosixteen.stackconnect.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class IssuerColorTest {
    @Test
    fun aKnownServiceHasItsOwnColorHoweverItIsWritten() {
        val github = Color(0xFF24292F)
        listOf("GitHub", " github ", "GitHub (work)", "github.com").forEach { assertEquals(github, issuerColor(it), it) }
        assertEquals(issuerColor("DigitalOcean"), issuerColor("Digital Ocean"))
    }

    @Test
    fun aNameThatOnlyContainsABrandIsAnotherService() {
        // "linear" is a brand, "Linearis" is not.
        assertNotEquals(issuerColor("Linear"), issuerColor("Linearis"))
    }

    @Test
    fun anUnknownServiceKeepsItsColor() {
        assertEquals(issuerColor("Example Bank"), issuerColor("example bank "))
    }
}
