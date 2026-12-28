package one.zerosixteen.stackconnect.feature.appstore

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.compose.ui.unit.Density
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import one.zerosixteen.stackconnect.core.appstoreui.OptionSheet
import one.zerosixteen.stackconnect.core.designsystem.theme.StackTheme
import one.zerosixteen.stackconnect.core.fakedata.FakeDataMode
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.navigation.AccountRoute
import one.zerosixteen.stackconnect.core.navigation.LinkTarget
import one.zerosixteen.stackconnect.core.navigation.LocalHasPush
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.Route
import one.zerosixteen.stackconnect.feature.appstore.app.AppDetail
import one.zerosixteen.stackconnect.feature.appstore.history.AppHistory
import one.zerosixteen.stackconnect.feature.appstore.info.AppAccessibility
import one.zerosixteen.stackconnect.feature.appstore.info.AppInformation
import one.zerosixteen.stackconnect.feature.appstore.info.AppPrivacy
import one.zerosixteen.stackconnect.feature.appstore.info.Localizations
import one.zerosixteen.stackconnect.feature.appstore.list.AppListPanes
import one.zerosixteen.stackconnect.feature.appstore.reviews.AllReviewsPanes
import one.zerosixteen.stackconnect.feature.appstore.reviews.AppReviewsPanes
import one.zerosixteen.stackconnect.feature.appstore.submissions.SubmissionsPanes
import one.zerosixteen.stackconnect.feature.appstore.templates.ReplyTemplates
import one.zerosixteen.stackconnect.feature.appstore.version.ReviewContactDialog
import one.zerosixteen.stackconnect.feature.appstore.version.ReviewContactForm
import one.zerosixteen.stackconnect.feature.appstore.version.ReviewContactState
import one.zerosixteen.stackconnect.feature.appstore.version.VersionDetail
import one.zerosixteen.stackconnect.feature.appstore.version.VersionListPanes
import org.koin.compose.KoinIsolatedContext
import java.util.Locale
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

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

    private fun screen(size: Size = PHONE, fontScale: Float = 1f, content: @Composable () -> Unit, block: SkikoComposeUiTest.() -> Unit) {
        Dispatchers.setMain(Dispatchers.Unconfined)
        val mode = FakeDataMode(isEnabled = true)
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
        waitUntilAtLeastOneExists(hasText(text, substring = true), timeoutMillis = 20_000)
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
    fun theListAndTheApp() {
        everywhere("Orbit Focus") { AppListPanes(STUDIO, navigator) }
        everywhere("4.2.0") { AppDetail(STUDIO, TRAILHEAD, navigator, navigator::back) }
        everywhere("4.1.2") { VersionListPanes(STUDIO, TRAILHEAD, AppPlatform.IOS, navigator) }
    }

    @Test
    fun theGearOpensTheAccount() = screen(content = { AppListPanes(STUDIO, navigator) }) {
        waitFor("Orbit Focus")
        onNodeWithContentDescription("Account settings").performClick()
        assertEquals<List<Route>>(listOf(AccountRoute(STUDIO)), navigator.routes)
    }

    @Test
    fun theInformationAndTheReviewOfAnApp() {
        everywhere("com.northwind.trailhead") { AppInformation(STUDIO, TRAILHEAD, navigator) }
        everywhere("Portuguese (Brazil)") { Localizations(STUDIO, TRAILHEAD, navigator) }
        everywhere("Portuguese (Brazil)") { AppPrivacy(STUDIO, TRAILHEAD, navigator) }
        everywhere("iPhone") { AppAccessibility(STUDIO, TRAILHEAD, navigator) }
        everywhere("Version created") { AppHistory(STUDIO, TRAILHEAD, navigator) }
        everywhere("in progress") { SubmissionsPanes(STUDIO, TRAILHEAD, navigator) }
    }

    @Test
    fun theDateOfAScheduledReleaseIsOnTheVersionAndInItsEditor() {
        val content: @Composable () -> Unit = { VersionDetail(STUDIO, ORBIT, ORBIT_DRAFT, navigator, onBack = null) }
        everywhere("Scheduled release · ", content)
        // Without the bar at the bottom, which covers the row on a phone until the page is scrolled to its end.
        screen(WIDE, content = content) {
            waitFor("Scheduled release · ")
            onNodeWithText("App Store version release").performScrollTo().performClick()
            waitFor("Release time")
            onNodeWithText("can't be read", substring = true).assertDoesNotExist()
        }
    }

    @Test
    fun aVersionWithoutReviewDetailsShowsAnEmptyFormToSave() = screen(
        content = {
            val form = remember { ReviewContactForm() }
            ReviewContactDialog(ReviewContactState(isLoading = false), form, isSaving = false, {}, {}, {}, {})
        },
    ) {
        waitFor("Contact information")
        onNodeWithText("Save").assertIsEnabled()
    }

    @Test
    fun aPrivacyAddressCanBeEmptied() = screen(content = { AppPrivacy(STUDIO, TRAILHEAD, navigator) }) {
        waitFor("https://")
        onNodeWithText("English (United States)").performClick()
        waitFor("Privacy choices URL")
        onNode(hasSetTextAction() and hasText("Privacy policy URL")).performTextClearance()
        onNodeWithText("Save").performClick()
        waitFor("Privacy updated")
    }

    @Test
    fun theReviews() {
        everywhere("Saved my weekend") { AppReviewsPanes(STUDIO, TRAILHEAD, navigator) }
        everywhere("Crashes since the update") { AllReviewsPanes(navigator) }
    }

    @Test
    fun anEmptySheetOfTemplatesOpensAndMakesOne() = screen(content = { ReplyTemplates(LEDGER_ACCOUNT, {}, {}) }) {
        waitFor("No templates")
        onNodeWithText("New template").performClick()
        waitFor("Only you can see this name")
    }

    @Test
    fun aSearchInASheetWithoutAnyResultSaysSo() = screen(
        content = { OptionSheet("Languages", (1..20).map { "Option $it" }, null, { it }, {}, {}) },
    ) {
        waitFor("Option 1")
        onNode(hasSetTextAction()).performTextInput("zzz")
        waitFor("zzz\"")
    }

    @Test
    fun aDeviceIsPickedFromASheet() = screen(content = { AppAccessibility(STUDIO, TRAILHEAD, navigator) }) {
        waitFor("iPhone")
        onNodeWithContentDescription("Add device").performClick()
        waitFor("Apple TV")
        onNodeWithText("Apple TV").performClick()
        waitFor("Screen reader support")
    }

    @Test
    fun withoutPushAnAppHasNoAlertsAndNoSales() = listOf(true, false).forEach { hasPush ->
        screen(TALL, content = {
            CompositionLocalProvider(LocalHasPush provides hasPush) { AppDetail(STUDIO, TRAILHEAD, navigator, navigator::back) }
        }) {
            waitFor("Analytics")
            assertEquals(hasPush, "Revenue" in texts())
            onNodeWithContentDescription("More options").performClick()
            waitFor("Refresh")
            assertEquals(hasPush, "Push" in texts())
        }
    }

    private companion object {
        val PHONE = Size(420f, 900f)
        val WIDE = Size(1280f, 900f)
        const val ORBIT_DRAFT = "ver-orbit-focus-mac-os-3.0.0"

        /** It has no templates. */
        const val LEDGER_ACCOUNT = "fake.asc.personal"

        /** Everything of an app at once. */
        val TALL = Size(412f, 3000f)
    }
}
