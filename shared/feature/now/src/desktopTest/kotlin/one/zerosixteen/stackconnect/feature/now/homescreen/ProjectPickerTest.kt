package one.zerosixteen.stackconnect.feature.now.homescreen

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import one.zerosixteen.stackconnect.core.designsystem.theme.StackTheme
import one.zerosixteen.stackconnect.core.model.NowWidgetTarget
import one.zerosixteen.stackconnect.core.now.FirebaseProjectNumbers
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class ProjectPickerTest {
    private val language = Locale.getDefault()
    private val projects = listOf("Pulse Timer", "Trailhead").map { FirebaseProjectNumbers("f", it.lowercase(), it, "Northwind Labs") }

    @BeforeTest
    fun inEnglish() = Locale.setDefault(Locale.ENGLISH)

    @AfterTest
    fun backToTheLanguage() = Locale.setDefault(language)

    @Test
    fun aSearchFindsTheProjectAndATapChoosesIt() = runSkikoComposeUiTest {
        val picked = mutableListOf<ChosenProject>()
        val state = ProjectPickerState(projects, chosen = NowWidgetTarget.FirebaseProject("f", "pulse timer"))
        setContent { StackTheme { ProjectPicker(state, picked::add, {}) } }
        onNodeWithText("Pulse Timer").assertIsSelected()
        onNode(hasSetTextAction()).performTextInput("trail")
        waitForIdle()
        onNodeWithText("Pulse Timer").assertDoesNotExist()
        onNodeWithText("Trailhead").performClick()
        assertEquals(listOf(ChosenProject("f", "trailhead", "Trailhead")), picked)
    }

    @Test
    fun withoutProjectsItSaysWhatToDo() = runSkikoComposeUiTest {
        setContent { StackTheme { ProjectPicker(ProjectPickerState(emptyList(), hasFirebaseAccount = false), {}, {}) } }
        onNode(hasText("Connect a Firebase account", substring = true)).assertExists()
    }
}
