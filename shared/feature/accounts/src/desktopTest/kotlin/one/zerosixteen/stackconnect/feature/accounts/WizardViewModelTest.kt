package one.zerosixteen.stackconnect.feature.accounts

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.key
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.lifecycle.SavedStateHandle
import io.github.r1b2ns.stackcore.AppleCodeMethod
import io.github.r1b2ns.stackcore.AppleIdSignInInterface
import io.github.r1b2ns.stackcore.AppleSignInStep
import io.ktor.client.call.save
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.backup.ExportedFile
import one.zerosixteen.stackconnect.core.backup.transfer.AccountExportRequest
import one.zerosixteen.stackconnect.core.backup.transfer.AccountExporter
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.fakedata.FAKE_APPLE_ID
import one.zerosixteen.stackconnect.core.fakedata.FakeAccountIds
import one.zerosixteen.stackconnect.core.fakedata.FakeAppleSignIn
import one.zerosixteen.stackconnect.core.fakedata.FakeDataMode
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.model.AccountAuthMethod
import one.zerosixteen.stackconnect.core.model.AccountOrigin
import one.zerosixteen.stackconnect.core.model.AccountRole
import one.zerosixteen.stackconnect.core.model.AccountRules
import one.zerosixteen.stackconnect.core.model.AppleCredentials
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.codeHost
import one.zerosixteen.stackconnect.core.model.full
import one.zerosixteen.stackconnect.core.model.kind
import one.zerosixteen.stackconnect.core.navigation.AccountFileInbox
import one.zerosixteen.stackconnect.core.navigation.ConnectAccountRoute
import one.zerosixteen.stackconnect.core.navigation.ConnectSource
import one.zerosixteen.stackconnect.core.networkaudit.AuditEventKind
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.get
import one.zerosixteen.stackconnect.core.providers.appstore.ApplePasswordStore
import one.zerosixteen.stackconnect.core.providers.appstore.AppleSignInFactory
import one.zerosixteen.stackconnect.core.providers.category
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.code_write_reconnect_other_owner
import one.zerosixteen.stackconnect.core.resources.failed_to_read_file
import one.zerosixteen.stackconnect.core.resources.the_address_must_start_with_https_like
import one.zerosixteen.stackconnect.core.secrets.SecretRead
import one.zerosixteen.stackconnect.core.sync.data.credentials
import one.zerosixteen.stackconnect.core.sync.deletion.AccountDeleter
import one.zerosixteen.stackconnect.feature.accounts.wizard.AppStoreKeyConnector
import one.zerosixteen.stackconnect.feature.accounts.wizard.AppleIdConnector
import one.zerosixteen.stackconnect.feature.accounts.wizard.FileConnector
import one.zerosixteen.stackconnect.feature.accounts.wizard.TokenConnector
import one.zerosixteen.stackconnect.feature.accounts.wizard.WizardField
import one.zerosixteen.stackconnect.feature.accounts.wizard.WizardKind
import one.zerosixteen.stackconnect.feature.accounts.wizard.WizardMethod
import one.zerosixteen.stackconnect.feature.accounts.wizard.WizardStep
import one.zerosixteen.stackconnect.feature.accounts.wizard.WizardViewModel
import one.zerosixteen.stackconnect.feature.accounts.wizard.problem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
internal class WizardViewModelTest {
    private val WizardViewModel.now get() = state.value
    private val choose = ConnectAccountRoute.choose(ConnectSource.ACCOUNTS_LIST)

    private fun WizardViewModel.typeKey(name: String? = null) {
        val key = connector as AppStoreKeyConnector
        key.issuerId.setTextAndPlaceCursorAtEnd(TestKeys.ISSUER_ID)
        key.keyId.setTextAndPlaceCursorAtEnd(TestKeys.KEY_ID)
        key.privateKey.setTextAndPlaceCursorAtEnd(TestKeys.appStore)
        next()
        name?.let(this.name::setTextAndPlaceCursorAtEnd)
    }

