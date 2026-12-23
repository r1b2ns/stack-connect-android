package one.zerosixteen.stackconnect.feature.now

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.compose.ui.test.waitUntilDoesNotExist
import androidx.compose.ui.unit.Density
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import one.zerosixteen.stackconnect.core.designsystem.theme.StackTheme
import one.zerosixteen.stackconnect.core.fakedata.FakeDataMode
import one.zerosixteen.stackconnect.core.model.NowWidgetKind
import one.zerosixteen.stackconnect.core.navigation.ConnectAccountRoute
import one.zerosixteen.stackconnect.core.navigation.LinkTarget
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.Route
import one.zerosixteen.stackconnect.core.now.isList
import one.zerosixteen.stackconnect.feature.now.board.NowRoot
import one.zerosixteen.stackconnect.feature.now.edit.EditNow
import one.zerosixteen.stackconnect.feature.now.gallery.NowGallery
import one.zerosixteen.stackconnect.feature.now.home.AllApps
import one.zerosixteen.stackconnect.feature.now.home.CustomizeWidgets
import one.zerosixteen.stackconnect.feature.now.list.ListSubject
import one.zerosixteen.stackconnect.feature.now.list.WidgetList
import org.koin.compose.KoinIsolatedContext
import java.util.Locale
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** Every screen draws what the demo has: on a phone, with the largest text and on a wide window. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class ScreensTest {
    private class Opened : Navigator {
        val routes = mutableListOf<Route>()
        var backs = 0

        override fun open(route: Route) {
            routes += route
        }

        override fun back() {
            backs++
        }

        override fun open(target: LinkTarget) = Unit
    }

    private val navigator = Opened()

    @BeforeTest
    fun speakEnglish() = Locale.setDefault(Locale.US)

    private fun screen(
        size: Size = PHONE,
        fontScale: Float = 1f,
        mode: FakeDataMode = FakeDataMode(isEnabled = true),
        prepare: suspend Demo.() -> Unit = {},
        content: @Composable () -> Unit,
        block: SkikoComposeUiTest.() -> Unit,
    ) {
        Dispatchers.setMain(Dispatchers.Unconfined)
        val demo = Demo(mode)
        runBlocking {
            demo.seed(mode)
            demo.prepare()
        }
        try {
            runSkikoComposeUiTest(size, Density(1f, fontScale)) {
                val owner = object : ViewModelStoreOwner {
                    override val viewModelStore = ViewModelStore()
                }
                setContent {
                    KoinIsolatedContext(demo.application) {
                        CompositionLocalProvider(LocalViewModelStoreOwner provides owner) { StackTheme { content() } }
                    }
                }
                block()
                owner.viewModelStore.clear()
            }
        } finally {
            demo.close()
            Dispatchers.resetMain()
        }
    }

    /** Says what was on screen when the text never comes: a timeout alone does not. */
    private fun SkikoComposeUiTest.waitFor(text: String) = try {
        waitUntilAtLeastOneExists(hasText(text, substring = true) or hasContentDescription(text, substring = true), timeoutMillis = 20_000)
    } catch (timeout: ComposeTimeoutException) {
        val shown = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text))
            .fetchSemanticsNodes()
            .flatMap { node -> node.config[SemanticsProperties.Text].map { it.text } }
        throw AssertionError("\"$text\" is not in $shown", timeout)
    }

    private fun everywhere(shows: String, content: @Composable () -> Unit) {
        screen(content = content) { waitFor(shows) }
        screen(fontScale = 2f, content = content) { waitFor(shows) }
        screen(WIDE, content = content) { waitFor(shows) }
    }

    @Test
    fun theBoard() = everywhere("Needs attention") { NowRoot(navigator) }

    @Test
    fun allAppsAndTheirWidgets() {
        everywhere("Northwind") { AllApps(navigator) }
        everywhere("Customize widgets") { CustomizeWidgets(navigator) }
    }

    @Test
    fun theGalleryAndTheEditing() {
        everywhere("Essentials") { NowGallery("toolbar", navigator) }
        everywhere("Live") { EditNow("menu", navigator) }
    }

    @Test
    fun theLists() {
        NowWidgetKind.entries.filter { it.isList && it != NowWidgetKind.REVIEWS }.forEach { kind ->
            screen(fontScale = 2f, content = { WidgetList(ListSubject.Widget(kind), navigator) }) {
                waitUntilDoesNotExist(hasText("Nothing here right now"), timeoutMillis = 20_000)
                waitUntilAtLeastOneExists(hasClickAction() and hasAnyAncestor(hasScrollAction()), timeoutMillis = 20_000)
            }
        }
    }

    @Test
    fun aReleaseWithoutADateShowsNone() =
        screen(content = { WidgetList(ListSubject.Widget(NowWidgetKind.ATTENTION), navigator) }) {
            waitFor("Not approved")
            onAllNodes(hasText("99999", substring = true)).assertCountEquals(0)
        }

    @Test
    fun theProjectOfAWidgetIsChosen() {
        screen(content = { CustomizeWidgets(navigator) }) {
            waitFor("Add Realtime users")
            onNodeWithContentDescription("Add Realtime users").performClick()
            waitFor("Mosaic Notes")
            onNodeWithText("Mosaic Notes").performClick()
            waitFor("Remove Realtime users · Mosaic Notes")
        }
        screen(size = TALL, content = { NowGallery("toolbar", navigator) }) {
            waitFor("Add Realtime")
            onNodeWithContentDescription("Add Realtime").performClick()
            waitFor("Mosaic Notes")
        }
    }

    @Test
    fun aSwipedCardStaysAfterUndo() = screen(content = { WidgetList(ListSubject.Widget(NowWidgetKind.LIVE), navigator) }) {
        waitFor("Release #808")
        onNodeWithText("Release #808").performTouchInput { swipeLeft() }
        waitFor("Undo")
        waitUntilDoesNotExist(hasText("Release #808"), timeoutMillis = 20_000)
        onNodeWithText("Undo").performClick()
        waitUntilDoesNotExist(hasText("Undo"), timeoutMillis = 20_000)
        waitFor("Release #808")
        // The row comes back as it was before the swipe, or it would leave again.
        mainClock.advanceTimeBy(3_000)
        waitForIdle()
        onNodeWithText("Undo").assertDoesNotExist()
        onNodeWithText("Release #808").assertExists()
    }

    @Test
    fun withoutAccountsOneIsAdded() = screen(
        mode = FakeDataMode(isEnabled = true, startsEmpty = true),
        content = { NowRoot(navigator) },
    ) {
        waitFor("Connect an account")
        onNode(hasText("Connect an account") and hasClickAction()).performClick()
        assertIs<ConnectAccountRoute>(navigator.routes.single())
    }

    @Test
    fun theBoardLeadsToAllApps() = screen(content = { NowRoot(navigator) }) {
        waitFor("All apps and accounts")
        onNodeWithText("All apps and accounts").performClick()
        assertEquals(listOf<Route>(AllAppsRoute), navigator.routes)
    }

    @Test
    fun anAccountOpensItsApps() = screen(content = { AllApps(navigator) }) {
        waitFor("Northwind")
        onAllNodes(hasText("Northwind", substring = true) and hasClickAction()).onFirst().performClick()
        assertEquals(1, navigator.routes.size)
    }

    @Test
    fun removingAWidgetIsAskedAbout() = screen(content = { EditNow("menu", navigator) }) {
        waitFor("Remove Live")
        onNodeWithContentDescription("Remove Live").performClick()
        waitUntilAtLeastOneExists(isDialog(), timeoutMillis = 20_000)
        onNode(hasText("Cancel") and hasAnyAncestor(isDialog())).performClick()
        waitFor("Remove Live")
    }

    private companion object {
        val PHONE = Size(412f, 915f)
        val TALL = Size(412f, 12_000f)
        val WIDE = Size(1280f, 800f)
    }
}
