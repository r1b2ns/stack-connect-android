package one.zerosixteen.stackconnect.feature.accounts

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.designsystem.analytics.LocalAnalyticsTracker
import one.zerosixteen.stackconnect.core.designsystem.theme.StackTheme
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.navigation.AppStoreAppsRoute
import one.zerosixteen.stackconnect.core.navigation.ConnectAccountRoute
import one.zerosixteen.stackconnect.core.navigation.ConnectSource
import one.zerosixteen.stackconnect.core.navigation.FirebaseProjectsRoute
import one.zerosixteen.stackconnect.core.navigation.GooglePlayAppsRoute
import one.zerosixteen.stackconnect.core.navigation.LinkTarget
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.RepositoriesRoute
import one.zerosixteen.stackconnect.core.navigation.Route
import org.koin.compose.KoinIsolatedContext
import java.util.Locale
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/** Where the accounts lead. */
@OptIn(ExperimentalTestApi::class)
internal class AccountsNavigationTest {
    private class Opened : Navigator {
        val routes = mutableListOf<Route>()
        var roots = 0

        override fun open(route: Route) {
            routes += route
        }

        override fun back() = Unit

        override fun backToRoot() {
            roots++
        }

        override fun open(target: LinkTarget) = Unit
    }

    private val navigator = Opened()

    @BeforeTest
    fun speakEnglish() = Locale.setDefault(Locale.US)

    private fun screen(
        size: Size,
        prepare: suspend AccountsFixture.() -> Unit,
        content: @Composable () -> Unit,
        block: SkikoComposeUiTest.(AccountsFixture) -> Unit,
    ) = AccountsFixture(TestScope()).use { fixture ->
        runBlocking { fixture.prepare() }
        runSkikoComposeUiTest(size) {
            val owner = object : ViewModelStoreOwner {
                override val viewModelStore = ViewModelStore()
            }
            setContent {
                KoinIsolatedContext(fixture.application) {
                    CompositionLocalProvider(LocalViewModelStoreOwner provides owner, LocalAnalyticsTracker provides fixture.analytics) {
                        StackTheme { content() }
                    }
                }
            }
            waitForIdle()
            block(fixture)
            owner.viewModelStore.clear()
        }
    }

    private suspend fun AccountsFixture.oneOfEach() {
        listOf(ProviderType.APPLE, ProviderType.GOOGLE_PLAY, ProviderType.FIREBASE, ProviderType.GITHUB).forEach { add(it.name, it) }
    }

    @Test
    fun anAccountOpensWhatItHasOnEveryWidth() {
        val content = listOf(
            AppStoreAppsRoute("APPLE"),
            GooglePlayAppsRoute("GOOGLE_PLAY"),
            FirebaseProjectsRoute("FIREBASE"),
            RepositoriesRoute("GITHUB"),
        )
        listOf(Size(420f, 1600f), Size(1280f, 1600f)).forEach { size ->
            navigator.routes.clear()
            screen(size, { oneOfEach() }, { AccountsRoot(null, navigator) }) { fixture ->
                listOf("APPLE", "GOOGLE_PLAY", "FIREBASE", "GITHUB").forEach { onNodeWithText("Account $it").performClick() }
                waitForIdle()
                assertEquals<List<Route>>(content, navigator.routes)
                val tap = AnalyticsEvent.buttonTap(AnalyticsButton.ACCOUNT, AnalyticsScreen.ACCOUNTS_LIST)
                assertEquals(List(4) { tap }, fixture.analytics.events.filter { it == tap }, fixture.analytics.events.toString())
            }
        }
    }

    @Test
    fun aSharedAccountThatEndedStaysClosed() = screen(
        Size(420f, 1600f),
        { add("shared", ProviderType.APPLE) { it.copy(expirationDate = clock.now() - 1.minutes) } },
        { AccountsRoot(null, navigator) },
    ) {
        onNodeWithText("Account shared").performClick()
        waitForIdle()
        onNodeWithText("Re-import File", ignoreCase = true).performClick()
        waitForIdle()
        assertEquals<List<Route>>(listOf(ConnectAccountRoute.reconnect("shared", ConnectSource.ACCOUNTS_LIST)), navigator.routes)
    }

    /** The screen below shows the content of the account: it has to go too. */
    @Test
    fun aDeletedAccountLeavesNoScreenBehind() = screen(
        Size(420f, 1600f),
        { add("gone", ProviderType.GITHUB) },
        { AccountDetail("gone", navigator) },
    ) { fixture ->
        onNodeWithText("Delete account").performScrollTo().assertExists()
        assertEquals(0, navigator.roots)
        runBlocking { fixture.database.accountDao().delete("gone") }
        waitForIdle()
        assertTrue(navigator.roots > 0)
        onAllNodes(hasText("Account gone")).fetchSemanticsNodes().let { assertTrue(it.isEmpty()) }
    }
}
