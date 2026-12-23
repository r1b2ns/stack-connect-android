package one.zerosixteen.stackconnect.feature.billing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.compose.ui.test.waitUntilDoesNotExist
import androidx.compose.ui.unit.Density
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.designsystem.theme.StackTheme
import one.zerosixteen.stackconnect.core.fakedata.billing.FakeStoreMode
import one.zerosixteen.stackconnect.core.fakedata.billing.FakeStoreTimes
import one.zerosixteen.stackconnect.core.fakedata.push.FakePushPlan
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.navigation.LinkTarget
import one.zerosixteen.stackconnect.core.navigation.LocalNavigator
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.PushPaywallPage
import one.zerosixteen.stackconnect.core.navigation.PushPaywallResult
import one.zerosixteen.stackconnect.core.navigation.PushSubscriptionPages
import one.zerosixteen.stackconnect.core.navigation.Route
import one.zerosixteen.stackconnect.core.navigation.SupportOffer
import one.zerosixteen.stackconnect.core.navigation.SupportOfferKind
import one.zerosixteen.stackconnect.core.navigation.SupportOfferOutcome
import one.zerosixteen.stackconnect.core.navigation.TipJarRoute
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.preferences.get
import one.zerosixteen.stackconnect.core.push.entitlement.PushEntitlements
import one.zerosixteen.stackconnect.core.sync.SyncState
import one.zerosixteen.stackconnect.feature.billing.plan.ChangePlan
import one.zerosixteen.stackconnect.feature.billing.tips.TipCard
import one.zerosixteen.stackconnect.feature.billing.tips.TipCardOptions
import one.zerosixteen.stackconnect.feature.billing.tips.TipJarPage
import org.koin.compose.KoinIsolatedContext
import org.koin.core.Koin
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import java.util.Locale
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** Every state draws: on a phone, with the largest text and on a wide window. */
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
        mode: FakeStoreMode = FakeStoreMode.NORMAL,
        plan: FakePushPlan = FakePushPlan.NONE,
        size: Size = PHONE,
        fontScale: Float = 1f,
        content: @Composable (Koin) -> Unit,
        block: SkikoComposeUiTest.(Demo) -> Unit,
    ) {
        Dispatchers.setMain(Dispatchers.Unconfined)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val demo = Demo(mode, plan, scope, FakeStoreTimes(1.milliseconds, 1.milliseconds, 1.seconds))
        val application = koinApplication {
            modules(
                billingFeatureModule,
                module {
                    single { demo.shop }
                    single { demo.jar }
                    single<PushEntitlements> { demo.entitlements }
                    single<PreferenceStore> { demo.preferences }
                    single<FeatureFlags> { demo.flags }
                    single<AnalyticsTracker> { demo.analytics }
                    single<PushSubscriptionPages> { TestPages() }
                },
            )
        }
        try {
            runSkikoComposeUiTest(size, Density(1f, fontScale)) {
                val owner = object : ViewModelStoreOwner {
                    override val viewModelStore = ViewModelStore()
                }
                setContent {
                    KoinIsolatedContext(application) {
                        CompositionLocalProvider(LocalViewModelStoreOwner provides owner, LocalNavigator provides navigator) {
                            StackTheme { content(application.koin) }
                        }
                    }
                }
                block(demo)
                owner.viewModelStore.clear()
            }
        } finally {
            scope.cancel()
            application.close()
            Dispatchers.resetMain()
        }
    }

    private fun SkikoComposeUiTest.see(text: String) = waitUntilAtLeastOneExists(hasText(text, substring = true), WAIT)

    private fun SkikoComposeUiTest.tap(text: String) {
        see(text)
        onNodeWithText(text).performClick()
    }

    private var result: PushPaywallResult? = null

    @Composable
    private fun Paywall(koin: Koin) = koin.get<PushPaywallPage>().Content("settings") { result = it }

    @Test
    fun thePaywallShowsPricesTermsAndTheTrial() = screen(content = { Paywall(it) }) {
        see("$9.99/year")
        see("Save 15%")
        see("14 days free, then $0.99/month")
        see("$9.99 per year after a 14-day free trial")
        see("works only on Android")
        onNodeWithText("Monthly").performClick()
        see("$0.99 per month after a 14-day free trial")
        tap("Start 14-day free trial")
        waitUntil(timeoutMillis = WAIT) { result == PushPaywallResult.SUBSCRIBED }
    }

    @Test
    fun withoutATrialNothingPromisesOne() = screen(FakeStoreMode.NO_TRIAL, content = { Paywall(it) }) {
        see("Subscribe")
        assertTrue(onAllNodes(hasText("free trial", substring = true)).fetchSemanticsNodes().isEmpty())
        assertTrue(onAllNodes(hasText("days free", substring = true)).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun thePaywallFitsTheLargestText() = screen(fontScale = 2f, content = { Paywall(it) }) {
        see("$9.99/year")
        onNodeWithText("Privacy policy").performScrollTo().assertIsDisplayed()
        onNodeWithText("Start 14-day free trial").assertIsDisplayed()
        onNodeWithText("Not now").assertIsDisplayed().performClick()
        waitUntil(timeoutMillis = WAIT) { result == PushPaywallResult.DECLINED }
    }

    @Test
    fun withoutProductsThePaywallSaysSo() = screen(FakeStoreMode.NOT_FOR_SALE, content = { Paywall(it) }) {
        see("Plans not available")
        see("for sale on Google Play right now")
        onNodeWithText("Not now").assertIsDisplayed()
    }

    @Test
    fun aPurchaseOnItsWayIsSaid() {
        screen(FakeStoreMode.PENDING, content = { Paywall(it) }) {
            tap("Start 14-day free trial")
            see("Waiting for approval")
        }
        screen(FakeStoreMode.SERVICE_AWAY, content = { Paywall(it) }) {
            tap("Start 14-day free trial")
            see("Your purchase went through")
            onNodeWithText("Later").assertIsDisplayed()
        }
    }

    @Test
    fun aPaymentProblemLeadsToGooglePlay() = screen(plan = FakePushPlan.ON_HOLD, content = { Paywall(it) }) {
        see("Update your payment method")
        onNodeWithText("Manage subscription").assertIsDisplayed()
    }

    @Test
    fun thePlanChanges() = screen(plan = FakePushPlan.MONTHLY, fontScale = 2f, content = { ChangePlan(navigator) }) {
        see("You pay $9.99 now for a year")
        onAllNodes(hasText("Change plan") and hasClickAction()).onFirst().performClick()
        see("Your plan is now yearly")
        tap("Done")
        assertEquals(1, navigator.backs)
    }

    @Test
    fun aCanceledPlanIsManagedInGooglePlay() =
        screen(plan = FakePushPlan.CANCELED, size = WIDE, content = { ChangePlan(navigator) }) {
            see("Google Play lists an active subscription")
            onNodeWithText("Manage subscription").assertIsDisplayed()
        }

    @Composable
    private fun Tips() = TipJarPage(source = null, isCover = false) { navigator.back() }

    @Test
    fun aTipIsGivenAndThankedFor() = screen(content = { Tips() }) {
        see("Coffee")
        onNodeWithContentDescription("Send Coffee, $0.99").performClick()
        see("Thank you!")
        tap("Done")
        waitUntilDoesNotExist(hasText("Thank you!"), WAIT)
    }

    @Test
    fun theTipJarFitsTheLargestTextAndAWideWindow() {
        screen(fontScale = 2f, content = { Tips() }) {
            see("Coffee")
            onNodeWithContentDescription("Send Lunch, $9.99").performScrollTo().assertIsDisplayed()
        }
        screen(size = WIDE, content = { Tips() }) { see("Lunch") }
    }

    @Test
    fun aTipThatFailsOrIsNotOnSale() {
        screen(FakeStoreMode.ERROR, content = { Tips() }) {
            see("Coffee")
            onNodeWithContentDescription("Send Coffee, $0.99").performClick()
            see("Purchase failed")
        }
        screen(FakeStoreMode.NOT_FOR_SALE, content = { Tips() }) { see("Tips not available") }
        screen(FakeStoreMode.OFFLINE, content = { Tips() }) { see("Tips unavailable") }
    }

    private var outcome: SupportOfferOutcome? = null

    @Composable
    private fun Offer(koin: Koin, kind: SupportOfferKind) =
        koin.getAll<SupportOffer>().first { it.kind == kind }.Content { outcome = it }

    @Test
    fun theTipJarOverTheSupportSheetTellsHowItEnded() {
        screen(content = { Offer(it, SupportOfferKind.TIP_JAR) }) {
            see("Coffee")
            onNodeWithContentDescription("Close").performClick()
            assertEquals(SupportOfferOutcome.NO_TIP, outcome)
        }
        screen(content = { Offer(it, SupportOfferKind.TIP_JAR) }) {
            see("Coffee")
            onNodeWithContentDescription("Send Coffee, $0.99").performClick()
            tap("Done")
            waitUntilDoesNotExist(hasText("Thank you!"), WAIT)
            onNodeWithContentDescription("Close").performClick()
            assertEquals(SupportOfferOutcome.TIPPED, outcome)
        }
    }

    @Test
    fun thePlansOverTheSupportSheetAreThePagesOfPush() = screen(content = { Offer(it, SupportOfferKind.PUSH_PLAN) }) {
        tap("Pages")
        assertEquals(SupportOfferOutcome.DECLINED, outcome)
    }

    @Test
    fun theTipCardOpensTheTipJar() {
        screen(content = { koin ->
            val sync = remember { MutableStateFlow(SyncState()) }
            val shown = remember {
                TipCard(koin.get(), sync, koin.get<PushEntitlements>().state, koin.get(), koin.get(), koin.get(), TipCardOptions(true))
            }
            shown.Content(navigator, Modifier)
        }) {
            tap("Support")
            assertEquals(listOf<Route>(TipJarRoute), navigator.routes)
            onNodeWithContentDescription("Dismiss").performClick()
        }
    }

    private companion object {
        val PHONE = Size(412f, 915f)
        val WIDE = Size(1200f, 800f)
        const val WAIT = 10_000L
    }
}