    @Test
    fun aTeamKeyIsCheckedAndSaved() = accountsTest { fixture ->
        val wizard = fixture.wizard(choose)
        wizard.choose(WizardKind.APP_STORE_CONNECT)
        assertEquals(WizardStep.METHOD, wizard.now.step)
        wizard.choose(WizardMethod.TEAM_KEY)
        wizard.next()
        assertEquals(WizardField.ISSUER_ID, wizard.now.problem?.field)
        wizard.typeKey()
        assertEquals(WizardStep.REVIEW, wizard.now.step)
        wizard.next()
        assertEquals(WizardField.NAME, wizard.now.problem?.field)

        wizard.name.setTextAndPlaceCursorAtEnd("Lighthouse Labs")
        wizard.setRole(AccountRole.DEVELOPER)
        wizard.next()

        assertEquals(WizardStep.DONE, wizard.now.step)
        val account = fixture.accounts.all().single()
        assertEquals("Lighthouse Labs" to AccountRole.DEVELOPER, account.name to account.role)
        val stored = assertIs<SecretRead.Found<AppleCredentials>>(fixture.accounts.credentials<AppleCredentials>(account.id)).value
        assertEquals(TestKeys.ISSUER_ID to TestKeys.KEY_ID, stored.issuerId to stored.privateKeyId)
    }

    @Test
    fun theSameKeyUnderTheSameNameIsRefused() = accountsTest { fixture ->
        repeat(2) {
            val wizard = fixture.wizard(choose)
            wizard.choose(WizardKind.APP_STORE_CONNECT)
            wizard.choose(WizardMethod.TEAM_KEY)
            wizard.typeKey("Same")
            wizard.next()
            if (it == 1) assertEquals(AnalyticsErrorCategory.DUPLICATE, wizard.now.problem?.category)
        }
        assertEquals(1, fixture.accounts.all().size)
    }

    @Test
    fun anIndividualKeyHasNoIssuer() = accountsTest { fixture ->
        val wizard = fixture.wizard(ConnectAccountRoute.appStoreKey(ConnectSource.APP_DETAIL))
        assertEquals(WizardMethod.TEAM_KEY, wizard.now.method)
        wizard.back()
        wizard.choose(WizardMethod.INDIVIDUAL_KEY)
        wizard.typeKey("Mine")
        wizard.next()
        val account = fixture.accounts.all().single()
        val stored = assertIs<SecretRead.Found<AppleCredentials>>(fixture.accounts.credentials<AppleCredentials>(account.id)).value
        assertEquals("", stored.issuerId)
    }

    @Test
    fun theEmailAndPasswordShowOnlyWithTheirFlag() = accountsTest { fixture ->
        val wizard = fixture.wizard(choose)
        wizard.choose(WizardKind.APP_STORE_CONNECT)
        assertEquals(listOf(WizardMethod.TEAM_KEY, WizardMethod.INDIVIDUAL_KEY), wizard.now.methods)
        wizard.choose(WizardMethod.TEAM_KEY)
        assertFalse(wizard.now.canSwitchToAppleId)
        wizard.back()

        fixture.flags[FeatureFlag.APPLE_ID_SIGN_IN] = true

        assertEquals(WizardMethod.APPLE_ID, wizard.now.methods.first())
        wizard.choose(WizardMethod.TEAM_KEY)
        assertTrue(wizard.now.canSwitchToAppleId)
    }

    @Test
    fun aKeyThatIsNotAtHandLeadsToTheEmailOnce() = accountsTest { fixture ->
        fixture.flags[FeatureFlag.APPLE_ID_SIGN_IN] = true
        val wizard = fixture.wizard(ConnectAccountRoute.provider(ProviderType.APPLE, ConnectSource.NOW))
        wizard.choose(WizardMethod.TEAM_KEY)
        wizard.cancel()
        assertTrue(wizard.now.asksRescue)
        wizard.acceptRescue()
        assertEquals(WizardMethod.APPLE_ID, wizard.now.method)
        wizard.choose(WizardMethod.TEAM_KEY)
        wizard.cancel()
        assertFalse(wizard.now.asksRescue)
        wizard.closed.first()
    }

