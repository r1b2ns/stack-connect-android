package one.zerosixteen.stackconnect.feature.googleplay

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import one.zerosixteen.stackconnect.core.designsystem.theme.StackTheme
import one.zerosixteen.stackconnect.core.fakedata.FakeDataMode
import one.zerosixteen.stackconnect.core.navigation.AccountRoute
import one.zerosixteen.stackconnect.core.navigation.GooglePlayReleaseRoute
import one.zerosixteen.stackconnect.core.navigation.GooglePlayTracksRoute
import one.zerosixteen.stackconnect.core.navigation.LinkTarget
import one.zerosixteen.stackconnect.core.navigation.LocalHasPush
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.Route
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.data.PlayAppRepository
import one.zerosixteen.stackconnect.core.sync.data.PlayUserRepository
import one.zerosixteen.stackconnect.feature.googleplay.app.App
import one.zerosixteen.stackconnect.feature.googleplay.list.AppListPanes
import one.zerosixteen.stackconnect.feature.googleplay.sections.AppInfo
import one.zerosixteen.stackconnect.feature.googleplay.sections.StoreListingsPanes
import one.zerosixteen.stackconnect.feature.googleplay.tracks.Release
import one.zerosixteen.stackconnect.feature.googleplay.tracks.Tracks
import one.zerosixteen.stackconnect.feature.googleplay.users.User
import org.koin.compose.KoinIsolatedContext
import org.koin.compose.koinInject
import java.util.Locale
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.coroutines.CoroutineContext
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

    /** The main thread of the app: what a ViewModel does there never runs in the middle of a composition. */
    private class MainThread : CoroutineDispatcher() {
        private val waiting = ConcurrentLinkedQueue<Runnable>()

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            waiting += block
        }

        fun run() {
            while (true) waiting.poll()?.run() ?: return
        }
    }

    private val navigator = Opened()
    private val main = MainThread()

    @BeforeTest
    fun speakEnglish() = Locale.setDefault(Locale.US)

    private fun screen(
        size: Size = PHONE,
        fontScale: Float = 1f,
        mode: FakeDataMode = FakeDataMode(isEnabled = true),
        hasReleases: Boolean = true,
        content: @Composable () -> Unit,
        block: SkikoComposeUiTest.() -> Unit,
    ) {
        Dispatchers.setMain(main)
        val demo = Demo(mode)
        demo.flags.allowReleases(hasReleases)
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
        // A button that floats has its text as a description.
        val shown = hasText(text, substring = true) or hasContentDescription(text)
        waitUntil(timeoutMillis = 20_000) {
            runOnUiThread { main.run() }
            onAllNodes(shown).fetchSemanticsNodes().isNotEmpty()
        }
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
    fun theAppsAndOneApp() {
        everywhere("Ledger Pocket") { AppListPanes(NORTHWIND, navigator) }
        everywhere("4.2.0") { App(NORTHWIND, TRAILHEAD, navigator, navigator::back) }
        everywhere("com.northwind.trailhead") { AppInfo(NORTHWIND, TRAILHEAD, navigator) }
        everywhere("English (United States)") { StoreListingsPanes(NORTHWIND, TRAILHEAD, navigator) }
    }

    @Test
    fun theGearOpensTheAccount() = screen(content = { AppListPanes(NORTHWIND, navigator) }) {
        waitFor("Ledger Pocket")
        onNodeWithContentDescription("Account settings").performClick()
        assertEquals<List<Route>>(listOf(AccountRoute(NORTHWIND)), navigator.routes)
    }

    @Test
    fun theTracksAndARelease() {
        everywhere("4.2.0") { Tracks(GooglePlayTracksRoute(NORTHWIND, TRAILHEAD), navigator) }
        val content: @Composable () -> Unit = {
            val tracks = koinInject<PlayAppRepository>()
            val accounts = koinInject<AccountRepository>()
            LaunchedEffect(Unit) { accounts.find(NORTHWIND)?.let { tracks.refreshTracks(it, TRAILHEAD) } }
            Release(GooglePlayReleaseRoute.of(NORTHWIND, TRAILHEAD, "production", listOf("4210")), navigator)
        }
        screen(content = content) {
            waitFor("Halt")
            onNodeWithText("Halt").performClick()
            waitFor("Halt rollout?")
        }
        screen(fontScale = 2f, content = content) { waitFor("Halt rollout") }
        // Without the flag there is nothing to change.
        screen(hasReleases = false, content = content) {
            waitFor("Version code 4210")
            onNodeWithText("Halt").assertDoesNotExist()
        }
    }

    @Test
    fun aRolloutIsPublishedFromTheMenuOfTheTracks() = screen(
        content = { Tracks(GooglePlayTracksRoute(NORTHWIND, TRAILHEAD), navigator) },
    ) {
        waitFor("Staged rollout: 20")
        onAllNodesWithContentDescription("More options, 4.2.0").onFirst().performClick()
        waitFor("Increase rollout")
        onNodeWithText("Increase rollout").performClick()
        waitFor("Release method")
        onNodeWithText("Save").performScrollTo().performClick()
        waitFor("Review checklist")
        onNodeWithText("Publish").performClick()
        waitFor("Staged rollout: 50")
    }

    @Test
    fun aNewReleaseIsOnlyOfferedWithTheFlag() {
        val content: @Composable () -> Unit = { App(NORTHWIND, TRAILHEAD, navigator, navigator::back) }
        screen(content = content) {
            waitFor("New release")
            onNodeWithContentDescription("New release").performClick()
            waitFor("Choose an uploaded bundle")
            onNodeWithText("Next").performClick()
            waitFor("Choose an app bundle first.")
        }
        screen(hasReleases = false, content = content) {
            waitFor("4.2.0")
            onNodeWithContentDescription("New release").assertDoesNotExist()
        }
    }

    @Test
    fun theBoardShowsTheReleaseAtItsSide() = screen(
        WIDE,
        content = { Tracks(GooglePlayTracksRoute(NORTHWIND, TRAILHEAD), navigator) },
    ) {
        waitFor("4.3.0")
        onAllNodesWithText("4.3.0")[0].performClick()
        waitFor("Open release")
    }

    @Test
    fun thePeople() {
        screen(content = { AppListPanes(NORTHWIND, navigator) }) {
            waitFor("Users")
            onNodeWithText("Users").performClick()
            waitFor("Dana")
            waitFor("Invite user")
            onNodeWithContentDescription("Invite user").performClick()
            waitFor("Role preset")
        }
        everywhere("dana") {
            val users = koinInject<PlayUserRepository>()
            val accounts = koinInject<AccountRepository>()
            var email by remember { mutableStateOf<String?>(null) }
            LaunchedEffect(Unit) {
                accounts.find(NORTHWIND)?.let { users.refresh(it) }
                email = users
                    .observe(NORTHWIND)
                    .first()
                    ?.users
                    ?.first { it.email.startsWith("dana") }
                    ?.email
            }
            email?.let { User(NORTHWIND, it, navigator::back) }
        }
    }

    @Test
    fun withoutADeveloperIdTheFormShows() = screen(
        mode = FakeDataMode(isEnabled = true, playDeveloperId = ""),
        content = { AppListPanes(NORTHWIND, navigator) },
    ) {
        waitFor("Users")
        onNodeWithText("Users").performClick()
        waitFor("Manage Play Console users")
    }

    @Test
    fun theUsedUpQuotaIsToldBelowTheList() = screen(
        mode = FakeDataMode(isEnabled = true, simulatesPlayQuota = true),
        content = { AppListPanes(NORTHWIND, navigator) },
    ) { waitFor("Release status paused") }

    @Test
    fun withoutPushAnAppHasNoAlertsAndNoSales() = listOf(true, false).forEach { hasPush ->
        screen(TALL, content = {
            CompositionLocalProvider(LocalHasPush provides hasPush) { App(NORTHWIND, TRAILHEAD, navigator, navigator::back) }
        }) {
            waitFor("Ratings")
            assertEquals(hasPush, "Revenue" in texts())
            onNodeWithContentDescription("More options").performClick()
            waitFor("Hide")
            assertEquals(hasPush, "Push notifications" in texts())
        }
    }

    private companion object {
        val PHONE = Size(420f, 900f)
        val WIDE = Size(1280f, 900f)

        /** Everything of an app at once. */
        val TALL = Size(412f, 3000f)
    }
}
