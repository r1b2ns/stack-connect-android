package one.zerosixteen.stackconnect.core.designsystem

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import one.zerosixteen.stackconnect.core.designsystem.adaptive.StackListDetail
import one.zerosixteen.stackconnect.core.designsystem.theme.StackTheme
import java.util.Locale
import kotlin.test.BeforeTest
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class PaneBehaviorTest {
    @BeforeTest
    fun speakEnglish() = Locale.setDefault(Locale.US)

    @Test
    fun aNarrowWindowShowsTheDetailOverTheListWithAWayBack() = stackUiTest(width = 400f) {
        content()
        onNodeWithText("Open one").performClick()
        onNodeWithText("Detail one").assertIsDisplayed()
        onNodeWithText("Open one").assertDoesNotExist()
        onNodeWithText("Back").performClick()
        onNodeWithText("Open one").assertIsDisplayed()
    }

    @Test
    fun aWideWindowShowsBothAndNoBackArrow() = stackUiTest(width = 1_000f) {
        content()
        onNodeWithText("Open one").performClick()
        onNodeWithText("Open one").assertIsDisplayed()
        onNodeWithText("Detail one").assertIsDisplayed()
        onNodeWithText("Selected one").assertIsDisplayed()
        onNodeWithText("Back").assertDoesNotExist()
    }

    private fun SkikoComposeUiTest.content() = setContent {
        StackTheme {
            StackListDetail(
                list = { selected, onOpen ->
                    TextButton({ onOpen("one") }) { Text("Open one") }
                    if (selected != null) Text("Selected $selected")
                },
                detail = { key, onBack ->
                    Text("Detail $key")
                    if (onBack != null) TextButton(onBack) { Text("Back") }
                },
            )
        }
    }
}
