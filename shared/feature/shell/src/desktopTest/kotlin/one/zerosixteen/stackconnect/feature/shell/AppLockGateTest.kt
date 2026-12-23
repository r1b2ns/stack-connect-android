package one.zerosixteen.stackconnect.feature.shell

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import one.zerosixteen.stackconnect.core.designsystem.theme.StackTheme
import one.zerosixteen.stackconnect.core.security.AppLockStatus
import one.zerosixteen.stackconnect.feature.shell.lock.AppLockGate
import one.zerosixteen.stackconnect.feature.shell.lock.LockScreen
import java.util.Locale
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class AppLockGateTest {
    private var status by mutableStateOf(AppLockStatus())
    private var built = 0
    private var unlocks = 0

    @BeforeTest
    fun speakEnglish() = Locale.setDefault(Locale.US)

    private fun gateTest(hasScreenLock: Boolean = true, block: SkikoComposeUiTest.() -> Unit) = runSkikoComposeUiTest {
        setContent {
            StackTheme {
                AppLockGate(status, { false }, { LockScreen({ hasScreenLock }, {}, { unlocks++ }, {}) }) {
                    remember { built++ }
                    var count by remember { mutableIntStateOf(0) }
                    TextButton({ count++ }) { Text("Count $count") }
                }
            }
        }
        waitForIdle()
        block()
    }

    @Test
    fun aLockedStartBuildsNothingOfTheApp() = gateTest {
        assertEquals(0, built)
        onNodeWithText("StackConnect is locked").assertDoesNotExist()
        status = AppLockStatus(isLoaded = true, isEnabled = true, isLocked = true)
        onNodeWithText("Unlock").performClick()
        assertEquals(1, unlocks)
        assertEquals(0, built)
        status = status.copy(isLocked = false)
        onNodeWithText("Count 0").assertIsDisplayed()
    }

    @Test
    fun aLaterLockCoversTheAppAndGivesItBackAsItWas() {
        status = AppLockStatus(isLoaded = true, isEnabled = true, isLocked = false)
        gateTest {
            onNodeWithText("Count 0").performClick()
            status = status.copy(isLocked = true)
            onNodeWithText("StackConnect is locked").assertIsDisplayed()
            status = status.copy(isLocked = false)
            onNodeWithText("StackConnect is locked").assertDoesNotExist()
            onNodeWithText("Count 1").assertIsDisplayed()
            assertEquals(1, built)
        }
    }

    @Test
    fun withoutAScreenLockItSaysHowToGetIn() {
        status = AppLockStatus(isLoaded = true, isEnabled = true, isLocked = true)
        gateTest(hasScreenLock = false) {
            onNodeWithText("Open settings").assertIsDisplayed()
            onNodeWithText("Unlock").assertDoesNotExist()
        }
    }
}
