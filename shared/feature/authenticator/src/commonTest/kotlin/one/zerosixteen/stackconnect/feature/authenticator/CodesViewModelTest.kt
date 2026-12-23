package one.zerosixteen.stackconnect.feature.authenticator

import app.cash.turbine.test
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.common.AppDispatchers
import one.zerosixteen.stackconnect.core.model.AuthenticatorAccount
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.code_copied
import one.zerosixteen.stackconnect.core.resources.the_code_couldnt_be_deleted
import one.zerosixteen.stackconnect.core.resources.the_code_couldnt_be_saved_to_the
import one.zerosixteen.stackconnect.core.resources.the_new_order_couldnt_be_saved
import one.zerosixteen.stackconnect.core.resources.your_codes_couldnt_be_read_from_the
import one.zerosixteen.stackconnect.core.secrets.Base32
import one.zerosixteen.stackconnect.core.testing.FakePreferenceStore
import one.zerosixteen.stackconnect.core.testing.testDispatchers
import one.zerosixteen.stackconnect.feature.authenticator.list.CodesViewModel
import one.zerosixteen.stackconnect.feature.authenticator.list.LiveCodes
import one.zerosixteen.stackconnect.feature.authenticator.otp.OneTimePassword
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class CodesViewModelTest {
    private val preferences = FakePreferenceStore()
    private val clipboard = FakeClipboard()
    private val linkable = FakeLinkableAccounts(studio)
    private val isLocked = MutableStateFlow(false)
    private lateinit var repository: FakeAuthenticatorRepository

    /** As a screen that is on. */
    private fun ViewModelScope.viewModel(vararg codes: AuthenticatorAccount): CodesViewModel {
        repository = FakeAuthenticatorRepository(*codes)
        val dispatchers: AppDispatchers = test.testDispatchers()
        return CodesViewModel(repository, linkable, preferences, clipboard, isLocked, test.clock, dispatchers).kept().also {
            test.backgroundScope.launch(dispatchers.main) { it.state.collect {} }
            test.backgroundScope.launch(dispatchers.main) { it.live.collect {} }
        }
    }

    private fun totp(seconds: Long, period: Int = 30): String {
        val account = code("a", 0, period = period)
        val secret = Base32.decodeOrNull(KEY)!!
        return OneTimePassword.totp(secret, Instant.fromEpochSeconds(seconds), account.algorithm, account.digits, period)
    }

    private fun LiveCodes.shown(id: String) = codes.getValue(id).let { if (it.isHidden) null else it.text }

    @Test
    fun linkedCodesComeFirstUnderTheirAccount() = viewModelTest {
        val sut = viewModel(code("a", 0), code("b", 1, "studio"), code("c", 2, "deleted"))

        sut.state.value.run {
            assertFalse(isLoading)
            assertEquals(listOf("b" to "Northwind Studio"), linked.map { it.id to it.linkedName })
            assertEquals(listOf("a", "c"), others.map { it.id })
        }
        linkable.accounts.value = emptyList()
        assertEquals(emptyList(), sut.state.value.linked)

        preferences.set(PreferenceKeys.authenticatorGroupByLinkedAccount, false)
        assertEquals(
            listOf("a", "b", "c"),
            sut.state.value.others
                .map { it.id },
        )
    }

    @Test
    fun aCodeWithoutAServiceIsCalledByItsAccount() = viewModelTest {
        val rows = viewModel(code("a", 0, issuer = ""), code("b", 1)).state.value.rows

        assertEquals(listOf("dana+a@example.com" to null, "Service b" to "dana+b@example.com"), rows.map { it.name to it.detail })
    }

    @Test
    fun codesChangeWithTheirPeriod() = viewModelTest {
        val sut = viewModel(code("a", 0))
        assertEquals(totp(0), sut.live.value.shown("a"))
        assertEquals(
            30,
            sut.live.value.shared
                ?.secondsLeft,
        )

        test.testScheduler.advanceTimeBy(25.5.seconds)
        assertEquals(
            5,
            sut.live.value.shared
                ?.secondsLeft,
        )
        assertTrue(
            sut.live.value.shared!!
                .isEnding,
        )
        assertEquals(totp(0), sut.live.value.shown("a"))

        test.testScheduler.advanceTimeBy(5.seconds)
        assertEquals(totp(30), sut.live.value.shown("a"))
        assertNotEquals(totp(0), totp(30))
    }

    @Test
    fun theSharedCountdownIsTheMostCommonOne() = viewModelTest {
        val sut = viewModel(code("a", 0, period = 60), code("b", 1, period = 60), code("c", 2))
        assertEquals(
            60,
            sut.live.value.shared
                ?.period,
        )

        repository.delete("a")
        assertEquals(
            30,
            sut.live.value.shared
                ?.period,
        )
        repository.stored.value = emptyList()
        assertNull(sut.live.value.shared)
    }

    @Test
    fun copyingGivesTheDigitsAndSaysSo() = viewModelTest {
        val sut = viewModel(code("a", 0))

        sut.messages.test {
            sut.copy("a")
            assertEquals(UiText.of(Res.string.code_copied), awaitItem())
        }
        assertEquals(listOf(totp(0) to 60.seconds), clipboard.copied)
    }

    @Test
    fun aHiddenCodeShowsUntilItChanges() = viewModelTest {
        preferences.set(PreferenceKeys.authenticatorHideCodes, true)
        val sut = viewModel(code("a", 0), code("b", 1))
        assertNull(sut.live.value.shown("a"))
        assertEquals(
            "000000",
            sut.live.value.codes["a"]
                ?.text,
        )

        sut.copy("a")
        assertEquals(totp(0), sut.live.value.shown("a"))
        assertNull(sut.live.value.shown("b"))

        test.testScheduler.advanceTimeBy(30.5.seconds)
        assertNull(sut.live.value.shown("a"))
    }

    @Test
    fun theLockHidesEverythingAndForgetsWhatWasRevealed() = viewModelTest {
        preferences.set(PreferenceKeys.authenticatorHideCodes, true)
        val sut = viewModel(code("a", 0))
        sut.copy("a")

        isLocked.value = true
        assertNull(sut.live.value.shown("a"))
        assertFalse(sut.state.value.showsIntro)
        sut.copy("a")
        assertEquals(1, clipboard.copied.size)

        isLocked.value = false
        assertNull(sut.live.value.shown("a"))
    }

    @Test
    fun renamingKeepsTheLink() = viewModelTest {
        val sut = viewModel(code("a", 0, "studio"))

        sut.rename("a", " Repovale ", " dana ")

        assertEquals(code("a", 0, "studio", issuer = "Repovale").copy(accountName = "dana"), repository.stored.value.single())
    }

    @Test
    fun whatFailsIsSaid() = viewModelTest {
        val sut = viewModel(code("a", 0), code("b", 1))
        repository.failsToWrite = true

        sut.rename("a", "New", "")
        assertEquals(UiText.of(Res.string.the_code_couldnt_be_saved_to_the), sut.problem.value)
        sut.onProblemClosed()
        assertNull(sut.problem.value)
        sut.delete("a")
        assertEquals(UiText.of(Res.string.the_code_couldnt_be_deleted), sut.problem.value)

        sut.move("a", "b")
        assertEquals(
            listOf("b", "a"),
            sut.state.value.rows
                .map { it.id },
        )
        sut.saveOrder()
        assertEquals(UiText.of(Res.string.the_new_order_couldnt_be_saved), sut.problem.value)
        assertEquals(
            listOf("a", "b"),
            sut.state.value.rows
                .map { it.id },
        )
    }

    @Test
    fun aMovedRowIsSavedOnceItIsDropped() = viewModelTest {
        val sut = viewModel(code("a", 0), code("b", 1), code("c", 2, "studio"), code("d", 7))

        sut.move("d", "a")
        assertEquals(
            listOf("d", "a", "b"),
            sut.state.value.others
                .map { it.id },
        )
        assertEquals(listOf(0, 1, 2, 7), repository.stored.value.map { it.sortOrder })

        sut.saveOrder()
        // Linked codes come first on the screen, so in the numbers too.
        assertEquals(mapOf("c" to 0, "d" to 1, "a" to 2, "b" to 3), repository.stored.value.associate { it.id to it.sortOrder })
        assertEquals(
            listOf("d", "a", "b"),
            sut.state.value.others
                .map { it.id },
        )
    }

    @Test
    fun aRowStaysInItsSection() = viewModelTest {
        val sut = viewModel(code("a", 0), code("b", 1), code("c", 2, "studio"))

        sut.move("a", "c")
        assertEquals(
            listOf("a", "b"),
            sut.state.value.others
                .map { it.id },
        )
        sut.state.value.run {
            assertFalse(canSwap("a", "c"))
            assertNull(neighbour("c", 1))
            assertNull(neighbour("a", -1))
            assertEquals("b", neighbour("a", 1))
        }
    }

    @Test
    fun codesThatCannotBeReadAreNoEmptyList() = viewModelTest {
        val sut = viewModel(code("a", 0))
        repository.cannotRead.value = true
        assertEquals(UiText.of(Res.string.your_codes_couldnt_be_read_from_the), sut.state.value.cannotRead)
        assertFalse(sut.state.value.showsIntro)

        repository.cannotRead.value = false
        sut.retry()
        assertNull(sut.state.value.cannotRead)
        assertEquals(1, sut.state.value.rows.size)
    }

    @Test
    fun theIntroShowsOnce() = viewModelTest {
        val sut = viewModel()
        assertTrue(sut.state.value.showsIntro)

        sut.onIntroClosed()

        assertFalse(sut.state.value.showsIntro)
        assertTrue(preferences.observe(PreferenceKeys.authenticatorIntroSeen).first())
    }
}
