package one.zerosixteen.stackconnect.feature.push

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.compose.ui.unit.Density
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.designsystem.theme.StackTheme
import one.zerosixteen.stackconnect.core.fakedata.FakeDataMode
import one.zerosixteen.stackconnect.core.fakedata.push.FakePushPlan
import one.zerosixteen.stackconnect.core.navigation.LinkTarget
import one.zerosixteen.stackconnect.core.navigation.LocalNavigator
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.OnboardingPushResult
import one.zerosixteen.stackconnect.core.navigation.PushPlanRoute
import one.zerosixteen.stackconnect.core.navigation.PushSubscriptionPages
import one.zerosixteen.stackconnect.core.navigation.PushSubscriptionRoute
import one.zerosixteen.stackconnect.core.navigation.Route
import one.zerosixteen.stackconnect.core.push.relay.PushRelay
import one.zerosixteen.stackconnect.core.sync.data.ProjectRepository
import one.zerosixteen.stackconnect.feature.push.common.PushTarget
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
        plan: FakePushPlan = FakePushPlan.YEARLY,
        isForSale: Boolean = false,
        content: @Composable (Demo) -> Unit,
        block: SkikoComposeUiTest.() -> Unit,
    ) {
        Dispatchers.setMain(Dispatchers.Unconfined)
        val mode = FakeDataMode(isEnabled = true)
        val demo = Demo(mode, plan, isForSale)
        runBlocking { demo.seed(mode) }
        try {
            runSkikoComposeUiTest(size, Density(1f, fontScale)) {
                val owner = object : ViewModelStoreOwner {
                    override val viewModelStore = ViewModelStore()
                }
                setContent {
                    KoinIsolatedContext(demo.application) {
                        CompositionLocalProvider(LocalViewModelStoreOwner provides owner, LocalNavigator provides navigator) {
                            StackTheme { content(demo) }
                        }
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

    private fun SkikoComposeUiTest.see(text: String) = waitUntilAtLeastOneExists(hasText(text, substring = true), WAIT)

    private fun SkikoComposeUiTest.scrollTo(text: String) {
        waitUntilAtLeastOneExists(hasScrollToNodeAction(), WAIT)
        waitUntil(timeoutMillis = WAIT) {
            runCatching { onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText(text, substring = true)) }.isSuccess
        }
    }

    @Test
    fun theHubShowsThePlanAndTheProviders() = screen(content = { PushSettings(managesSubscription = false, navigator) }) {
        see("Yearly")
        see("Renews on")
        scrollTo("GitHub")
        onNodeWithText("GitHub").performClick()
        assertTrue(ProviderPushRoute("github") in navigator.routes)
        scrollTo("Background checks")
    }

    @Test
    fun theHubFitsTheLargestText() = screen(fontScale = 2f, content = { PushSettings(managesSubscription = false, navigator) }) {
        see("Yearly")
        scrollTo("Azure DevOps")
        scrollTo("Background checks")
    }

    @Test
    fun aWideWindowShowsAProviderBesideTheHub() =
        screen(WIDE, content = { PushSettings(managesSubscription = false, navigator) }) {
            see("Yearly")
            onNodeWithText("App Store Connect").performClick()
            see("Search apps")
            assertTrue(navigator.routes.isEmpty())
            assertEquals(1, onAllNodesWithContentDescription("Back").fetchSemanticsNodes().size, "only the list goes back")
        }

    @Test
    fun aPaymentProblemSaysUntilWhen() =
        screen(plan = FakePushPlan.GRACE, content = { PushSettings(managesSubscription = false, navigator) }) {
            see("Payment issue")
            see("Update your payment method by")
        }

    @Test
    fun withoutASubscriptionThePagesOpenInThePlaceOfTheScreen() =
        screen(plan = FakePushPlan.NONE, content = { GatedProvider(PushTarget("github"), navigator) }) {
            see("StackConnect Push, step 1 of 4")
            // The bar above it says the same.
            onNodeWithContentDescription("StackConnect Push, step 1 of 4").assertExists()
            onNodeWithText("Continue").performClick()
            see("Know the moment it happens")
            onNodeWithText("Continue").performClick()
            see("Your keys never leave your phone")
            onNodeWithText("Continue").performClick()
            see("isn't for sale in this build")
            onNodeWithText("Close").performClick()
            waitUntil(timeoutMillis = WAIT) { navigator.backs == 1 }
        }

    @Test
    fun theLinkToManageOpensTheSettingsWithoutASubscription() =
        screen(plan = FakePushPlan.NONE, content = { PushSettings(managesSubscription = true, navigator) }) {
            see("Restore purchases")
            assertTrue(onAllNodes(hasText("See plans")).fetchSemanticsNodes().isEmpty(), "nothing is for sale")
        }

    @Test
    fun theLinkToSubscribeCountsAsTheSettings() {
        var opened: Demo? = null
        screen(
            plan = FakePushPlan.NONE,
            content = { demo ->
                opened = demo
                PushSubscription(navigator)
            },
        ) {
            see("StackConnect Push, step 1 of 4")
            onNodeWithText("Continue").performClick()
            see("Know the moment it happens")
            val sources = opened
                ?.events
                ?.toList()
                .orEmpty()
                .mapNotNull { it.parameters[AnalyticsParameterKey.SOURCE] }
                .distinct()
            assertEquals(listOf("push_settings".analytics), sources)
        }
    }

    @Test
    fun aPurchaseThatWaitsIsNotCalledNothing() = screen(
        plan = FakePushPlan.NONE,
        isForSale = true,
        content = { demo ->
            demo.store.isPending.value = true
            PushSettings(managesSubscription = true, navigator)
        },
    ) {
        see("Waiting for approval")
        assertTrue(onAllNodes(hasText("No subscription", substring = true)).fetchSemanticsNodes().isEmpty())
        onNodeWithText("See plans").performClick()
        assertTrue(PushSubscriptionRoute in navigator.routes)
    }

    @Test
    fun aPlanThatRenewsCanBeChanged() {
        screen(isForSale = true, content = { PushSettings(managesSubscription = false, navigator) }) {
            see("Renews on")
            onNodeWithText("Change plan").performClick()
            assertTrue(PushPlanRoute in navigator.routes)
        }
        screen(plan = FakePushPlan.CANCELED, isForSale = true, content = { PushSettings(managesSubscription = false, navigator) }) {
            see("Expires")
            assertTrue(onAllNodes(hasText("Change plan")).fetchSemanticsNodes().isEmpty())
        }
    }

    @Test
    fun theOfferOfASupportSheetIsTheSamePages() {
        var result: OnboardingPushResult? = null
        screen(plan = FakePushPlan.NONE, content = { it.koin.get<PushSubscriptionPages>().Content(navigator) { end -> result = end } }) {
            see("step 1 of 4")
            onNodeWithContentDescription("Close").performClick()
            waitUntil(timeoutMillis = WAIT) { result != null }
        }
    }

    @Test
    fun theAppsOfAppStoreConnect() = screen(content = { AccountPush(APP_STORE, itemId = null, navigator) }) {
        see("Search apps")
        scrollTo("App version status")
        scrollTo("Receiving alerts")
        scrollTo("Uses the app's App Store Server Notifications URL")
        scrollTo("Ledger")
    }

    @Test
    fun theAppsFitTheLargestText() = screen(fontScale = 2f, content = { AccountPush(APP_STORE, itemId = null, navigator) }) {
        see("Search apps")
        scrollTo("Ledger")
    }

    @Test
    fun oneAppShowsAlsoItsRevenueAlerts() = screen(content = { AccountPush(APP_STORE, "6479201102", navigator) }) {
        see("Ledger")
        scrollTo("Revenue alerts")
    }

    @Test
    fun googlePlayExplainsWhatPlayConsoleNeeds() = screen(content = { AccountPush(PLAY, itemId = null, navigator) }) {
        scrollTo("Billing problems")
        scrollTo("Test notification received")
        onNodeWithText("Test notification received").performClick()
        see("projects/")
    }

    @Test
    fun theKindsOfACodeHostHaveTheirOwnScreen() = screen(content = { AccountPush(GITHUB, itemId = null, navigator) }) {
        see("Kinds of alerts")
        onNodeWithText("Notifications").performClick()
        assertTrue(CodeKindsRoute("github") in navigator.routes)
        scrollTo("trailhead-ios")
    }

    @Test
    fun aWideWindowShowsTheKindsBesideTheRepositories() = screen(WIDE, content = { AccountPush(GITHUB, itemId = null, navigator) }) {
        see("Review requested")
        see("Search repositories")
    }

    @Test
    fun gitLabHasNoStars() = screen(content = { CodeKinds(PushTarget("gitlab"), navigator) }) {
        see("Review requested")
        assertTrue(onAllNodes(hasText("New stars")).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun aProjectShowsItsProviders() = screen(content = { demo ->
        val project = runBlocking {
            demo.koin
                .get<ProjectRepository>()
                .observe()
                .first()
                .first { it.items.size > 2 }
        }
        ProjectPush(project.id, navigator)
    }) {
        see(" on")
        see("App Store Connect")
    }

    @Test
    fun theEndOfTheSubscriptionAsksAndTheRemovalTellsTheResult() {
        screen(plan = FakePushPlan.LAPSED, content = { demo ->
            runBlocking { val _ = demo.koin.get<PushRelay>().ensureRegistered() }
            PushSettings(managesSubscription = false, navigator)
        }) {
            see("Your StackConnect Push subscription ended")
            onNodeWithText("Remove webhooks").performClick()
            waitUntil(timeoutMillis = WAIT) { WebhookRemovalRoute in navigator.routes }
        }
        screen(content = { Removal(navigator::back) }) {
            see("Webhooks removed")
            onNodeWithText("Done").performClick()
            waitUntil(timeoutMillis = WAIT) { navigator.backs == 1 }
        }
    }

    @Test
    fun thePagesFitTheLargestText() = screen(fontScale = 2f, plan = FakePushPlan.NONE, content = { PushSubscription(navigator) }) {
        see("step 1 of 4")
        waitUntilAtLeastOneExists(hasContentDescription("Example", substring = true), WAIT)
        onNodeWithText("Continue").performClick()
        see("Know the moment it happens")
    }

    private companion object {
        val PHONE = Size(412f, 915f)
        val WIDE = Size(1280f, 900f)
        const val WAIT = 20_000L
    }
}
