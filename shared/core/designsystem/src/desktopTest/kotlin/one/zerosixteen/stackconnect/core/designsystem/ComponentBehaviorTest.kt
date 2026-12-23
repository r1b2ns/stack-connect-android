package one.zerosixteen.stackconnect.core.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.designsystem.analytics.LocalAnalyticsTracker
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackSearch
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.chart.ChartSeries
import one.zerosixteen.stackconnect.core.designsystem.chart.StackLineChart
import one.zerosixteen.stackconnect.core.designsystem.component.BottomBarSlot
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCodeField
import one.zerosixteen.stackconnect.core.designsystem.component.StackFab
import one.zerosixteen.stackconnect.core.designsystem.component.StackIconButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackNameDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSegmentedChoice
import one.zerosixteen.stackconnect.core.designsystem.component.rememberGuardedClose
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.StackTheme
import java.util.Locale
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class ComponentBehaviorTest {
    @BeforeTest
    fun speakEnglish() = Locale.setDefault(Locale.US)

    @Test
    fun aBusyButtonCannotBeTappedAgain() = stackUiTest {
        var taps = 0
        setContent { StackTheme { StackButton("Send", { taps++ }, isBusy = true) } }
        onNodeWithText("Send").assertIsNotEnabled().performClick()
        assertEquals(0, taps)
    }

    @Test
    fun aSmallButtonHasALargeTarget() = stackUiTest {
        setContent { StackTheme { StackIconButton(StackIcons.Close, "Close", {}) } }
        onNodeWithContentDescription("Close").assertHeightIsAtLeast(40.dp)
    }

    @Test
    fun aRowThatLosesALineGetsLowerAgain() = stackUiTest {
        var hasState by mutableStateOf(true)
        setContent {
            StackTheme {
                StackRow(
                    Modifier.testTag("row"),
                    action = RowAction.Click {},
                    supporting = {
                        Column {
                            Text("main")
                            if (hasState) Text("Running")
                        }
                    },
                ) { Text("trailhead-ios") }
            }
        }
        onNodeWithTag("row").assertHeightIsEqualTo(88.dp)
        hasState = false
        waitForIdle()
        onNodeWithTag("row").assertHeightIsEqualTo(72.dp)
        hasState = true
        waitForIdle()
        onNodeWithTag("row").assertHeightIsEqualTo(88.dp)
    }

    @Test
    fun theCreationButtonIsReadAloudInBothSizes() = stackUiTest {
        var isExtended by mutableStateOf(true)
        setContent { StackTheme { StackFab("Add code", StackIcons.Add, {}, isExtended = isExtended) } }
        onNodeWithContentDescription("Add code").assertExists()
        isExtended = false
        waitForIdle()
        onNodeWithContentDescription("Add code").assertExists()
    }

    @Test
    fun aBarThatShowsNothingLeavesTheRoomOfTheSystemBar() = stackUiTest {
        var showsBar by mutableStateOf(false)
        setContent {
            StackTheme {
                Box(Modifier.testTag("slot")) {
                    BottomBarSlot(Color.White, WindowInsets(bottom = 24.dp)) { if (showsBar) Box(Modifier.size(80.dp)) }
                }
            }
        }
        onNodeWithTag("slot").assertHeightIsEqualTo(24.dp)
        showsBar = true
        waitForIdle()
        onNodeWithTag("slot").assertHeightIsEqualTo(80.dp)
    }

    @Test
    fun aChoiceSaysWhichOneIsSelected() = stackUiTest {
        var selected by mutableStateOf("Day")
        setContent { StackTheme { StackSegmentedChoice(listOf("Day", "Week"), selected, { it }, { selected = it }) } }
        onNodeWithText("Week").performClick().assertIsOn()
        assertEquals("Week", selected)
    }

    @Test
    fun closingAFormWithChangesAsksFirst() = stackUiTest {
        var closed = 0
        var hasChanges by mutableStateOf(true)
        setContent {
            StackTheme {
                val close = rememberGuardedClose(hasChanges) { closed++ }
                TextButton(close) { Text("Leave") }
            }
        }
        onNodeWithText("Leave").performClick()
        assertEquals(0, closed)
        onNodeWithText("Keep Editing", ignoreCase = true).performClick()
        onNodeWithText("Leave").performClick()
        onNodeWithText("Discard").performClick()
        assertEquals(1, closed)
        hasChanges = false
        onNodeWithText("Leave").performClick()
        assertEquals(2, closed)
    }

    @Test
    fun anEmptyNameIsRefusedAndExplained() = stackUiTest {
        var saved: String? = null
        setContent { StackTheme { StackNameDialog("New group", "Name", " ", { saved = it }, {}) } }
        onNodeWithText("Save").performClick()
        assertEquals(null, saved)
        onNode(hasSetTextAction()).performTextInput("Work ")
        onNodeWithText("Save").performClick()
        assertEquals("Work", saved)
    }

    @Test
    fun aCodeFieldTakesDigitsOnlyAlsoWhenPasted() = stackUiTest {
        lateinit var read: () -> String
        setContent {
            val state = rememberTextFieldState()
            read = { state.text.toString() }
            StackTheme { StackCodeField(state, 6, "Code") }
        }
        onNode(hasSetTextAction()).performTextInput("123-456 789")
        assertEquals("123456", read())
    }

    @Test
    fun aChartIsReadPointByPoint() = stackUiTest {
        setContent {
            StackTheme {
                StackLineChart(
                    listOf(ChartSeries("Users", listOf(1.0, 2.0, 3.0))),
                    listOf("Mon", "Tue", "Wed"),
                    { "${it.toInt()}" },
                    "Users",
                )
            }
        }
        val chart = onNodeWithContentDescription("Users")
        chart.assert(stateIs("Wed · 3"))
        chart.performSemanticsAction(SemanticsActions.SetProgress) { setProgress -> assertTrue(setProgress(0f)) }
        chart.assert(stateIs("Mon · 1"))
    }

    @Test
    fun aScreenIsCountedOnce() = stackUiTest {
        val events = mutableListOf<AnalyticsEvent>()
        var title by mutableStateOf("a")
        setContent { Tracked(events) { TrackedScreen(AnalyticsScreen.entries.first()) { Text(title) } } }
        title = "b"
        waitForIdle()
        assertEquals(listOf("screen_view"), events.map { it.name })
    }

    @Test
    fun aSearchIsCountedOnceUntilTheFieldIsEmptyAgain() = stackUiTest {
        val events = mutableListOf<AnalyticsEvent>()
        var query by mutableStateOf("")
        setContent { Tracked(events) { TrackedScreen(AnalyticsScreen.entries.first()) { TrackSearch(query, resultCount = 2) } } }

        fun type(text: String) {
            query = text
            waitForIdle()
            mainClock.advanceTimeBy(2_000)
        }
        listOf("a", "ab", "", "c").forEach(::type)
        assertEquals(2, events.count { it.name == "action" })
    }

    @Composable
    private fun Tracked(events: MutableList<AnalyticsEvent>, content: @Composable () -> Unit) {
        val tracker = object : AnalyticsTracker {
            override fun track(event: AnalyticsEvent) {
                events += event
            }
        }
        CompositionLocalProvider(LocalAnalyticsTracker provides tracker) { StackTheme(content = content) }
    }

    private fun stateIs(text: String) = SemanticsMatcher("state is $text") {
        it.config.getOrElseNullable(SemanticsProperties.StateDescription) { null } == text
    }
}
