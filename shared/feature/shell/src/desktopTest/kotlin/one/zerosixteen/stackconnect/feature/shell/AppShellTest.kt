package one.zerosixteen.stackconnect.feature.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import androidx.window.core.layout.WindowSizeClass
import kotlinx.coroutines.channels.Channel
import one.zerosixteen.stackconnect.core.designsystem.theme.StackTheme
import one.zerosixteen.stackconnect.core.navigation.AllReviewsRoute
import one.zerosixteen.stackconnect.core.navigation.AppOverlay
import one.zerosixteen.stackconnect.core.navigation.AppRestart
import one.zerosixteen.stackconnect.core.navigation.AppStoreAppRoute
import one.zerosixteen.stackconnect.core.navigation.AppStoreAppsRoute
import one.zerosixteen.stackconnect.core.navigation.FeatureEntry
import one.zerosixteen.stackconnect.core.navigation.LinkTarget
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.NetworkAuditRoute
import one.zerosixteen.stackconnect.core.navigation.OnTabReselected
import one.zerosixteen.stackconnect.core.navigation.TopLevelDestination
import one.zerosixteen.stackconnect.feature.shell.navigation.NavigationLabel
import one.zerosixteen.stackconnect.feature.shell.navigation.navigationType
import java.util.Locale
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class AppShellTest {
    private val links = Channel<LinkTarget>(Channel.UNLIMITED)
    private val events = mutableListOf<ShellEvent>()
    private var reselections = 0

    @BeforeTest
    fun speakEnglish() = Locale.setDefault(Locale.US)

    private inner class Feature : FeatureEntry {
        override val roots: Map<TopLevelDestination, @Composable (Navigator) -> Unit> = mapOf(
            TopLevelDestination.NOW to { navigator -> Root("Now root", navigator) },
            TopLevelDestination.PROJECTS to { navigator -> Root("Projects root", navigator) },
        )

        override fun NavGraphBuilder.screens(navigator: Navigator) {
            composable<AppStoreAppsRoute> { entry ->
                val account = entry.toRoute<AppStoreAppsRoute>().accountId
                TextButton({ navigator.open(AppStoreAppRoute(account, "1")) }) { Text("Apps of $account") }
            }
            composable<AppStoreAppRoute> { entry ->
                val route = entry.toRoute<AppStoreAppRoute>()
                Column {
                    Text("App ${route.appId} of ${route.accountId}")
                    TextButton(navigator::back) { Text("Leave") }
                    TextButton(navigator::backToRoot) { Text("Delete") }
                }
            }
        }
    }

    @Composable
    private fun Root(name: String, navigator: Navigator) {
        var count by rememberSaveable { mutableIntStateOf(0) }
        OnTabReselected { reselections++ }
        Column {
            Text(name)
            TextButton({ count++ }) { Text("Count $count") }
            TextButton({ navigator.open(AppStoreAppsRoute("a")) }) { Text("Open apps") }
            TextButton({ navigator.open(AllReviewsRoute) }) { Text("Open reviews") }
        }
    }

    private fun shellTest(width: Float = 412f, block: suspend SkikoComposeUiTest.() -> Unit) =
        runSkikoComposeUiTest(size = Size(width, 915f)) {
            setContent { StackTheme { AppShell(listOf(Feature()), isOffline = false, nextLink = links::receive, onEvent = events::add) } }
            waitForIdle()
            block()
        }

    private fun SkikoComposeUiTest.tab(name: String) = onNode(
        hasText(name) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab),
    )

    private fun SkikoComposeUiTest.shows(text: String) = onNodeWithText(text).assertIsDisplayed()

    private fun SkikoComposeUiTest.send(target: LinkTarget) {
        links.trySend(target)
        waitForIdle()
    }

    @Test
    fun everyTabKeepsItsScreensAndTheirState() = shellTest {
        onNodeWithText("Count 0").performClick()
        onNodeWithText("Open apps").performClick()
        shows("Apps of a")
        tabWhenHidden("Projects")
        shows("Projects root")
        shows("Count 0")
        send(LinkTarget(TopLevelDestination.NOW))
        shows("Now root")
        shows("Count 1")
    }

    /** The bar is away on a pushed screen: the keyboard still changes the tab. */
    private fun SkikoComposeUiTest.tabWhenHidden(name: String) {
        check(name == "Projects")
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.Two) } }
        waitForIdle()
    }

    @Test
    fun aRailStaysAndGivesTheScreensBack() = shellTest(width = 900f) {
        onNodeWithText("Open apps").performClick()
        onNodeWithText("Apps of a").performClick()
        shows("App 1 of a")
        tab("Projects").performClick().assertIsSelected()
        shows("Projects root")
        tab("Now").performClick()
        shows("App 1 of a")
        tab("Now").performClick()
        shows("Now root")
        assertEquals(0, reselections)
        tab("Now").performClick()
        waitForIdle()
        assertEquals(1, reselections)
        assertEquals(
            listOf(
                ShellEvent.LayoutChanged(isCompact = false),
                ShellEvent.TabChanged(TopLevelDestination.PROJECTS, isCommand = false),
                ShellEvent.TabChanged(TopLevelDestination.NOW, isCommand = false),
            ),
            events,
        )
    }

    @Test
    fun aLinkBuildsTheWayTheUserWouldHaveWalked() = shellTest {
        send(LinkTarget(TopLevelDestination.NOW, listOf(AppStoreAppsRoute("b"), AppStoreAppRoute("b", "7"))))
        shows("App 7 of b")
        onNodeWithText("Leave").performClick()
        shows("Apps of b")
    }

    @Test
    fun aLinkStartsItsTabOverAndLeavesTheOthersAlone() = shellTest(width = 900f) {
        tab("Projects").performClick()
        onNodeWithText("Open apps").performClick()
        shows("Apps of a")
        send(LinkTarget(TopLevelDestination.NOW, listOf(AppStoreAppsRoute("b"))))
        shows("Apps of b")
        tab("Projects").performClick()
        shows("Apps of a")
        send(LinkTarget(TopLevelDestination.PROJECTS))
        shows("Projects root")
    }

    @Test
    fun aLinkToAnotherTabForgetsTheScreensThatTabHad() = shellTest(width = 900f) {
        tab("Projects").performClick()
        onNodeWithText("Open apps").performClick()
        tab("Now").performClick()
        send(LinkTarget(TopLevelDestination.PROJECTS, listOf(AppStoreAppRoute("c", "3"))))
        shows("App 3 of c")
        onNodeWithText("Leave").performClick()
        shows("Projects root")
    }

    @Test
    fun aLinkToNowForgetsWhatNowHadBeforeTheUserLeftIt() = shellTest(width = 900f) {
        onNodeWithText("Open apps").performClick()
        tab("Projects").performClick()
        send(LinkTarget(TopLevelDestination.NOW))
        shows("Now root")
        tab("Projects").performClick()
        tab("Now").performClick()
        shows("Now root")
    }

    @Test
    fun whatIsGoneLeavesNoScreenInAnyTab() = shellTest(width = 900f) {
        onNodeWithText("Open apps").performClick()
        tab("Projects").performClick()
        onNodeWithText("Open apps").performClick()
        onNodeWithText("Apps of a").performClick()
        onNodeWithText("Delete").performClick()
        shows("Projects root")
        tab("Now").performClick()
        shows("Now root")
        onNodeWithText("Open apps").performClick()
        tab("Projects").performClick()
        tab("Now").performClick()
        shows("Apps of a")
    }

    @Test
    fun aLinkCanOpenOverWhatIsThere() = shellTest {
        onNodeWithText("Open apps").performClick()
        send(LinkTarget(TopLevelDestination.NOW, listOf(AppStoreAppRoute("a", "9")), keepsStack = true))
        onNodeWithText("Leave").performClick()
        shows("Apps of a")
    }

    @Test
    fun aScreenThatDoesNotExistYetSaysSo() = shellTest {
        onNodeWithText("Open reviews").performClick()
        shows("Not available yet")
        send(LinkTarget(TopLevelDestination.SETTINGS, listOf(NetworkAuditRoute)))
        shows("Not available yet")
    }

    @Test
    fun theBarOpensEveryTab() = shellTest {
        tab("Authenticator").performClick()
        shows("Not available yet")
        tab("Settings").performClick().assertIsSelected()
    }

    /** "Authenticator" and "Einstellungen" side by side at the largest text. */
    @Test
    fun theNamesOfTheTabsNeverTouch() = runSkikoComposeUiTest(size = Size(412f, 915f), Density(1f, 2f)) {
        setContent {
            StackTheme {
                Row {
                    repeat(4) {
                        Box(Modifier.width(103.dp)) { NavigationLabel("Authenticators", isBesideIcon = false) }
                    }
                }
            }
        }
        val names = List(4) { onAllNodesWithText("Authenticators")[it].getUnclippedBoundsInRoot() }
        assertTrue(names.zipWithNext().all { (left, right) -> right.left - left.right >= 8.dp }, "$names")
        assertEquals(1, names.map { it.height }.toSet().size)
    }

    @Test
    fun theLongestNameOfATabIsWholeInTheRail() = runSkikoComposeUiTest(size = Size(412f, 915f), Density(1f, 1.3f)) {
        setContent { StackTheme { Box(Modifier.width(96.dp)) { NavigationLabel("Authentificateur", isBesideIcon = false) } } }
        val layouts = mutableListOf<TextLayoutResult>()
        onNodeWithText(
            "Authentificateur",
        ).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { read -> assertTrue(read(layouts)) }
        assertFalse(layouts.single().didOverflowWidth)
    }

    @Test
    fun anOverlayCoversEveryTabAndOpensScreensInTheOneThatShows() = runSkikoComposeUiTest(size = Size(900f, 915f)) {
        val overlay = object : AppOverlay {
            @Composable
            override fun Content(navigator: Navigator) =
                TextButton({ navigator.open(AppStoreAppsRoute("o")) }) { Text("Over everything") }
        }
        setContent {
            StackTheme { AppShell(listOf(Feature()), isOffline = false, links::receive, events::add, listOf(overlay)) }
        }
        tab("Projects").performClick()
        onNodeWithText("Over everything").performClick()
        shows("Apps of o")
        tab("Now").performClick()
        shows("Now root")
        shows("Over everything")
    }

    @Test
    fun anOverlayKnowsWhetherAScreenIsOpen() = runSkikoComposeUiTest(size = Size(900f, 915f)) {
        val overlay = object : AppOverlay {
            @Composable
            override fun Content(navigator: Navigator) {
                val hasOpenScreens by navigator.hasOpenScreens.collectAsState(false)
                Text(if (hasOpenScreens) "Waits" else "Covers")
            }
        }
        setContent {
            StackTheme { AppShell(listOf(Feature()), isOffline = false, links::receive, events::add, listOf(overlay)) }
        }
        shows("Covers")
        onNodeWithText("Open apps").performClick()
        shows("Waits")
        onNodeWithText("Apps of a").performClick()
        onNodeWithText("Leave").performClick()
        shows("Waits")
    }

    @Test
    fun aRestartForgetsWhatEveryTabShowed() = runSkikoComposeUiTest(size = Size(900f, 915f)) {
        val restart = AppRestart()
        setContent {
            val restarts by restart.count.collectAsState()
            StackTheme { key(restarts) { AppShell(listOf(Feature()), isOffline = false, links::receive, events::add) } }
        }
        onNodeWithText("Open apps").performClick()
        tab("Projects").performClick()
        restart.restart()
        waitForIdle()
        shows("Now root")
    }

    @Test
    fun theWindowDecidesBetweenBarAndRail() {
        fun type(width: Int, height: Int) = navigationType(WindowSizeClass.BREAKPOINTS_V2.last { it.fits(width, height) })
        assertEquals(NavigationSuiteType.ShortNavigationBarCompact, type(400, 900))
        assertEquals(NavigationSuiteType.ShortNavigationBarMedium, type(900, 400))
        assertEquals(NavigationSuiteType.WideNavigationRailCollapsed, type(700, 900))
        assertEquals(NavigationSuiteType.WideNavigationRailCollapsed, type(1_000, 700))
        assertEquals(NavigationSuiteType.WideNavigationRailExpanded, type(1_300, 900))
    }

    private fun WindowSizeClass.fits(width: Int, height: Int) = minWidthDp <= width && minHeightDp <= height
}