    @Test
    fun anAppleIdAddsAnAccountForEachTeam() = accountsTest { fixture ->
        fixture.flags[FeatureFlag.APPLE_ID_SIGN_IN] = true
        val wizard = fixture.wizard(ConnectAccountRoute.provider(ProviderType.APPLE, ConnectSource.NOW))
        wizard.choose(WizardMethod.APPLE_ID)
        val appleId = wizard.connector as AppleIdConnector
        appleId.email.setTextAndPlaceCursorAtEnd("Dana@Example.com")
        appleId.password.setTextAndPlaceCursorAtEnd("any password")
        wizard.next()
        advanceUntilIdle()
        assertEquals("", appleId.password.text.toString())
        assertEquals(WizardStep.CODE, wizard.now.step)

        appleId.code.setTextAndPlaceCursorAtEnd(FakeAppleSignIn.INVALID_CODE)
        wizard.next()
        advanceUntilIdle()
        assertEquals(WizardField.CODE, wizard.now.problem?.field)

        appleId.code.setTextAndPlaceCursorAtEnd("123456")
        wizard.next()
        advanceUntilIdle()
        assertEquals(WizardStep.ITEMS, wizard.now.step)
        assertEquals(setOf("1", "2"), wizard.now.selected)
        wizard.toggle(wizard.now.items.first())
        wizard.next()
        wizard.next()
        advanceUntilIdle()

        val account = fixture.accounts.all().single()
        assertEquals(AccountAuthMethod.APPLE_ID_SIGN_IN to "Lighthouse Labs", account.authMethod to account.name)
        assertEquals("any password", ApplePasswordStore(fixture.secrets).read("dana@example.com"))
    }

    @Test
    fun whatAppleWantsToBeAcceptedEndsTheSignInWithItsReason() = accountsTest { fixture ->
        fixture.flags[FeatureFlag.APPLE_ID_SIGN_IN] = true
        fixture.appleSignIn = AppleSignInFactory { AttentionAfterTheCode(FakeAppleSignIn()) }
        val wizard = fixture.wizard(ConnectAccountRoute.provider(ProviderType.APPLE, ConnectSource.NOW))
        wizard.choose(WizardMethod.APPLE_ID)
        val appleId = wizard.connector as AppleIdConnector
        appleId.email.setTextAndPlaceCursorAtEnd("dana@example.com")
        appleId.password.setTextAndPlaceCursorAtEnd("any password")
        wizard.next()
        advanceUntilIdle()
        assertEquals(WizardStep.CODE, wizard.now.step)
        appleId.code.setTextAndPlaceCursorAtEnd("123456")
        wizard.next()
        advanceUntilIdle()
        // The way out, to the page of Apple, is on the step before.
        assertEquals(WizardStep.CREDENTIALS, wizard.now.step)
        assertTrue(appleId.state.value.needsAttention)
        assertEquals(WizardField.APPLE_ATTENTION, wizard.now.problem?.field)
    }

    private class AttentionAfterTheCode(demo: FakeAppleSignIn) : AppleIdSignInInterface by demo {
        override suspend fun submitCode(code: String, method: AppleCodeMethod): AppleSignInStep = AppleSignInStep.NeedsAcknowledgement
    }

    @Test
    fun aPasswordThatIsNotToBeKeptIsNowhere() = accountsTest { fixture ->
        fixture.flags[FeatureFlag.APPLE_ID_SIGN_IN] = true
        val wizard = fixture.wizard(ConnectAccountRoute.provider(ProviderType.APPLE, ConnectSource.NOW))
        wizard.choose(WizardMethod.APPLE_ID)
        val appleId = wizard.connector as AppleIdConnector
        wizard.setSavesPassword(false)
        appleId.email.setTextAndPlaceCursorAtEnd("dana@example.com")
        appleId.password.setTextAndPlaceCursorAtEnd("any password")
        wizard.next()
        advanceUntilIdle()
        appleId.code.setTextAndPlaceCursorAtEnd("123456")
        repeat(3) {
            wizard.next()
            advanceUntilIdle()
        }
        assertEquals(WizardStep.DONE, wizard.now.step)
        assertNull(ApplePasswordStore(fixture.secrets).read("dana@example.com"))
    }

