package one.zerosixteen.stackconnect.core.common

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppInfoTest {
    private fun app(isDebug: Boolean, isFromStore: Boolean) = AppInfo("example.app", "1.0", 1, isDebug, osVersion = "", isFromStore)

    @Test
    fun onlyGooglePlayAndADebugBuildHaveWhatIsPaid() {
        assertTrue(app(isDebug = false, isFromStore = true).hasPaidExtras)
        assertFalse(app(isDebug = false, isFromStore = false).hasPaidExtras)
        assertTrue(app(isDebug = true, isFromStore = false).hasPaidExtras)
    }
}
