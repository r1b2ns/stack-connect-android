package one.zerosixteen.stackconnect.feature.accounts

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import kotlinx.coroutines.test.TestScope
import one.zerosixteen.stackconnect.core.designsystem.theme.StackTheme
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.navigation.ConnectAccountRoute
import one.zerosixteen.stackconnect.core.navigation.ConnectSource
import one.zerosixteen.stackconnect.feature.accounts.guide.ConnectionGuideContent
import one.zerosixteen.stackconnect.feature.accounts.guide.GuideSubject
import one.zerosixteen.stackconnect.feature.accounts.guide.guidePages
import one.zerosixteen.stackconnect.feature.accounts.wizard.PasswordUsage
import one.zerosixteen.stackconnect.feature.accounts.wizard.WizardKind
import one.zerosixteen.stackconnect.feature.accounts.wizard.WizardMethod
import one.zerosixteen.stackconnect.feature.accounts.wizard.WizardScreen
import java.util.Locale
import kotlin.test.BeforeTest
import kotlin.test.Test

/** Every form and guide is laid out: a scrolling part inside another one only fails there. */
@OptIn(ExperimentalTestApi::class)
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
    fun theServicesOfGoogle() {
        form(WizardKind.GOOGLE_PLAY, WizardMethod.SERVICE_ACCOUNT)
        form(WizardKind.FIREBASE, WizardMethod.SERVICE_ACCOUNT)
        form(WizardKind.FIREBASE, WizardMethod.GOOGLE, submit = "Continue with Google")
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
}
