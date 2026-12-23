package one.zerosixteen.stackconnect.feature.accounts

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.designsystem.component.GuideBlock
import one.zerosixteen.stackconnect.core.designsystem.component.GuideStep
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.StackTheme
import one.zerosixteen.stackconnect.core.fakedata.FakeAppleSignIn
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.navigation.ConnectAccountRoute
import one.zerosixteen.stackconnect.core.navigation.ConnectSource
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.failed_to_read_file
import one.zerosixteen.stackconnect.feature.accounts.guide.ConnectionGuideContent
import one.zerosixteen.stackconnect.feature.accounts.guide.GuideSubject
import one.zerosixteen.stackconnect.feature.accounts.guide.guidePages
import one.zerosixteen.stackconnect.feature.accounts.list.AccountGroup
import one.zerosixteen.stackconnect.feature.accounts.wizard.AppleIdConnector
import one.zerosixteen.stackconnect.feature.accounts.wizard.DoneStep
import one.zerosixteen.stackconnect.feature.accounts.wizard.ItemsStep
import one.zerosixteen.stackconnect.feature.accounts.wizard.PasswordUsage
import one.zerosixteen.stackconnect.feature.accounts.wizard.StepForm
import one.zerosixteen.stackconnect.feature.accounts.wizard.WizardDone
import one.zerosixteen.stackconnect.feature.accounts.wizard.WizardField
import one.zerosixteen.stackconnect.feature.accounts.wizard.WizardItem
import one.zerosixteen.stackconnect.feature.accounts.wizard.WizardKind
import one.zerosixteen.stackconnect.feature.accounts.wizard.WizardMethod
import one.zerosixteen.stackconnect.feature.accounts.wizard.WizardProblem
import one.zerosixteen.stackconnect.feature.accounts.wizard.WizardScreen
import one.zerosixteen.stackconnect.feature.accounts.wizard.WizardState
import one.zerosixteen.stackconnect.feature.accounts.wizard.WizardStep
import one.zerosixteen.stackconnect.feature.accounts.wizard.shareText
import java.util.Locale
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/** Every form and guide is laid out: a scrolling part inside another one only fails there. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
internal class WizardScreensTest {
    @BeforeTest
    fun speakEnglish() = Locale.setDefault(Locale.US)

    private fun form(kind: WizardKind, method: WizardMethod, submit: String = "Continue") = AccountsFixture(TestScope()).use { fixture ->
        fixture.flags[FeatureFlag.APPLE_ID_SIGN_IN] = true
        fixture.flags[FeatureFlag.GOOGLE_SIGN_IN] = true
        fixture.flags[FeatureFlag.ACCOUNT_CONNECTION_GUIDE] = false
        fixture.google.isConfigured = true
        val wizard = fixture.wizard(ConnectAccountRoute.choose(ConnectSource.ACCOUNTS_LIST))
        runSkikoComposeUiTest(size = Size(420f, 900f)) {
            setContent { StackTheme { WizardScreen(wizard, onClose = {}) } }
            waitForIdle()
            wizard.choose(kind)
            wizard.choose(method)
            waitForIdle()
            onNodeWithText(submit).performClick()
            waitForIdle()
        }
    }

    @Test
    fun theKeysOfAppStoreConnect() {
        form(WizardKind.APP_STORE_CONNECT, WizardMethod.TEAM_KEY)
        form(WizardKind.APP_STORE_CONNECT, WizardMethod.INDIVIDUAL_KEY)
    }

    @Test
    fun theEmailAndPassword() = form(WizardKind.APP_STORE_CONNECT, WizardMethod.APPLE_ID)

    @Test
    fun afterAWrongCodeTheNextOneCanBeTypedAtOnce() {
        val scope = TestScope()
        AccountsFixture(scope).use { theCodeStep(it) { scope.advanceTimeBy(10.seconds) } }
    }

    /** By hand and for a limited time: with a cursor or an indicator on it the screen never gets idle. */
    private fun theCodeStep(fixture: AccountsFixture, advance: () -> Unit) {
        fixture.flags[FeatureFlag.APPLE_ID_SIGN_IN] = true
        fixture.flags[FeatureFlag.ACCOUNT_CONNECTION_GUIDE] = false
        val wizard = fixture.wizard(ConnectAccountRoute.provider(ProviderType.APPLE, ConnectSource.NOW))
        wizard.choose(WizardMethod.APPLE_ID)
        val appleId = wizard.connector as AppleIdConnector
        appleId.email.setTextAndPlaceCursorAtEnd("dana@example.com")
        appleId.password.setTextAndPlaceCursorAtEnd("any password")
        wizard.next()
        advance()
        assertEquals(WizardStep.CODE, wizard.state.value.step)
        runSkikoComposeUiTest(size = Size(420f, 900f), testTimeout = 30.seconds) {
            mainClock.autoAdvance = false
            setContent { StackTheme { WizardScreen(wizard, onClose = {}) } }
            mainClock.advanceTimeBy(FRAMES)
            onNodeWithContentDescription("Verification code").assertIsFocused()
            appleId.code.setTextAndPlaceCursorAtEnd(FakeAppleSignIn.INVALID_CODE)
            wizard.next()
            mainClock.advanceTimeBy(FRAMES)
            advance()
            mainClock.advanceTimeBy(FRAMES)
            assertEquals(
                WizardField.CODE,
                wizard.state.value.problem
                    ?.field,
            )
            onNodeWithContentDescription("Verification code").assertIsFocused()
        }
    }

    @Test
    fun teamsThatAreHereAlreadyAreExplained() = runSkikoComposeUiTest(size = Size(420f, 900f)) {
        val teams = listOf(WizardItem("1", "Jordan Avery", null, isAlreadyAdded = true), WizardItem("2", "Lighthouse Labs", null))
        setContent {
            StackTheme {
                ItemsStep(
                    WizardState(kind = WizardKind.APP_STORE_CONNECT, method = WizardMethod.APPLE_ID, items = teams),
                    showsRenewal = true,
                    onToggle = {},
                    onToggleAll = {},
                    PaddingValues(),
                )
            }
        }
        waitForIdle()
        onNodeWithText("Saving also renews their sign-in.", substring = true).assertIsDisplayed()
    }

    @Test
    fun theImportHelpCanBeSentToTheOtherDevice() {
        val blocks = listOf(
            GuideBlock("There", StackIcons.UploadFile, listOf(GuideStep("Open the app"), GuideStep("Export", "Not with Google"))),
            GuideBlock("Here", StackIcons.Download, listOf(GuideStep("Import"))),
        )
        assertEquals("How\n\nThere\n\n1. Open the app\n2. Export — Not with Google\n\nHere\n\n1. Import", shareText("How", blocks))
    }

    @Test
    fun inTheOnboardingTheEndContinuesTheSetup() = runSkikoComposeUiTest(size = Size(420f, 900f)) {
        val done = WizardDone(listOf("Tide Tables"), AccountGroup.CODE, isOnboarding = true)
        setContent { StackTheme { DoneStep(done, onClose = {}, onAddAnother = {}, PaddingValues()) } }
        waitForIdle()
        onNodeWithText("It's ready to use. Tap OK to continue the setup.").assertIsDisplayed()
        onNodeWithText("OK").assertIsDisplayed()
        onNodeWithText("Add another account").assertDoesNotExist()
    }

    @Test
    fun aProblemBelowLongInstructionsIsShown() = runSkikoComposeUiTest(size = Size(420f, 900f)) {
        val problem = WizardProblem(UiText.of(Res.string.failed_to_read_file), AnalyticsErrorCategory.UNKNOWN)
        setContent {
            StackTheme { StepForm(WizardState(problem = problem), PaddingValues(bottom = 200.dp)) { Spacer(Modifier.height(3_000.dp)) } }
        }
        waitForIdle()
        onNodeWithText("Failed to read file.").assertIsDisplayed()
        // The last 200 dp are for the button.
        val bottom = onNodeWithText("Failed to read file.").getBoundsInRoot().bottom
        assertTrue(bottom <= 700.dp, "It ends at $bottom")
    }

    @Test
    fun theServicesOfGoogle() {
        form(WizardKind.GOOGLE_PLAY, WizardMethod.SERVICE_ACCOUNT)
        form(WizardKind.FIREBASE, WizardMethod.SERVICE_ACCOUNT)
        form(WizardKind.FIREBASE, WizardMethod.GOOGLE, submit = "Continue with Google")
    }

    @Test
    fun showingATokenIsCounted() = AccountsFixture(TestScope()).use { fixture ->
        val wizard = fixture.wizard(ConnectAccountRoute.provider(ProviderType.GITHUB, ConnectSource.CODE))
        wizard.choose(WizardMethod.ACCESS_TOKEN)
        runSkikoComposeUiTest(size = Size(420f, 900f)) {
            setContent { StackTheme { WizardScreen(wizard, onClose = {}) } }
            waitForIdle()
            onNodeWithContentDescription("Show").performScrollTo().performClick()
            waitForIdle()
        }
        val screen = AnalyticsScreen.ACCOUNT_WIZARD_CREDENTIALS
        assertTrue(AnalyticsEvent.buttonTap(AnalyticsButton.REVEAL_TOKEN, screen) in fixture.analytics.events)
    }

    @Test
    fun theTokensOfTheCodeHosts() =
        listOf(WizardKind.GITHUB, WizardKind.GITLAB, WizardKind.AZURE_DEV_OPS).forEach { form(it, WizardMethod.ACCESS_TOKEN) }

    @Test
    fun theExportedFile() = form(WizardKind.IMPORT, WizardMethod.EXPORT_FILE)

    @Test
    fun theGuideAndThePasswordNote() = WizardKind.entries.mapNotNull { it.provider }.forEach { provider ->
        runSkikoComposeUiTest(size = Size(420f, 700f)) {
            val pages = guidePages(GuideSubject(provider, listOf(WizardMethod.APPLE_ID)), showsAudit = true)
            setContent { StackTheme { ConnectionGuideContent(pages, isFirst = true, {}, {}, {}) } }
            waitForIdle()
            onNodeWithText("Next").performClick()
            waitForIdle()
        }
        runSkikoComposeUiTest(size = Size(420f, 700f)) {
            setContent { StackTheme { PasswordUsage(onDismiss = {}) } }
            waitForIdle()
            onNodeWithText("Privacy policy").performScrollTo()
        }
    }

    private companion object {
        const val FRAMES = 1_000L
    }
}
