package one.zerosixteen.stackconnect.feature.firebase

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnySibling
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.compose.ui.unit.Density
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import one.zerosixteen.stackconnect.core.designsystem.theme.StackTheme
import one.zerosixteen.stackconnect.core.fakedata.FakeDataMode
import one.zerosixteen.stackconnect.core.navigation.AccountRoute
import one.zerosixteen.stackconnect.core.navigation.LinkTarget
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.Route
import one.zerosixteen.stackconnect.feature.firebase.analytics.Dashboard
import one.zerosixteen.stackconnect.feature.firebase.apps.AppDetail
import one.zerosixteen.stackconnect.feature.firebase.apps.AppListPanes
import one.zerosixteen.stackconnect.feature.firebase.apps.NewApp
import one.zerosixteen.stackconnect.feature.firebase.config.ConditionEditor
import one.zerosixteen.stackconnect.feature.firebase.config.ConditionList
import one.zerosixteen.stackconnect.feature.firebase.config.ParameterDetail
import one.zerosixteen.stackconnect.feature.firebase.config.ParameterListPanes
import one.zerosixteen.stackconnect.feature.firebase.history.ComparisonPanes
import one.zerosixteen.stackconnect.feature.firebase.history.ValueDetail
import one.zerosixteen.stackconnect.feature.firebase.history.ValueKey
import one.zerosixteen.stackconnect.feature.firebase.history.VersionContents
import one.zerosixteen.stackconnect.feature.firebase.history.VersionDetail
import one.zerosixteen.stackconnect.feature.firebase.history.VersionListPanes
import one.zerosixteen.stackconnect.feature.firebase.messaging.Messaging
import one.zerosixteen.stackconnect.feature.firebase.messaging.NewCampaign
import one.zerosixteen.stackconnect.feature.firebase.project.ProjectDetail
import one.zerosixteen.stackconnect.feature.firebase.projects.ProjectListPanes
import org.koin.compose.KoinIsolatedContext
import java.util.Locale
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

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
        content: @Composable () -> Unit,
        block: SkikoComposeUiTest.() -> Unit,
    ) {
        Dispatchers.setMain(Dispatchers.Unconfined)
        val demo = Demo(mode)
        runBlocking { demo.seed(mode) }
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
        // A line of code says its text and what happened to it in its description.
        waitUntilAtLeastOneExists(hasText(text, substring = true) or hasContentDescription(text, substring = true), timeoutMillis = 20_000)
    } catch (timeout: ComposeTimeoutException) {
        throw AssertionError("\"$text\" is not in ${texts()}", timeout)
    }

    private fun SkikoComposeUiTest.texts(): List<String> = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text))
        .fetchSemanticsNodes()
        .flatMap { node -> node.config[SemanticsProperties.Text].map { it.text } }

    private fun everywhere(shows: String, content: @Composable () -> Unit) {
        screen(content = content) { waitFor(shows) }
        screen(fontScale = 2f, content = content) { waitFor(shows) }
        screen(WIDE, content = content) { waitFor(shows) }
    }

    @Test
    fun theProjectsAndTheirApps() {
        everywhere("mosaic-notes-91c0e") { ProjectListPanes(NORTHWIND, navigator) }
        everywhere("Remote Config") { ProjectDetail(NORTHWIND, TRAILHEAD, navigator, navigator::back) }
        everywhere("Trailhead iOS") { AppListPanes(NORTHWIND, TRAILHEAD, navigator) }
        everywhere("google-services.json") { AppDetail(NORTHWIND, TRAILHEAD, ANDROID_APP, navigator, navigator::back) }
        everywhere("iPhone, iPad") { NewApp(NORTHWIND, TRAILHEAD, navigator::back) }
    }

    @Test
    fun remoteConfigAndItsForms() {
        everywhere("gps_interval_seconds") { ParameterListPanes(NORTHWIND, TRAILHEAD, navigator) }
        everywhere("Condition values") { ParameterDetail(NORTHWIND, TRAILHEAD, "welcome_message", navigator, navigator::back) }
        everywhere("Beta testers") { ConditionList(NORTHWIND, TRAILHEAD, navigator) }
        everywhere("Applies if") { ConditionEditor(NORTHWIND, TRAILHEAD, "Brazil", navigator) { } }
        everywhere("Create condition") { ConditionEditor(NORTHWIND, TRAILHEAD, null, navigator) { } }
    }

    @Test
    fun theHistoryAndItsVersions() {
        everywhere("Enable the shade forecast for iOS") { VersionListPanes(NORTHWIND, TRAILHEAD, navigator) }
        everywhere("Changes since #46") { VersionDetail(NORTHWIND, TRAILHEAD, "47", navigator, navigator::back) }
        everywhere("1 · iOS users") { VersionContents(NORTHWIND, TRAILHEAD, "46", parameter = null, navigator) }
        everywhere("Regions a user can keep offline") { VersionContents(NORTHWIND, TRAILHEAD, "46", "max_offline_regions", navigator) }
        everywhere("Premium") { ComparisonPanes(NORTHWIND, TRAILHEAD, "44", "47", navigator) }
        everywhere("contourInterval") {
            ValueDetail(NORTHWIND, TRAILHEAD, "46", "47", ValueKey("map_style_config"), navigator)
        }
    }

    @Test
    fun twoVersionsArePickedToCompare() = screen(content = { VersionListPanes(NORTHWIND, TRAILHEAD, navigator) }) {
        waitFor("Enable the shade forecast for iOS")
        onNodeWithContentDescription("Compare").performClick()
        waitFor("Choose 2 versions")
        waitFor("Choose two versions")
        onNodeWithText("#47").performClick()
        waitFor("1 selected")
        onNodeWithText("#45").performClick()
        onNodeWithText("Compare #45 and #47").performClick()
        assertEquals(RemoteConfigComparisonRoute(NORTHWIND, TRAILHEAD, "45", "47"), navigator.routes.single())
    }

    @Test
    fun aDifferenceOpensBesideTheOthers() = screen(WIDE, content = { ComparisonPanes(NORTHWIND, TRAILHEAD, "46", "47", navigator) }) {
        waitFor("min_supported_version")
        onNodeWithText("min_supported_version").performClick()
        waitFor("#46 → #47")
        waitFor("Older versions must update")
    }

    @Test
    fun messagingAndTheDashboard() {
        everywhere("Firebase does not provide a public API") { Messaging(NORTHWIND, TRAILHEAD, navigator) }
        everywhere("Send to all devices subscribed") { NewCampaign(NORTHWIND, TRAILHEAD) { } }
        everywhere("Users in last 30 minutes") { Dashboard(NORTHWIND, TRAILHEAD, navigator) }
    }

    @Test
    fun theReportsOpenInTheirTab() = screen(content = { Messaging(NORTHWIND, TRAILHEAD, navigator) }) {
        waitFor("Reports")
        onNodeWithText("Reports").performClick()
        waitFor("weekly_digest")
        waitFor("Delivered")
    }

    @Test
    fun aPushIsAskedAboutBeforeItIsSent() = screen(content = { Messaging(NORTHWIND, TRAILHEAD, navigator) }) {
        waitFor("New campaign")
        onNodeWithText("New campaign").performClick()
        waitFor("Send to all devices subscribed")
        onNodeWithText("Send").performClick()
        waitFor("Enter a title.")
        onNodeWithText("Title").performTextInput("New trails")
        onNodeWithText("Body").performTextInput("Three loops near you")
        onNode(hasText("Topic") and hasSetTextAction()).performScrollTo().performTextInput("news")
        onNodeWithText("Send").performClick()
        waitFor("Every device subscribed to news gets it")
        onNode(hasText("Send") and hasAnyAncestor(isDialog()) and hasClickAction() and hasAnySibling(hasText("Cancel"))).performClick()
        waitFor("Campaign sent")
    }

    @Test
    fun aDraftIsAskedAboutBeforeItIsPublishedOrLost() = screen(content = { ParameterListPanes(NORTHWIND, TRAILHEAD, navigator) }) {
        waitFor("gps_interval_seconds")
        onNodeWithContentDescription("New parameter").performClick()
        waitFor("Use in-app default")
        onNodeWithText("Name").performTextInput("a_new_one")
        onNodeWithText("Create").performClick()
        waitFor("1 unpublished change")
        onNodeWithText("Publish").performClick()
        waitFor("Publish 1 change?")
        onNodeWithText("Cancel").performClick()
        onNodeWithContentDescription("Back").performClick()
        waitFor("Discard 1 change?")
        assertEquals(0, navigator.backs)
        onNodeWithText("Discard").performClick()
        waitUntil(timeoutMillis = 20_000) { navigator.backs == 1 }
    }

    @Test
    fun anotherParameterDoesNotTakeTheFormWithChanges() = screen(WIDE, content = { ParameterListPanes(NORTHWIND, TRAILHEAD, navigator) }) {
        waitFor("gps_interval_seconds")
        onNodeWithText("gps_interval_seconds").performClick()
        waitFor("Condition values")
        onNodeWithText("Description").performTextInput("New. ")
        onNodeWithText("map_style_config", substring = true).performClick()
        waitFor("Discard changes?")
    }

    @Test
    fun theGearOpensTheAccount() = screen(content = { ProjectListPanes(NORTHWIND, navigator) }) {
        waitFor("mosaic-notes-91c0e")
        onNodeWithContentDescription("Account settings").performClick()
        assertEquals<List<Route>>(listOf(AccountRoute(NORTHWIND)), navigator.routes)
    }

    @Test
    fun aProjectOpensBesideTheListOnAWideWindow() = screen(WIDE, content = { ProjectListPanes(NORTHWIND, navigator) }) {
        waitFor("Trailhead")
        onNodeWithText("Trailhead").performClick()
        waitFor("trailhead-prod-4f2a1.appspot.example")
        waitFor("Apps")
        onNodeWithText("Apps").performClick()
        assertEquals(FirebaseAppsRoute(NORTHWIND, TRAILHEAD), navigator.routes.single())
    }

    @Test
    fun theServicesMoveWithoutDragging() = screen(content = { ProjectDetail(NORTHWIND, TRAILHEAD, navigator, navigator::back) }) {
        waitFor("Messaging")
        onNodeWithContentDescription("More options").performClick()
        onNodeWithText("Edit order").performClick()
        onNodeWithContentDescription("Move Apps").performClick()
        onNodeWithText("Move down").performClick()
        waitForIdle()
        val top = { text: String -> onNodeWithText(text).fetchSemanticsNode().positionInRoot.y }
        assertTrue(top("Remote Config") < top("Apps"))
    }

    @Test
    fun deletingAnAppIsAskedFirst() = screen(content = { AppDetail(NORTHWIND, TRAILHEAD, ANDROID_APP, navigator, navigator::back) }) {
        waitFor("google-services.json")
        onNodeWithText("Delete app").performScrollTo().performClick()
        waitFor("This action cannot be undone")
        assertEquals(0, navigator.backs)
        onNodeWithText("Delete").performClick()
        waitUntil(timeoutMillis = 20_000) { navigator.backs == 1 }
    }

    @Test
    fun aNewAppGoesBackToItsFirstStep() = screen(content = { NewApp(NORTHWIND, TRAILHEAD, navigator::back) }) {
        waitFor("Next")
        onNodeWithText("Next").performClick()
        onNodeWithText("Create").performClick()
        waitFor("Enter the Bundle ID.")
        onNodeWithContentDescription("Back").performClick()
        waitFor("Android phones and tablets")
        assertEquals(0, navigator.backs)
    }

    private companion object {
        val PHONE = Size(420f, 900f)
        val WIDE = Size(1280f, 900f)
        const val ANDROID_APP = "1:483920175624:android:3e9d7c1b5a2f4e60"
    }
}