    @Test
    fun aSessionThatEndedIsRenewedForEveryAccountOfTheAppleId() = accountsTest { fixture ->
        // An account that is here can sign in again also while no new one can be added that way.
        fixture.seed(FakeDataMode(isEnabled = true, seedsAppleIdSession = true))
        fixture.preferences.set(PreferenceKeys.expiredAppleIds, setOf(FAKE_APPLE_ID))
        val wizard = fixture.wizard(ConnectAccountRoute.reconnect(FakeAccountIds.PERSONAL_APP_STORE, ConnectSource.OTHER))
        val appleId = wizard.connector as AppleIdConnector
        assertEquals(FAKE_APPLE_ID, appleId.email.text.toString())
        assertTrue(appleId.state.value.isEmailFixed)
        appleId.password.setTextAndPlaceCursorAtEnd("new password")
        wizard.next()
        advanceUntilIdle()
        appleId.code.setTextAndPlaceCursorAtEnd("123456")
        wizard.next()
        advanceUntilIdle()

        assertEquals(WizardStep.DONE, wizard.now.step)
        assertTrue(assertNotNull(wizard.now.done).isReconnect)
        assertEquals(emptySet(), fixture.preferences.get(PreferenceKeys.expiredAppleIds))
    }

    @Test
    fun aServiceAccountIsAddedOnce() = accountsTest { fixture ->
        repeat(2) {
            val wizard = fixture.wizard(ConnectAccountRoute.provider(ProviderType.GOOGLE_PLAY, ConnectSource.HOME))
            assertEquals(WizardStep.CREDENTIALS, wizard.now.step)
            wizard.importServiceAccount(TextFile("key.json", TestKeys.serviceAccount().toByteArray()))
            wizard.next()
            wizard.name.setTextAndPlaceCursorAtEnd("Play $it")
            wizard.developerId.setTextAndPlaceCursorAtEnd("not a number")
            wizard.next()
            assertEquals(WizardField.DEVELOPER_ID, wizard.now.problem?.field)
            wizard.developerId.setTextAndPlaceCursorAtEnd("https://play.google.com/console/u/0/developers/1234567890/app-list")
            wizard.next()
            if (it == 1) assertEquals(AnalyticsErrorCategory.DUPLICATE, wizard.now.problem?.category)
        }
        assertEquals(
            "1234567890",
            fixture.accounts
                .all()
                .single()
                .googlePlayDeveloperId,
        )
    }

    @Test
    fun aKeyFileIsWrittenInTheAuditWithoutItsName() = accountsTest { fixture ->
        val wizard = fixture.wizard(ConnectAccountRoute.provider(ProviderType.FIREBASE, ConnectSource.HOME))
        wizard.importServiceAccount(TextFile("northwind-key.json", "{}".toByteArray()))
        val event = fixture.audit.events.single()
        assertEquals(AuditEventKind.FILE_IMPORT, event.kind)
        assertEquals(2, event.bytesReceived)
        assertFalse("northwind" in event.path)

        fixture.flags[FeatureFlag.NETWORK_AUDIT] = false
        wizard.importServiceAccount(TextFile("other.json", "{}".toByteArray()))
        assertEquals(1, fixture.audit.events.size)
    }

