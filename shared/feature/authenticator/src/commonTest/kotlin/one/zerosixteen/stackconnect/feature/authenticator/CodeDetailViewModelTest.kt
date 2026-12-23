package one.zerosixteen.stackconnect.feature.authenticator

import app.cash.turbine.test
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.code_copied
import one.zerosixteen.stackconnect.core.resources.the_code_couldnt_be_deleted
import one.zerosixteen.stackconnect.core.testing.FakePreferenceStore
import one.zerosixteen.stackconnect.core.testing.testDispatchers
import one.zerosixteen.stackconnect.feature.authenticator.detail.CodeDetailContent
import one.zerosixteen.stackconnect.feature.authenticator.detail.CodeDetailViewModel
import one.zerosixteen.stackconnect.feature.authenticator.settings.AuthenticatorSettingsState
import one.zerosixteen.stackconnect.feature.authenticator.settings.AuthenticatorSettingsViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class CodeDetailViewModelTest {
    private val repository = FakeAuthenticatorRepository(code("a", 0, "studio"), code("b", 1))
    private val shared = FakeClipboard()
    private val isLocked = MutableStateFlow(false)

    private fun ViewModelScope.viewModel(id: String, clipboard: FakeClipboard = shared): CodeDetailViewModel {
        val dispatchers = test.testDispatchers()
        return CodeDetailViewModel(id, repository, FakeLinkableAccounts(studio), clipboard, isLocked, test.clock, dispatchers).kept().also {
            test.backgroundScope.launch(dispatchers.main) { it.state.collect {} }
            test.backgroundScope.launch(dispatchers.main) { it.live.collect {} }
        }
    }

    @Test
    fun itShowsTheCodeAndItsSettings() = viewModelTest {
        val sut = viewModel("a")

        val details = assertIs<CodeDetailContent.Loaded>(sut.state.value.content).details
        assertEquals("Service a" to studio, details.name to details.linked)
        assertEquals(
            6,
            sut.live.value
                ?.text
                ?.length,
        )
        assertFalse(sut.live.value!!.isHidden)
    }

    @Test
    fun onlyTheAppLockHidesTheCode() = viewModelTest {
        val sut = viewModel("a")
        isLocked.value = true

        assertTrue(sut.live.value!!.isHidden)
        sut.copy()
        assertEquals(0, shared.copied.size)
    }

    @Test
    fun copyingSaysSoOnlyWhereTheSystemDoesNot() = viewModelTest {
        viewModel("a").run {
            messages.test {
                copy()
                assertEquals(UiText.of(Res.string.code_copied), awaitItem())
            }
        }
        val quiet = FakeClipboard(confirmsCopies = true)
        viewModel("b", quiet).run {
            messages.test {
                copy()
                expectNoEvents()
            }
        }
        assertEquals(1, quiet.copied.size)
    }

    @Test
    fun deletingLeavesTheScreen() = viewModelTest {
        val sut = viewModel("a")

        sut.delete()

        assertTrue(sut.state.value.isDeleted)
        assertEquals(listOf("b"), repository.stored.value.map { it.id })
    }

    @Test
    fun aFailedDeletionStaysAndSaysSo() = viewModelTest {
        val sut = viewModel("a")
        repository.failsToWrite = true

        sut.messages.test {
            sut.delete()
            assertEquals(UiText.of(Res.string.the_code_couldnt_be_deleted), awaitItem())
        }
        assertFalse(sut.state.value.run { isDeleted || isDeleting })
    }

    @Test
    fun aCodeThatIsGoneIsMissingAndOneThatCannotBeReadIsNot() = viewModelTest {
        val sut = viewModel("nope")
        assertEquals(CodeDetailContent.Missing, sut.state.value.content)

        repository.cannotRead.value = true
        assertIs<CodeDetailContent.Failed>(sut.state.value.content)
    }

    @Test
    fun theSettingsAreSavedAtOnce() = viewModelTest {
        val preferences = FakePreferenceStore()
        val sut = AuthenticatorSettingsViewModel(preferences).kept()
        assertEquals(AuthenticatorSettingsState(hidesCodes = false, groupsByLinkedAccount = true), sut.state.value)

        sut.setHidesCodes(true)
        sut.setGroupsByLinkedAccount(false)

        assertEquals(AuthenticatorSettingsState(hidesCodes = true, groupsByLinkedAccount = false), sut.state.value)
        assertEquals(sut.state.value, AuthenticatorSettingsViewModel(preferences).kept().state.value)
    }
}
