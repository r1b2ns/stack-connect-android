package one.zerosixteen.stackconnect.core.designsystem

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasContentDescriptionExactly
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import one.zerosixteen.stackconnect.core.designsystem.chart.ChartSeries
import one.zerosixteen.stackconnect.core.designsystem.chart.StackBarChart
import one.zerosixteen.stackconnect.core.designsystem.component.BADGE_TAG
import one.zerosixteen.stackconnect.core.designsystem.component.LocalItemName
import one.zerosixteen.stackconnect.core.designsystem.component.LocalRowContainer
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackActionBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCodeField
import one.zerosixteen.stackconnect.core.designsystem.component.StackCopyableRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackCover
import one.zerosixteen.stackconnect.core.designsystem.component.StackDoneState
import one.zerosixteen.stackconnect.core.designsystem.component.StackDropdownField
import one.zerosixteen.stackconnect.core.designsystem.component.StackFilterChips
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackIconButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackInputChip
import one.zerosixteen.stackconnect.core.designsystem.component.StackIntroStage
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackPageDots
import one.zerosixteen.stackconnect.core.designsystem.component.StackRepositoryName
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSecretRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackStepHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSwipeRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.textColorOn
import one.zerosixteen.stackconnect.core.designsystem.theme.RevenueColors
import one.zerosixteen.stackconnect.core.designsystem.theme.StackTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.monospace
import java.util.Locale
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Defects the accessibility review found. Each one was on several screens. */
@OptIn(ExperimentalTestApi::class)
class ComponentAccessibilityTest {
    @BeforeTest
    fun speakEnglish() = Locale.setDefault(Locale.US)

