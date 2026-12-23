package one.zerosixteen.stackconnect.feature.accounts

import io.ktor.client.call.save
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import one.zerosixteen.stackconnect.core.fakedata.FAKE_APPLE_ID
import one.zerosixteen.stackconnect.core.fakedata.FakeAccountIds
import one.zerosixteen.stackconnect.core.fakedata.FakeDataMode
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.model.AccountOrigin
import one.zerosixteen.stackconnect.core.model.AppleCredentials
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.navigation.LaunchNotice
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.get
import one.zerosixteen.stackconnect.core.providers.AccountIssue
import one.zerosixteen.stackconnect.core.providers.appstore.AppleAutoSignIn
import one.zerosixteen.stackconnect.core.providers.appstore.ApplePasswordStore
import one.zerosixteen.stackconnect.core.secrets.SecretRead
import one.zerosixteen.stackconnect.core.sync.data.AccountAttention
import one.zerosixteen.stackconnect.core.sync.data.add
import one.zerosixteen.stackconnect.feature.accounts.list.AccountGroup
import one.zerosixteen.stackconnect.feature.accounts.list.AccountsEffect
import one.zerosixteen.stackconnect.feature.accounts.list.AccountsState
import one.zerosixteen.stackconnect.feature.accounts.list.AccountsViewModel
import one.zerosixteen.stackconnect.feature.accounts.session.ExpiredSession
import one.zerosixteen.stackconnect.feature.accounts.session.SessionPromptViewModel
import org.koin.core.parameter.parametersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** The list of the accounts and what the app says about them on its own. */
@OptIn(ExperimentalCoroutinesApi::class)
internal class AccountsListTest {
    private fun AccountsFixture.list(reimport: String? = null): AccountsViewModel =
        koin.get<AccountsViewModel> { parametersOf(reimport) }.watched()

    private fun TestScope.watch(viewModel: AccountsViewModel, fixture: AccountsFixture): () -> AccountsState {
        backgroundScope.launch(fixture.dispatcher) { viewModel.state.collect {} }
        return { viewModel.state.value }
    }

    @Test
    fun theAccountsAreGroupedByStore() = accountsTest { fixture ->
        fixture.seed()
        val list = fixture.list()
        val now = watch(list, fixture)
        assertEquals(AccountGroup.entries, now().groups.map { it.group })
        assertTrue(now().groups.all { it.isExpanded })
        list.toggle(AccountGroup.CODE)
        assertEquals(setOf("code"), fixture.preferences.get(PreferenceKeys.collapsedAccountGroupIds))
        assertFalse(now().groups.last().isExpanded)
    }

    @Test
    fun theFirstAccountIsInvitedOnlyWithTheAppleIdFlag() = accountsTest { fixture ->
        val now = watch(fixture.list(), fixture)
        assertFalse(now().isLoading)
        assertFalse(now().showsFirstAccountCard)
        fixture.flags[FeatureFlag.APPLE_ID_SIGN_IN] = true
        assertTrue(now().showsFirstAccountCard)
    }

    @Test
    fun aSharedAccountThatEndedAsksForItsFile() = accountsTest { fixture ->
        val account = fixture.add("shared", ProviderType.APPLE) {
            it.copy(origin = AccountOrigin.IMPORTED, expirationDate = fixture.clock.now() + 30.seconds)
        }
        fixture.accounts.add(account, AppleCredentials("issuer", "key", "secret"))
        val list = fixture.list()
        val now = watch(list, fixture)
        assertEquals(AccountIssue.SHARE_EXPIRES_SOON, now().rows.single().issue)
        // It ends while the list shows.
        fixture.clock.advanceBy(1.minutes)
        advanceTimeBy(61.seconds)
        list.open(account)
        assertEquals(account.id, now().expired?.id)
        list.reimport()
        assertEquals(AccountsEffect.Reconnect(account.id), list.effects.first())
        assertNull(now().expired)
    }

    @Test
    fun aWarningOpensTheWizard() = accountsTest { fixture ->
        assertEquals(AccountsEffect.Reconnect("shared"), fixture.list(reimport = "shared").effects.first())
    }

    @Test
    fun nothingIsMissingWhileTheDeviceIsLocked() = accountsTest { fixture ->
        fixture.seed()
        fixture.secrets.unreadable = SecretRead.Reason.LOCKED
        val now = watch(fixture.list(), fixture)
        assertTrue(now().rows.all { it.issue == null })
    }

    private suspend fun AccountsFixture.expire(isFlagOn: Boolean): SessionPromptViewModel {
        flags[FeatureFlag.APPLE_ID_SIGN_IN] = isFlagOn
        seed(FakeDataMode(isEnabled = true, seedsAppleIdSession = true))
        preferences.set(PreferenceKeys.expiredAppleIds, setOf(FAKE_APPLE_ID))
        return koin.get<SessionPromptViewModel>().watched()
    }

    @Test
    fun aSessionThatEndedIsAskedAboutOnce() = accountsTest { fixture ->
        val prompt = fixture.expire(isFlagOn = true)
        backgroundScope.launch(fixture.dispatcher) { prompt.state.collect {} }
        val session = assertNotNull(prompt.state.value)
        assertTrue(
            FakeAccountIds.PERSONAL_APP_STORE in fixture.koin
                .get<AccountAttention>()
                .accountIds
                .first(),
        )
        assertEquals(ExpiredSession(FAKE_APPLE_ID, FakeAccountIds.PERSONAL_APP_STORE), session)
        val notice = fixture.koin.get<LaunchNotice>()
        assertTrue(notice.isDue())
        val end = backgroundScope.launch(fixture.dispatcher) { prompt.awaitEnd() }
        assertFalse(end.isCompleted)
        prompt.onNotNow(session)
        assertNull(prompt.state.value)
        assertTrue(end.isCompleted)
        assertFalse(notice.isDue())
        fixture.preferences.set(PreferenceKeys.expiredAppleIds, emptySet())
        fixture.preferences.set(PreferenceKeys.expiredAppleIds, setOf(FAKE_APPLE_ID))
        assertNull(prompt.state.value)
    }

    @Test
    fun withoutTheFlagNoSessionIsAskedAbout() = accountsTest { fixture ->
        val prompt = fixture.expire(isFlagOn = false)
        backgroundScope.launch(fixture.dispatcher) { prompt.state.collect {} }
        assertNull(prompt.state.value)
        fixture.flags[FeatureFlag.APPLE_ID_SIGN_IN] = true
        assertNotNull(prompt.state.value)
    }

    @Test
    fun aSavedPasswordIsTriedBeforeTheUserIsAsked() = accountsTest { fixture ->
        ApplePasswordStore(fixture.secrets).save(FAKE_APPLE_ID, "saved")
        val prompt = fixture.expire(isFlagOn = true)
        backgroundScope.launch(fixture.dispatcher) { prompt.state.collect {} }
        assertNull(prompt.state.value)
        // Apple wants a code: the user has to be there.
        fixture.koin.get<AppleAutoSignIn>().onExpired(FAKE_APPLE_ID)
        assertNotNull(prompt.state.value)
    }
}
