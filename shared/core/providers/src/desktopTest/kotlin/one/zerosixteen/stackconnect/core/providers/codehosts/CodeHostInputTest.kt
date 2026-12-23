package one.zerosixteen.stackconnect.core.providers.codehosts

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CodeHostInputTest {
    @Test
    fun readsTheAddressOfAGitLab() {
        assertEquals("https://gitlab.com", CodeHostInput.instanceUrl("  "))
        assertEquals("https://git.example.com", CodeHostInput.instanceUrl("git.example.com/"))
        assertEquals("https://git.example.com/team", CodeHostInput.instanceUrl("https://git.example.com/team/api/v4/"))
        listOf(
            "http://git.example.com",
            "ssh://git.example.com",
            "https://",
            "https://git.example.com?a=b",
            "a b",
            "https://dana:secret@git.example.com",
        ).forEach {
            assertNull(CodeHostInput.instanceUrl(it), it)
        }
        assertTrue(CodeHostInput.isInsecure(" HTTP://git.example.com"))
    }

    @Test
    fun readsTheNameOfAnOrganization() {
        assertEquals("northwind", CodeHostInput.organization("https://dev.azure.com/northwind/Project"))
        assertEquals("northwind", CodeHostInput.organization("https://northwind.visualstudio.com"))
        assertEquals("north-wind_1", CodeHostInput.organization(" North-Wind_1 "))
        assertNull(CodeHostInput.organization("north wind"))
        assertNull(CodeHostInput.organization("https://dev.azure.com/"))
    }

    @Test
    fun anOrganizationHasOneSpelling() {
        assertEquals("Contoso", CodeHostInput.canonicalOrganization("CONTOSO", reported = "Contoso"))
        assertEquals("contoso", CodeHostInput.canonicalOrganization("CONTOSO", reported = null))
        assertEquals("contoso", CodeHostInput.canonicalOrganization("CONTOSO", reported = "Fabrikam"))
    }
}
