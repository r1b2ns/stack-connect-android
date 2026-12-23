package one.zerosixteen.stackconnect.feature.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import one.zerosixteen.stackconnect.core.designsystem.theme.StackTheme
import one.zerosixteen.stackconnect.feature.onboarding.expiry.AccountExpirySheet
import one.zerosixteen.stackconnect.feature.onboarding.expiry.ExpiringAccount
import one.zerosixteen.stackconnect.feature.onboarding.expiry.ExpiryKind
import one.zerosixteen.stackconnect.feature.onboarding.flow.OnboardingActions
import one.zerosixteen.stackconnect.feature.onboarding.flow.OnboardingFields
import one.zerosixteen.stackconnect.feature.onboarding.flow.OnboardingProfile
import one.zerosixteen.stackconnect.feature.onboarding.flow.OnboardingScreen
import one.zerosixteen.stackconnect.feature.onboarding.flow.OnboardingStep
import one.zerosixteen.stackconnect.feature.onboarding.flow.OnboardingUiState
import one.zerosixteen.stackconnect.feature.onboarding.support.SupportKind
import one.zerosixteen.stackconnect.feature.onboarding.support.SupportRequest
import one.zerosixteen.stackconnect.feature.onboarding.support.SupportSheet
import java.util.Locale
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

/** The steps and the sheets draw their states and answer to taps. */
@OptIn(ExperimentalTestApi::class)
class ScreensTest {
    private val phone = Size(412f, 915f)
    private val wide = Size(1200f, 800f)

    @BeforeTest
    fun speakEnglish() = Locale.setDefault(Locale.US)

    private fun screen(size: Size, fontScale: Float, content: @Composable () -> Unit, block: SkikoComposeUiTest.() -> Unit) =
        runSkikoComposeUiTest(size, Density(1f, fontScale)) {
            setContent { StackTheme { content() } }
            block()
        }

    /** On a phone, with the largest text and on a wide window. */
    private fun everywhere(vararg shows: String, content: @Composable () -> Unit) =
        listOf(phone to 1f, phone to 2f, wide to 1f).forEach { (size, fontScale) ->
            screen(size, fontScale, content) {
                shows.forEach { text ->
                    waitUntil(timeoutMillis = TIMEOUT) { onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty() }
                }
            }
        }

    private fun step(step: OnboardingStep) = OnboardingUiState(step, isLoaded = true, offersRestore = true)

    @Test
    fun theSteps() {
        val steps = mapOf(
            OnboardingStep.Welcome(1) to "restore from a backup",
            OnboardingStep.Profile to "What do you do?",
            OnboardingStep.Projects to "Group everything by product",
            OnboardingStep.Name to "Name your project",
        )
        steps.forEach { (step, text) ->
            everywhere(text) { OnboardingScreen(step(step), OnboardingFields(), OnboardingActions()) }
        }
    }

    @Test
    fun aRoleIsChosen() {
        val chosen = mutableListOf<OnboardingProfile>()
        screen(phone, 1f, {
            OnboardingScreen(step(OnboardingStep.Profile), OnboardingFields(), OnboardingActions(onProfile = chosen::add))
        }) { onNodeWithText("Manager").performScrollTo().performClick() }
        assertEquals(listOf(OnboardingProfile.MANAGER), chosen)
    }

    @Test
    fun theSheetOfAnExpiredAccountEndsWithItsFile() {
        val account = ExpiringAccount("a1", "Northwind Labs", ExpiryKind.EXPIRED, Instant.parse("2026-01-15T12:00:00Z"))
        everywhere("Northwind Labs") { AccountExpirySheet(account, onContinue = {}, onReimport = {}, onNotNow = {}) }
        val taps = mutableListOf<String>()
        screen(phone, 1f, {
            AccountExpirySheet(account, { taps += "continue" }, { taps += "reimport" }, { taps += "not now" })
        }) {
            onNodeWithText("Continue").performClick()
            waitForIdle()
            onNodeWithText("Not now").performClick()
        }
        assertEquals(listOf("continue", "not now"), taps)
    }

    @Test
    fun everySupportSheetHasTwoSteps() = SupportKind.entries.forEach { kind ->
        val taps = mutableListOf<String>()
        val request = SupportRequest(kind, 1, 1, 5)
        everywhere("Continue") { SupportSheet(request, emptyList(), {}, {}, {}) }
        screen(phone, 1f, {
            SupportSheet(request, emptyList(), { taps += "continue" }, { taps += "primary" }, { taps += "not now" })
        }) {
            onNodeWithText("Continue").performClick()
            waitForIdle()
            onNodeWithText("Not now").performClick()
        }
        assertEquals(listOf("continue", "not now"), taps)
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
