package one.zerosixteen.stackconnect.core.designsystem.theme

import androidx.compose.ui.platform.UriHandler
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LinkHandlerTest {
    private val opened = mutableListOf<String>()

    private fun system(open: (String) -> Unit) = object : UriHandler {
        override fun openUri(uri: String) = open(uri)
    }

    @Test
    fun onlyKnownKindsOfAddressLeaveTheApp() {
        val links = LinkHandler(system { opened += it })
        assertTrue(links.opens("https://example.com"))
        assertFalse(links.opens("other-app://pay"))
        assertEquals(listOf("https://example.com"), opened)
    }

    @Test
    fun aDeviceWithoutABrowserDoesNotCrash() {
        val links = LinkHandler(system { throw IllegalArgumentException("Can't open $it.") })
        links.openUri("https://example.com")
        assertFalse(links.opens("https://example.com"))
    }
}
