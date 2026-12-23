package one.zerosixteen.stackconnect.feature.accounts

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.key
import androidx.compose.ui.semantics.error
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import one.zerosixteen.stackconnect.core.fakedata.FAKE_APPLE_ID
import one.zerosixteen.stackconnect.core.fakedata.FakeAccountIds
import one.zerosixteen.stackconnect.core.fakedata.FakeDataMode
import one.zerosixteen.stackconnect.core.model.AccountOrigin
import one.zerosixteen.stackconnect.core.model.AccountRole
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.codeHost
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.providers.AccountIssue
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.accounts_imported_from_a_file_cant_be
import one.zerosixteen.stackconnect.core.resources.saved
import one.zerosixteen.stackconnect.core.resources.the_keychain_cant_be_read_right_now
import one.zerosixteen.stackconnect.core.resources.this_account_was_imported_from_a_shared
import one.zerosixteen.stackconnect.core.secrets.SecretRead
import one.zerosixteen.stackconnect.core.security.OwnerCheck
import one.zerosixteen.stackconnect.core.security.SecretClipboard
import one.zerosixteen.stackconnect.feature.accounts.detail.AccountCredentialsViewModel
import one.zerosixteen.stackconnect.feature.accounts.detail.AccountDetailState
import one.zerosixteen.stackconnect.feature.accounts.detail.AccountDetailViewModel
import one.zerosixteen.stackconnect.feature.accounts.detail.AccountSettingsState
import one.zerosixteen.stackconnect.feature.accounts.detail.AccountSettingsViewModel
import one.zerosixteen.stackconnect.feature.accounts.detail.CredentialField
import one.zerosixteen.stackconnect.feature.accounts.detail.Repair
import org.koin.core.parameter.parametersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days

/** The detail, the settings and the credentials of one account. */
internal class AccountDetailsTest {
    private suspend fun AccountsFixture.detail(id: String): AccountDetailState =
        koin
            .get<AccountDetailViewModel> { parametersOf(id) }
            .watched()
            .state
            .first { !it.isLoading }

    private fun AccountsFixture.settings(id: String): AccountSettingsViewModel =
        koin.get<AccountSettingsViewModel> { parametersOf(id) }.watched()

    private fun AccountsFixture.credentials(id: String): AccountCredentialsViewModel =
        koin.get<AccountCredentialsViewModel> { parametersOf(id) }.watched()

    @Test
    fun aHealthyAccountHasNothingToRepair() = accountsTest { fixture ->
        fixture.seed()
        val state = fixture.detail(FakeAccountIds.APP_STORE)
        assertEquals(null to null, state.issue to state.repair)
        assertTrue(state.showsProvisioning)
        assertNull(state.exportDenial)
        assertEquals(Repair.UPDATE_TOKEN, fixture.detail(FakeAccountIds.codeHost(CodeHostKind.GITHUB)).repair)
        assertFalse(fixture.detail(FakeAccountIds.GOOGLE_PLAY).showsProvisioning)
    }

    @Test
    fun eachProblemHasItsRepair() = accountsTest { fixture ->
        val key = fixture.add("key", ProviderType.APPLE)
        val shared = fixture.add("shared", ProviderType.APPLE) {
            it.copy(origin = AccountOrigin.IMPORTED, expirationDate = fixture.clock.now() - 1.days)
        }
        // No credentials for either.
        assertEquals(AccountIssue.MISSING_CREDENTIALS to null, fixture.detail(key.id).run { issue to repair })
        assertEquals(AccountIssue.SHARE_EXPIRED to Repair.REIMPORT, fixture.detail(shared.id).run { issue to repair })
        assertEquals(UiText.of(Res.string.accounts_imported_from_a_file_cant_be), fixture.detail(shared.id).exportDenial)
    }

    @Test
    fun aSessionThatEndedAsksToSignInUnlessTheAppIsAtIt() = accountsTest { fixture ->
        fixture.seed(FakeDataMode(isEnabled = true, seedsAppleIdSession = true))
        fixture.preferences.set(PreferenceKeys.expiredAppleIds, setOf(FAKE_APPLE_ID))
        val state = fixture.detail(FakeAccountIds.PERSONAL_APP_STORE)
        assertEquals(AccountIssue.SIGN_IN_EXPIRED to Repair.SIGN_IN, state.issue to state.repair)
        assertNotNull(state.exportDenial)
        assertNull(AccountDetailViewModel.repair(assertNotNull(state.account), AccountIssue.RECONNECTING))
    }

    @Test
    fun aDeletedAccountIsGone() = accountsTest { fixture -> assertNull(fixture.detail("gone").account) }

    @Test
    fun aNameIsTrimmedAndAnEmptyOneIgnored() = accountsTest { fixture ->
        fixture.seed()
        val settings = fixture.settings(FakeAccountIds.APP_STORE)
        settings.edit(AccountSettingsState.Editor.NAME)
        assertEquals(AccountSettingsState.Editor.NAME, settings.state.value.editor)
        settings.rename("  Lighthouse Labs ")
        assertEquals(UiText.of(Res.string.saved), settings.messages.first())
        assertNull(settings.state.value.editor)
        settings.rename("   ")
        assertEquals("Lighthouse Labs", fixture.accounts.find(FakeAccountIds.APP_STORE)?.name)
    }