    @Test
    fun theActionsOfASwipeAreOnTheRowThatGetsTheFocus() = stackUiTest {
        var hidden = 0
        setContent {
            StackTheme {
                StackSwipeRow(
                    endAction = StackAction("Hide", onClick = {
                        hidden++
                    }),
                ) { StackListRow("Trailhead", onClick = {}, position = RowPosition(0, 1)) }
            }
        }
        // TalkBack only reads the actions of the element itself, so the tree is not merged here.
        val row = onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions), useUnmergedTree = true)
        row.assert(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick))
        val action = row.fetchSemanticsNode().config[SemanticsActions.CustomActions].single()
        assertEquals("Hide", action.label)
        assertTrue(action.action())
        assertEquals(1, hidden)
    }

    @Test
    fun aRowThatIsOffKeepsTheColorOfItsCard() = stackUiTest {
        setContent {
            StackTheme {
                CompositionLocalProvider(LocalRowContainer provides Color.Red) {
                    StackListRow("Off", Modifier.testTag("row"), onClick = {}, enabled = false)
                }
            }
        }
        val pixels = onNodeWithTag("row").captureToImage().toPixelMap()
        assertEquals(Color.Red, pixels[pixels.width - 4, pixels.height / 2])
    }

    @Test
    fun theLockOfARepositoryLeavesTheLineOfALargeName() = stackUiTest {
        setContent {
            StackTheme {
                Column(Modifier.width(200.dp)) {
                    StackRepositoryName("ledger-pocket", isPrivate = true)
                    CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
                        StackRepositoryName("harbor-pocket", isPrivate = true)
                    }
                }
            }
        }
        val names = listOf("ledger-pocket", "harbor-pocket").map { onNodeWithText(it).getUnclippedBoundsInRoot() }
        val locks = onAllNodesWithContentDescription("Private").let { all ->
            listOf(all[0].getUnclippedBoundsInRoot(), all[1].getUnclippedBoundsInRoot())
        }
        assertTrue(locks[0].left >= names[0].right)
        assertTrue(locks[1].top >= names[1].bottom)
    }

    @Test
    fun theCountOnAnIconStaysInTheBarAtLargeText() = stackUiTest {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
                StackTheme {
                    StackTopAppBar(
                        "Trailhead",
                        actions = listOf(StackAction("Notifications", StackIcons.Add, badgeCount = 3) {}),
                    )
                }
            }
        }
        val icon = onNodeWithContentDescription("Notifications", substring = true, useUnmergedTree = true).getUnclippedBoundsInRoot()
        val count = onNodeWithTag(BADGE_TAG, useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue(count.top >= 0.dp && count.left < icon.right, "$count $icon")
    }

    /** TalkBack reads a description on the button and then the text in it. */
    @Test
    fun aButtonWithADescriptionIsReadOnce() = stackUiTest {
        setContent {
            StackTheme {
                Column {
                    StackButton("See more", {}, description = "See more, Trailhead")
                    CompositionLocalProvider(LocalItemName provides "Ledger") { StackButton("Retry", {}) }
                    StackInputChip("beta", onRemove = {})
                }
            }
        }
        listOf("See more" to "See more, Trailhead", "Retry" to "Retry, Ledger", "beta" to "beta, Remove").forEach { (shown, spoken) ->
            onNode(hasText(shown), useUnmergedTree = true).assert(hasContentDescriptionExactly(spoken))
            onNode(hasContentDescription(spoken) and hasClickAction()).assertExists()
        }
    }

    /** The button that opened the step keeps the focus, so nothing else would tell that the screen changed. */
    @Test
    fun aNewStepOfAFlowAndANewPageAreSaid() = stackUiTest {
        setContent {
            StackTheme {
                Column {
                    StackStepHeader("Your keys stay here")
                    StackPageDots(1, 3)
                }
            }
        }
        onNode(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "Your keys stay here")).assertExists()
        onNodeWithContentDescription("Page 2 of 3").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion))
    }

    @Test
    fun tabLeavesATextOfSeveralLines() = stackUiTest {
        val text = TextFieldState()
        setContent {
            StackTheme {
                Column {
                    StackTextField(rememberTextFieldState(), "Name")
                    StackTextField(text, "Notes", minLines = 3)
                    StackTextField(rememberTextFieldState(), "Link")
                }
            }
        }
        onNodeWithText("Notes").requestFocus()
        onNodeWithText("Notes").performKeyInput { pressKey(Key.Tab) }
        onNodeWithText("Link").assertIsFocused()
        onNodeWithText("Notes").requestFocus()
        onNodeWithText("Notes").performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.Tab) } }
        onNodeWithText("Name").assertIsFocused()
        assertEquals("", text.text.toString())
    }

    @Test
    fun anActionBarGrowsWithWhatItHolds() = stackUiTest {
        setContent {
            StackTheme {
                StackActionBar(Modifier.testTag("low")) { StackButton("Publish", {}) }
                StackActionBar(Modifier.testTag("tall")) { Box(Modifier.size(120.dp)) }
            }
        }
        onNodeWithTag("low").assertHeightIsEqualTo(64.dp)
        onNodeWithTag("tall").assertHeightIsAtLeast(120.dp)
    }

    @Test
    fun aButtonThatFillsAWideWindowStaysAButton() = stackUiTest {
        setContent {
            StackTheme {
                Column(Modifier.requiredWidth(1000.dp)) {
                    StackActionBar { StackButton("Publish", {}, Modifier.weight(1f)) }
                    StackButton("Create", {}, Modifier.fillMaxWidth())
                    StackButton("Close", {})
                }
            }
        }
        // The bar of 480 dp, less its margins.
        val published = onNodeWithText("Publish").getUnclippedBoundsInRoot()
        val created = onNodeWithText("Create").getUnclippedBoundsInRoot()
        assertTrue(published.right - published.left <= 448.dp, "$published")
        assertEquals(400.dp, created.right - created.left)
        assertTrue(onNodeWithText("Close").getUnclippedBoundsInRoot().run { right - left } < 200.dp)
    }

    @Test
    fun whatTakesThePlaceOfAScreenHasANameForTalkBack() = stackUiTest {
        fun pane(name: String) = SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, name)
        setContent {
            StackTheme {
                StackDoneState("Review sent", "The author gets it now.", "Done", {})
                StackCover({}, title = "The app is locked") { }
            }
        }
        onNode(pane("Review sent")).assertExists()
        onNode(pane("The app is locked")).assertExists()
    }

    @Test
    fun twoButtonsAtTheEndOfARowHaveAWholeTargetEach() = stackUiTest {
        setContent { StackTheme { StackSecretRow("API key", null, {}, {}) } }
        // The distance between the two, not the target Compose stretches over the neighbor.
        val left = onNodeWithContentDescription("Show, API key").getUnclippedBoundsInRoot()
        val right = onNodeWithContentDescription("Copy, API key").getUnclippedBoundsInRoot()
        assertTrue(right.left - left.left >= 48.dp, "${right.left - left.left}")
    }

    @Test
    fun theSameButtonOfTwoRowsHasTwoNames() = stackUiTest {
        setContent {
            StackTheme {
                StackCopyableRow("SKU", "1", {})
                StackListRow("Trailhead", trailing = { StackIconButton(StackIcons.Add, "Pin", {}) })
                StackListRow("Ledger", trailing = { StackIconButton(StackIcons.Add, "Pin Ledger", {}) })
            }
        }
        listOf("Copy, SKU", "Pin, Trailhead", "Pin Ledger").forEach { onAllNodesWithContentDescription(it).assertCountEquals(1) }
    }

    @Test
    fun aScreenAndAFormSayTheirNameWhenTheyOpen() = stackUiTest {
        setContent {
            StackTheme {
                StackTopAppBar("Submissions")
                StackFormDialog("New group", {}, "Save", {}, hasChanges = false) { Text("Fields") }
            }
        }
        listOf("Submissions", "New group").forEach {
            onNode(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, it)).assertExists()
        }
    }

    @Test
    fun aFilterIsOneChoiceOfSeveral() = stackUiTest {
        setContent { StackTheme { StackFilterChips(listOf("All", "Failed"), "All", { it }, {}) } }
        onNodeWithText("Failed").assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
    }

    @Test
    fun theDrawingOfAnIntroductionIsNotCut() = stackUiTest {
        setContent { StackTheme { StackIntroStage(isActive = false, Modifier.testTag("stage")) { Box(Modifier.size(300.dp)) } } }
        onNodeWithTag("stage", useUnmergedTree = true).assertHeightIsAtLeast(300.dp)
    }

    @Test
    fun aButtonInALineThatScrollsKeepsItsTextInOnePiece() = stackUiTest {
        setContent { StackTheme { Row(Modifier.horizontalScroll(rememberScrollState())) { StackButton("trailhead-ios", {}) } } }
        onNodeWithText("trailhead-ios").assertHeightIsEqualTo(40.dp)
    }

    @Test
    fun aLongValueOfAListIsShownWhole() = stackUiTest(width = 200f) {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
                StackTheme { StackDropdownField("Language", listOf("English (United States)"), "English (United States)", { it }, {}) }
            }
        }
        assertTrue(onNode(hasText("English (United States)")).getUnclippedBoundsInRoot().height > 90.dp)
    }

    @Test
    fun theArrowKeysMoveThroughAChart() = stackUiTest {
        setContent {
            StackTheme {
                StackBarChart(
                    listOf(ChartSeries("Users", listOf(1.0, 2.0))),
                    listOf("Mon", "Tue"),
                    { "$it" },
                    "Users",
                )
            }
        }
        val chart = onNodeWithContentDescription("Users").requestFocus().assertIsFocused()
        chart.performKeyInput { pressKey(Key.DirectionLeft) }
        chart.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Mon · 1.0"))
    }

    @Test
    fun aBadgeLeavesTheLineToTheTitleWhenTheTextIsLarge() {
        fun gap(fontScale: Float): Float {
            var result = 0f
            stackUiTest {
                setContent {
                    CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
                        StackTheme { StackListRow("avery-j", badge = { Text("Changes requested") }) }
                    }
                }
                val title = onNodeWithText("avery-j", useUnmergedTree = true).getUnclippedBoundsInRoot()
                val badge = onNodeWithText("Changes requested", useUnmergedTree = true).getUnclippedBoundsInRoot()
                result = (badge.top - title.bottom).value
            }
            return result
        }
        assertTrue(gap(1f) < 0f)
        assertTrue(gap(2f) >= 0f)
    }

    @Test
    fun theSyncLineSpeaksWithoutCoveringTheBar() = stackUiTest {
        setContent { StackTheme { StackScaffold({ StackTopAppBar("Accounts") }, syncLabel = "Syncing") { } } }
        onNodeWithContentDescription("Syncing").assertHeightIsEqualTo(4.dp)
    }

    @Test
    fun theDateUnderTheSmallTitleIsNotCut() = stackUiTest {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
                StackTheme { StackTopAppBar("Now", Modifier.testTag("bar"), subtitle = "Wednesday, December 23") }
            }
        }
        val bar = onNodeWithTag("bar").getUnclippedBoundsInRoot()
        val date = onNodeWithText("Wednesday, December 23").getUnclippedBoundsInRoot()
        assertTrue(date.bottom <= bar.bottom && onNodeWithText("Now").getUnclippedBoundsInRoot().top >= bar.top, "$date in $bar")
    }

    @Test
    fun aRowIsNoWiderThanCanBeReadOnAWideWindow() {
        fun width(window: Float, fillsWidth: Boolean = false): Float {
            var result = 0f
            stackUiTest(width = window) {
                setContent {
                    StackTheme {
                        StackScaffold({ StackTopAppBar("Apps") }, fillsWidth = fillsWidth) { padding ->
                            Column(Modifier.padding(padding)) { StackListRow("Trailhead", onClick = {}, position = RowPosition(0, 1)) }
                        }
                    }
                }
                result = onNode(hasClickAction()).getUnclippedBoundsInRoot().width.value
            }
            return result
        }
        assertEquals(840f, width(1280f), absoluteTolerance = 1f)
        assertEquals(1280f - 48f, width(1280f, fillsWidth = true), absoluteTolerance = 1f)
        assertEquals(700f - 48f, width(700f), absoluteTolerance = 1f)
        assertEquals(412f - 32f, width(412f), absoluteTolerance = 1f)
    }

    @Test
    fun theDigitsOfACodeKeepTheirOrderInARightToLeftLanguage() = stackUiTest {
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                StackTheme { StackCodeField(rememberTextFieldState("12"), 6, "Code") }
            }
        }

        fun left(digit: String) = onNodeWithText(digit, useUnmergedTree = true).getUnclippedBoundsInRoot().left
        assertTrue(left("1") < left("2"))
        assertEquals(TextDirection.Ltr, TextStyle().monospace().textDirection)
    }

    @Test
    fun smallTextOnAColorOfAUserCanBeRead() {
        val colors = List(64) { Color(red = it / 16 * 85, green = it / 4 % 4 * 85, blue = it % 4 * 85) }
        (colors + RevenueColors.appStore + RevenueColors.googlePlay).forEach { color ->
            val text = textColorOn(color).luminance()
            val levels = listOf(text, color.luminance()).sorted()
            assertTrue((levels[1] + 0.05f) / (levels[0] + 0.05f) >= 4.49f, "$color")
        }
        assertEquals(Color.White, textColorOn(RevenueColors.appStore))
    }
}