    @Test
    fun aFileThatIsNoKeyIsRefusedNextToTheField() = accountsTest { fixture ->
        val wizard = fixture.wizard(ConnectAccountRoute.provider(ProviderType.FIREBASE, ConnectSource.HOME))
        wizard.importServiceAccount(TextFile("big.json", null))
        assertEquals(UiText.of(Res.string.failed_to_read_file), wizard.now.problem?.text)
        wizard.importServiceAccount(TextFile("key.json", "{}".toByteArray()))
        wizard.next()
        assertEquals(WizardField.SERVICE_ACCOUNT, wizard.now.problem?.field)
        assertEquals(WizardStep.CREDENTIALS, wizard.now.step)
    }

    @Test
    fun aTokenAddsTheRepositoriesThatAreChosen() = accountsTest { fixture ->
        val wizard = fixture.wizard(ConnectAccountRoute.provider(ProviderType.GITHUB, ConnectSource.CODE))
        val token = wizard.connector as TokenConnector
        wizard.next()
        assertEquals(WizardField.TOKEN, wizard.now.problem?.field)
        token.token.setTextAndPlaceCursorAtEnd("fake-invalid")
        wizard.next()
        assertEquals(WizardField.TOKEN, wizard.now.problem?.field)
        token.token.setTextAndPlaceCursorAtEnd("some token")
        wizard.next()
        assertEquals(WizardStep.ITEMS, wizard.now.step)
        assertTrue(wizard.now.isEverythingSelected)
        val left = wizard.now.items.first()
        wizard.toggle(left)
        wizard.next()
        wizard.next()

        val account = fixture.accounts.all().single()
        val scope = assertNotNull(account.appsBundles)
        assertEquals(wizard.now.done?.names, listOf(account.name))
        assertFalse(left.id in scope)
        assertNotNull(fixture.koin.get<CacheStore>().find(CacheTypes.codeHostAccount, CacheIds.codeHostAccount(account.id)))
    }

    @Test
    fun nothingChosenAsksForOne() = accountsTest { fixture ->
        val wizard = fixture.wizard(ConnectAccountRoute.provider(ProviderType.GITHUB, ConnectSource.CODE))
        (wizard.connector as TokenConnector).token.setTextAndPlaceCursorAtEnd("some token")
        wizard.next()
        wizard.toggleAll()
        wizard.next()
        assertEquals(WizardField.ITEMS, wizard.now.problem?.field)
        wizard.toggleAll()
        assertNull(wizard.now.problem)
        assertTrue(wizard.now.isEverythingSelected)
    }

    @Test
    fun theAddressOfTheHostIsCheckedFirst() = accountsTest { fixture ->
        val gitLab = fixture.wizard(ConnectAccountRoute.provider(ProviderType.GITLAB, ConnectSource.CODE))
        (gitLab.connector as TokenConnector).address.setTextAndPlaceCursorAtEnd("http://git.example.com")
        gitLab.next()
        assertEquals(UiText.of(Res.string.the_address_must_start_with_https_like), gitLab.now.problem?.text)
        val azure = fixture.wizard(ConnectAccountRoute.provider(ProviderType.AZURE_DEV_OPS, ConnectSource.CODE))
        azure.next()
        assertEquals(WizardField.ADDRESS, azure.now.problem?.field)
    }

    @Test
    fun aNewTokenHasToBeOfTheSamePerson() = accountsTest { fixture ->
        fixture.seed()
        val id = FakeAccountIds.codeHost(CodeHostKind.GITHUB)
        val caches = fixture.koin.get<CacheStore>()
        val route = ConnectAccountRoute.reconnect(id, ConnectSource.SETTINGS)
        val wizard = fixture.wizard(route)
        (wizard.connector as TokenConnector).token.setTextAndPlaceCursorAtEnd("new token")
        wizard.next()
        assertEquals(WizardStep.DONE, wizard.now.step)

        val snapshot = assertNotNull(caches.find(CacheTypes.codeHostAccount, CacheIds.codeHostAccount(id)))
        caches.save(
            CacheTypes.codeHostAccount,
            CacheIds.codeHostAccount(id),
            snapshot.copy(user = snapshot.user?.copy(login = "someone-else")),
            id,
        )
        val other = fixture.wizard(route)
        (other.connector as TokenConnector).token.setTextAndPlaceCursorAtEnd("another token")
        other.next()
        assertEquals(UiText.of(Res.string.code_write_reconnect_other_owner, "someone-else"), other.now.problem?.text)
    }

