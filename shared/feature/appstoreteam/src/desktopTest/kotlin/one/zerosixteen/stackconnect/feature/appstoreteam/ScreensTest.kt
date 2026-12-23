package one.zerosixteen.stackconnect.feature.appstoreteam

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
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
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.appstoreui.DraftField
import one.zerosixteen.stackconnect.core.catalog.CertificateTypes
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.theme.StackTheme
import one.zerosixteen.stackconnect.core.fakedata.FakeDataMode
import one.zerosixteen.stackconnect.core.model.BetaFeedbackKind
import one.zerosixteen.stackconnect.core.navigation.LinkTarget
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.Route
import one.zerosixteen.stackconnect.feature.appstoreteam.feedback.FeedbackDetail
import one.zerosixteen.stackconnect.feature.appstoreteam.feedback.FeedbackPanes
import one.zerosixteen.stackconnect.feature.appstoreteam.feedback.FeedbackSource
import one.zerosixteen.stackconnect.feature.appstoreteam.reports.ReportDetail
import one.zerosixteen.stackconnect.feature.appstoreteam.reports.ReportFiles
import one.zerosixteen.stackconnect.feature.appstoreteam.reports.ReportsPanes
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.CertificatesPanes
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.CreateCertificate
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.CreateCertificateActions
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.CreateCertificateScreen
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.CreateCertificateState
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.CreateProfile
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.CreateProfileActions
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.CreateProfileScreen
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.DevicesPanes
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.IdentifiersPanes
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.ImportDevices
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.ProfilesPanes
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.previewCertificates
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.previewProfileState
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.previewProfiles
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.BetaGroup
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.BuildDetail
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.BuildsPanes
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.TestFlightPanes
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.TestInformationEditor
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.Testers
import one.zerosixteen.stackconnect.feature.appstoreteam.users.InviteUser
import one.zerosixteen.stackconnect.feature.appstoreteam.users.UserDetail
import one.zerosixteen.stackconnect.feature.appstoreteam.users.UsersPanes
import org.koin.compose.KoinIsolatedContext
import java.util.Locale
import kotlin.test.BeforeTest
import kotlin.test.Test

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
    fun theUsers() {
        everywhere("Users (") { UsersPanes(STUDIO, navigator) }
        everywhere("Provisioning allowed") { UserDetail(STUDIO, "user-northwind-labs-3", navigator::back) }
        everywhere("Send invite") { InviteUser(STUDIO) {} }
    }

    @Test
    fun testFlight() {
        everywhere("All builds") { TestFlightPanes(STUDIO, TRAILHEAD, navigator) }
        everywhere("Group info") { BetaGroup(STUDIO, TRAILHEAD, "group-trailhead-external", navigator, navigator::back) }
        everywhere("@") { Testers(STUDIO, TRAILHEAD, "group-trailhead-external", navigator::back) }
        everywhere("Feedback email") { TestInformationEditor(STUDIO, TRAILHEAD, navigator::back) }
    }

    @Test
    fun theBuilds() {
        everywhere("Version ") { BuildsPanes(STUDIO, TRAILHEAD, null, navigator) }
        everywhere(
            "Bundle ID",
        ) { FeedbackDetail(FeedbackSource(STUDIO, TRAILHEAD, BetaFeedbackKind.CRASH), "crash-trailhead-0", navigator::back) }
        everywhere("Screenshots") {
            FeedbackDetail(FeedbackSource(STUDIO, TRAILHEAD, BetaFeedbackKind.SCREENSHOT), "screenshot-trailhead-0", navigator::back)
        }
        everywhere("feedback") { FeedbackPanes(FeedbackSource(STUDIO, TRAILHEAD, BetaFeedbackKind.SCREENSHOT), navigator) }
    }

    @Test
    fun theDetailOfABuildSaysThatOnlyAppleCanRestoreIt() {
        screen(Size(400f, 3000f), content = { BuildDetail(STUDIO, TRAILHEAD, "build-trailhead-ios-4210", navigator::back) }) {
            waitFor("Expire build")
            onAllNodesWithText("Expire build").onLast().performClick()
            waitFor("only Apple support can restore")
        }
    }

    @Test
    fun certificatesAndProfiles() {
        everywhere("Developer ID Application") { CertificatesPanes(STUDIO, navigator) }
        everywhere("Apple Development") { CreateCertificate(STUDIO, navigator::back) }
        everywhere("Ad Hoc") { ProfilesPanes(STUDIO, navigator) }
        everywhere("iOS App Store") { CreateProfile(STUDIO, navigator::back) }
    }

    /** The facts of a new profile once had the key of the step itself, which closed the app. */
    @Test
    fun whatWasMade() {
        everywhere("Profile created") {
            CreateProfileScreen(
                previewProfileState.copy(created = previewProfiles.first()),
                DraftField(),
                isCreating = false,
                rememberStackSnackbarState(),
                CreateProfileActions(),
            )
        }
        everywhere("Certificate created") {
            CreateCertificateScreen(
                CreateCertificateState(CertificateTypes.software.first(), created = previewCertificates.first()),
                DraftField(),
                isCreating = false,
                rememberStackSnackbarState(),
                CreateCertificateActions(),
            )
        }
    }

    @Test
    fun identifiersAndDevices() {
        everywhere("Amperia") { IdentifiersPanes(STUDIO, navigator) }
        everywhere("iPhone") { DevicesPanes(STUDIO, navigator) }
        everywhere("Choose file") { ImportDevices(STUDIO, navigator::back) }
    }

    @Test
    fun analytics() {
        everywhere("Discovery and engagement") { ReportsPanes(STUDIO, TRAILHEAD, navigator) }
        everywhere("Daily") { ReportDetail(STUDIO, TRAILHEAD, "App Store Downloads", navigator, navigator::back) }
        everywhere("No files") { ReportFiles(STUDIO, TRAILHEAD, "App Store Downloads", navigator::back) }
    }

    private companion object {
        val PHONE = Size(420f, 900f)
        val WIDE = Size(1280f, 900f)
    }
}