    @Test
    fun aWrongDeveloperIdStaysInTheDialog() = accountsTest { fixture ->
        fixture.seed()
        val settings = fixture.settings(FakeAccountIds.GOOGLE_PLAY)
        settings.edit(AccountSettingsState.Editor.DEVELOPER_ID)
        settings.setDeveloperId("my company")
        assertNotNull(settings.state.value.editorError)
        assertEquals(AccountSettingsState.Editor.DEVELOPER_ID, settings.state.value.editor)
        settings.setDeveloperId("")
        assertNull(settings.state.value.editor)
        assertNull(fixture.accounts.find(FakeAccountIds.GOOGLE_PLAY)?.googlePlayDeveloperId)
    }

    @Test
    fun theRoleKeepsTheRestOfTheAccount() = accountsTest { fixture ->
        fixture.seed()
        val before = assertNotNull(fixture.accounts.find(FakeAccountIds.FIREBASE))
        fixture.settings(before.id).setRole(AccountRole.FINANCE)
        assertEquals(before.copy(role = AccountRole.FINANCE), fixture.accounts.find(before.id))
    }

    @Test
    fun aSecretShowsOnlyToTheOwner() = accountsTest { fixture ->
        fixture.seed()
        val screen = fixture.credentials(FakeAccountIds.APP_STORE)

        fun shown() = screen.state.value.rows
            .single { it.field == CredentialField.PRIVATE_KEY }
            .value
        assertNull(shown())
        fixture.owner.answer = OwnerCheck.FAILED
        screen.toggle(CredentialField.PRIVATE_KEY)
        assertNull(shown())
        fixture.owner.answer = OwnerCheck.SUCCESS
        screen.toggle(CredentialField.PRIVATE_KEY)
        assertNotNull(shown())
        screen.toggle(CredentialField.PRIVATE_KEY)
        assertNull(shown())
        screen.copy(CredentialField.PRIVATE_KEY)
        assertEquals(2, fixture.owner.asked)
        assertEquals(
            SecretClipboard.CREDENTIAL_LIFETIME,
            fixture.clipboard.copied
                .single()
                .second,
        )

        screen.toggle(CredentialField.PRIVATE_KEY)
        screen.onStop()
        assertNull(shown())
        screen.toggle(CredentialField.PRIVATE_KEY)
        assertEquals(3, fixture.owner.asked)
    }

    @Test
    fun anIdIsCopiedWithoutAsking() = accountsTest { fixture ->
        fixture.seed()
        val screen = fixture.credentials(FakeAccountIds.APP_STORE)
        screen.copy(CredentialField.KEY_ID)
        assertEquals(0, fixture.owner.asked)
        assertEquals(1, fixture.clipboard.copied.size)
    }

    @Test
    fun aDeviceWithoutLockAsksForOne() = accountsTest { fixture ->
        fixture.seed()
        fixture.owner.isAvailable = false
        val screen = fixture.credentials(FakeAccountIds.GOOGLE_PLAY)
        screen.toggle(CredentialField.SERVICE_ACCOUNT_KEY)
        assertTrue(screen.state.value.asksForScreenLock)
        screen.onScreenLockAsked(opensSettings = true)
        assertEquals(1, fixture.owner.openedSettings)
        assertFalse(screen.state.value.asksForScreenLock)
    }

    @Test
    fun aSharedAccountDoesNotTellItsKey() = accountsTest { fixture ->
        fixture.seed()
        val account = assertNotNull(fixture.accounts.find(FakeAccountIds.APP_STORE))
        fixture.accounts.update(account.copy(origin = AccountOrigin.IMPORTED))
        val state = fixture.credentials(account.id).state.value
        assertFalse(state.hasSecrets)
        assertEquals(UiText.of(Res.string.this_account_was_imported_from_a_shared), state.notice)
    }

    @Test
    fun anAppleIdShowsOnlyWhoSignsIn() = accountsTest { fixture ->
        fixture.seed(FakeDataMode(isEnabled = true, seedsAppleIdSession = true))
        val state = fixture.credentials(FakeAccountIds.PERSONAL_APP_STORE).state.value
        assertEquals(listOf(CredentialField.APPLE_ID, CredentialField.TEAM), state.rows.map { it.field })
    }

    @Test
    fun aLockedDeviceCanBeTriedAgain() = accountsTest { fixture ->
        fixture.seed()
        fixture.secrets.unreadable = SecretRead.Reason.LOCKED
        val screen = fixture.credentials(FakeAccountIds.APP_STORE)
        assertEquals(UiText.of(Res.string.the_keychain_cant_be_read_right_now), screen.state.value.error)
        fixture.secrets.unreadable = null
        screen.retry()
        assertNull(screen.state.value.error)
        assertTrue(screen.state.value.hasSecrets)
    }
}