    @Test
    fun googleShowsOnlyWhenTheBuildHasIt() = accountsTest { fixture ->
        fixture.flags[FeatureFlag.GOOGLE_SIGN_IN] = true
        fixture.flags[FeatureFlag.GOOGLE_PLAY_SIGN_IN] = true
        val without = fixture.wizard(ConnectAccountRoute.provider(ProviderType.FIREBASE, ConnectSource.HOME))
        assertEquals(listOf(WizardMethod.SERVICE_ACCOUNT), without.now.methods)
        fixture.google.isConfigured = true
        val with = fixture.wizard(ConnectAccountRoute.provider(ProviderType.FIREBASE, ConnectSource.HOME))
        assertEquals(listOf(WizardMethod.SERVICE_ACCOUNT, WizardMethod.GOOGLE), with.now.methods)
    }

    @Test
    fun aClosedPageOfGoogleChangesNothing() = accountsTest { fixture ->
        fixture.flags[FeatureFlag.GOOGLE_SIGN_IN] = true
        fixture.google.isConfigured = true
        val wizard = fixture.wizard(ConnectAccountRoute.provider(ProviderType.FIREBASE, ConnectSource.HOME))
        wizard.choose(WizardMethod.GOOGLE)
        wizard.next()
        assertEquals(WizardStep.CREDENTIALS, wizard.now.step)
        assertNull(wizard.now.problem)
        assertFalse(wizard.now.isWorking)
    }

    @Test
    fun aFileThatAnotherScreenHasIsAlreadyChosen() = accountsTest { fixture ->
        val inbox = fixture.koin.get<AccountFileInbox>()
        inbox.put(AccountFileInbox.AccountFile("team.scexport", byteArrayOf(1)))
        // Only the wizard that starts with an import takes it.
        fixture.wizard(ConnectAccountRoute.choose(ConnectSource.SETTINGS))
        val wizard = fixture.wizard(ConnectAccountRoute.importFile(ConnectSource.SETTINGS))
        assertEquals("team.scexport", (wizard.connector as FileConnector).fileName.value)
        assertNull(inbox.take())
    }

    @Test
    fun anExportedFileIsLookedAtAndThenImported() = accountsTest { fixture ->
        fixture.seed()
        val source = assertNotNull(fixture.accounts.find(FakeAccountIds.GOOGLE_PLAY))
        val request = AccountExportRequest(source, "Shared Play", AccountRules.full, "a long password")
        val file = assertIs<Outcome.Success<ExportedFile>>(fixture.koin.get<AccountExporter>().export(request)).value
        fixture.koin.get<AccountDeleter>()
        fixture.database.maintenanceDao().deleteEverything()

        val wizard = fixture.wizard(ConnectAccountRoute.importFile(ConnectSource.SETTINGS))
        wizard.chooseExport(TextFile("photo.png", file.bytes))
        assertEquals(WizardField.FILE, wizard.now.problem?.field)
        wizard.chooseExport(TextFile(file.name, file.bytes))
        val connector = wizard.connector as FileConnector
        connector.password.setTextAndPlaceCursorAtEnd("wrong password")
        wizard.next()
        assertEquals(WizardField.FILE_PASSWORD, wizard.now.problem?.field)
        connector.password.clearText()
        connector.password.setTextAndPlaceCursorAtEnd("a long password")
        wizard.next()
        assertEquals(WizardStep.REVIEW, wizard.now.step)
        assertEquals("Shared Play", wizard.name.text.toString())
        assertTrue(fixture.accounts.all().isEmpty())
        wizard.next()

        val imported = fixture.accounts.all().single()
        assertEquals(AccountOrigin.IMPORTED to "Shared Play", imported.origin to imported.name)
    }

