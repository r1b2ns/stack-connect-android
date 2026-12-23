package one.zerosixteen.stackconnect.feature.accounts

import io.github.r1b2ns.stackcore.AppleTeam
import one.zerosixteen.stackconnect.core.flags.AccountPolicies
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.model.AccountAuthMethod
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountOrigin
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.feature.accounts.wizard.AppleIdConnector
import one.zerosixteen.stackconnect.feature.accounts.wizard.Tutorials
import one.zerosixteen.stackconnect.feature.accounts.wizard.WizardKind
import one.zerosixteen.stackconnect.feature.accounts.wizard.WizardMethod
import one.zerosixteen.stackconnect.feature.accounts.wizard.WizardOffer
import one.zerosixteen.stackconnect.feature.accounts.wizard.WizardPlan
import one.zerosixteen.stackconnect.feature.accounts.wizard.WizardStep
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

internal class WizardPlanTest {
    private val flags = SwitchedFlags()
    private val offer get() = WizardOffer(AccountPolicies(flags.changes.value, hasGoogleOAuthClient = true))

    @Test
    fun theStepsFollowTheWayToConnect() {
        fun steps(method: WizardMethod?, choosesKind: Boolean = true, methods: Int = 2) =
            WizardPlan.steps(choosesKind, WizardMethod.entries.take(methods), method, isReconnect = false)
        assertEquals(
            listOf(WizardStep.KIND, WizardStep.METHOD, WizardStep.CREDENTIALS, WizardStep.REVIEW),
            steps(WizardMethod.TEAM_KEY),
        )
        assertEquals(
            listOf(WizardStep.METHOD, WizardStep.CREDENTIALS, WizardStep.CODE, WizardStep.ITEMS, WizardStep.REVIEW),
            steps(WizardMethod.APPLE_ID, choosesKind = false),
        )
        assertEquals(
            listOf(WizardStep.CREDENTIALS, WizardStep.ITEMS, WizardStep.REVIEW),
            steps(WizardMethod.ACCESS_TOKEN, choosesKind = false, methods = 1),
        )
    }

    @Test
    fun aRepairOnlyAsksForTheCredentials() {
        fun steps(method: WizardMethod) = WizardPlan.steps(choosesKind = false, listOf(method), method, isReconnect = true)
        assertEquals(listOf(WizardStep.CREDENTIALS), steps(WizardMethod.ACCESS_TOKEN))
        assertEquals(listOf(WizardStep.CREDENTIALS, WizardStep.CODE), steps(WizardMethod.APPLE_ID))
    }

    @Test
    fun theFlagsDecideWhatIsOffered() {
        flags[FeatureFlag.GOOGLE_PLAY_ACCOUNTS] = false
        flags[FeatureFlag.APPLE_ID_SIGN_IN] = false
        assertFalse(WizardKind.GOOGLE_PLAY in offer.kinds())
        assertFalse(WizardMethod.APPLE_ID in offer.methods(WizardKind.APP_STORE_CONNECT))
        flags[FeatureFlag.GOOGLE_PLAY_ACCOUNTS] = true
        flags[FeatureFlag.APPLE_ID_SIGN_IN] = true
        assertTrue(WizardKind.GOOGLE_PLAY in offer.kinds())
        assertTrue(WizardMethod.APPLE_ID in offer.methods(WizardKind.APP_STORE_CONNECT))
        assertFalse(WizardMethod.APPLE_ID in offer.methods(WizardKind.APP_STORE_CONNECT, onlyKeys = true))
    }

    @Test
    fun anImportedAccountIsRepairedWithAFileWhateverItsLogin() {
        val account = AccountModel("a", "A", ProviderType.GITHUB, Instant.DISTANT_PAST, authMethod = AccountAuthMethod.ACCESS_TOKEN)
        assertEquals(WizardMethod.ACCESS_TOKEN, WizardPlan.reconnection(account))
        assertEquals(WizardMethod.EXPORT_FILE, WizardPlan.reconnection(account.copy(origin = AccountOrigin.IMPORTED)))
        assertNull(WizardPlan.reconnection(account.copy(authMethod = AccountAuthMethod.KEY_FILE)))
    }

    @Test
    fun theTokenPageIsOfTheHostThatWasTyped() {
        assertTrue(
            Tutorials.tokenPage(CodeHostKind.GITLAB, "https://git.example.com/").startsWith("https://git.example.com/-/user_settings"),
        )
        assertTrue(Tutorials.tokenPage(CodeHostKind.GITLAB, "http://git.example.com").startsWith("https://gitlab.com/"))
        assertEquals("https://dev.azure.com/northwind/_usersSettings/tokens", Tutorials.tokenPage(CodeHostKind.AZURE_DEV_OPS, "northwind"))
        assertEquals("https://dev.azure.com", Tutorials.tokenPage(CodeHostKind.AZURE_DEV_OPS, ""))
    }

    @Test
    fun aTeamIsFoundByItsNameOrBecauseItIsTheOnlyOneLeft() {
        fun team(id: Int, name: String) = AppleTeam(id.toULong(), name, "$id", emptyList())
        val teams = listOf(team(1, "Lighthouse Labs"), team(2, "Northwind Studio"))
        assertEquals(1uL, AppleIdConnector.matchingTeam(" lighthouse labs ", teams, emptySet())?.providerId)
        assertEquals(2uL, AppleIdConnector.matchingTeam("Renamed", teams, setOf(1L))?.providerId)
        assertNull(AppleIdConnector.matchingTeam("Renamed", teams, emptySet()))
    }
}