    @Test
    fun anAccountWithAKeyHasNothingToRepair() = accountsTest { fixture ->
        fixture.seed()
        val key = fixture.wizard(ConnectAccountRoute.reconnect(FakeAccountIds.APP_STORE, ConnectSource.SETTINGS))
        assertTrue(key.now.isUnavailable)
        val gone = fixture.wizard(ConnectAccountRoute.reconnect("gone", ConnectSource.SETTINGS))
        assertTrue(gone.now.isUnavailable)
    }

    @Test
    fun whatWasTypedIsNotLostWithoutAsking() = accountsTest { fixture ->
        val wizard = fixture.wizard(ConnectAccountRoute.provider(ProviderType.GITHUB, ConnectSource.CODE))
        val token = wizard.connector as TokenConnector
        token.token.setTextAndPlaceCursorAtEnd("half a tok")
        wizard.back()
        assertTrue(wizard.now.asksDiscard)
        wizard.onDialogClosed()
        assertEquals("half a tok", token.token.text.toString())
        wizard.close()
        wizard.closed.first()
    }

    @Test
    fun theProcessForgetsTheSecretsAndRemembersTheRest() = accountsTest { fixture ->
        val saved = SavedStateHandle()
        val wizard = fixture.wizard(choose, saved)
        wizard.choose(WizardKind.APP_STORE_CONNECT)
        wizard.choose(WizardMethod.INDIVIDUAL_KEY)
        wizard.typeKey("Mine")
        assertEquals(WizardStep.REVIEW, wizard.now.step)
        assertTrue(saved.keys().none { saved.get<Any?>(it).toString().contains("PRIVATE") })

        val again = fixture.wizard(choose, saved)
        assertEquals(WizardStep.CREDENTIALS to WizardMethod.INDIVIDUAL_KEY, again.now.step to again.now.method)
        assertEquals("", (again.connector as AppStoreKeyConnector).privateKey.text.toString())
    }

    @Test
    fun theGuideOpensByItselfOnce() = accountsTest { fixture ->
        fixture.flags[FeatureFlag.ACCOUNT_CONNECTION_GUIDE] = true
        val first = fixture.wizard(ConnectAccountRoute.provider(ProviderType.FIREBASE, ConnectSource.HOME))
        assertEquals(true, first.now.guideIsFirst)
        first.closeGuide()
        val second = fixture.wizard(ConnectAccountRoute.provider(ProviderType.FIREBASE, ConnectSource.HOME))
        assertNull(second.now.guideIsFirst)
        second.openGuide()
        assertEquals(false, second.now.guideIsFirst)
        fixture.flags[FeatureFlag.ACCOUNT_CONNECTION_GUIDE] = false
        assertNull(second.now.guideIsFirst)
    }

    @Test
    fun aSecretIsNeverInAnEvent() = accountsTest { fixture ->
        val wizard = fixture.wizard(choose)
        wizard.choose(WizardKind.APP_STORE_CONNECT)
        wizard.choose(WizardMethod.TEAM_KEY)
        wizard.typeKey("Lighthouse Labs")
        wizard.next()
        val sent = fixture.analytics.events.joinToString()
        assertTrue("account_wizard_finished" in sent)
        listOf(TestKeys.KEY_ID, TestKeys.ISSUER_ID, "PRIVATE", "Lighthouse").forEach { assertFalse(it in sent, it) }
    }

    @Test
    fun anotherAccountStartsFromTheFirstStep() = accountsTest { fixture ->
        val wizard = fixture.wizard(ConnectAccountRoute.provider(ProviderType.GITHUB, ConnectSource.CODE))
        (wizard.connector as TokenConnector).token.setTextAndPlaceCursorAtEnd("some token")
        repeat(3) { wizard.next() }
        assertEquals(WizardStep.DONE, wizard.now.step)
        wizard.addAnother()
        assertEquals(WizardStep.KIND, wizard.now.step)
        assertTrue(WizardKind.IMPORT in wizard.now.kinds)
        assertNull(wizard.now.kind)
    }
}
