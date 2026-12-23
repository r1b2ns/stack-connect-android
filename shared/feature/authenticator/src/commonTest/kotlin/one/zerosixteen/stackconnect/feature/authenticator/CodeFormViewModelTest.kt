package one.zerosixteen.stackconnect.feature.authenticator

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.snapshots.Snapshot
import one.zerosixteen.stackconnect.core.model.OtpAlgorithm
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.required
import one.zerosixteen.stackconnect.core.resources.the_code_couldnt_be_saved_to_the
import one.zerosixteen.stackconnect.core.resources.the_key_can_only_contain_the_letters_a_z
import one.zerosixteen.stackconnect.core.resources.this_key_is_too_short
import one.zerosixteen.stackconnect.core.secrets.NewAuthenticatorCode
import one.zerosixteen.stackconnect.feature.authenticator.add.CodeFormViewModel
import one.zerosixteen.stackconnect.feature.authenticator.add.FormMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CodeFormViewModelTest {
    private val repository = FakeAuthenticatorRepository(code("a", 0, "studio"), code("b", 1, "deleted"))

    private fun ViewModelScope.viewModel(mode: FormMode) = CodeFormViewModel(mode, repository, FakeLinkableAccounts(studio)).kept()

    private fun TextFieldState.type(text: String) {
        setTextAndPlaceCursorAtEnd(text)
        Snapshot.sendApplyNotifications()
    }

    @Test
    fun aTypedCodeIsSavedAtTheEnd() = viewModelTest {
        val sut = viewModel(FormMode.Typed)
        sut.service.type(" Repovale ")
        sut.account.type(" dana ")
        sut.key.type("jbsw y3dp-ehpk 3pxp")
        sut.link("studio")
        sut.setAlgorithm(OtpAlgorithm.SHA512)
        sut.setDigits(8)
        sut.setPeriod(60)
        assertTrue(sut.state.value.hasChanges)

        sut.save()

        assertTrue(sut.state.value.isDone)
        assertFalse(sut.state.value.hasChanges)
        repository.stored.value.last().run {
            assertEquals(listOf<Any?>("Repovale", "dana", KEY, "studio"), listOf(issuer, accountName, secret, linkedAccountId))
            assertEquals(listOf<Any>(OtpAlgorithm.SHA512, 8, 60, 2), listOf(algorithm, digits, period, sortOrder))
        }
    }

    @Test
    fun savingShowsWhatIsMissing() = viewModelTest {
        val sut = viewModel(FormMode.Typed)
        assertNull(sut.state.value.run { serviceError ?: keyError })

        sut.account.type("dana")
        sut.save()

        assertEquals(UiText.of(Res.string.required), sut.state.value.serviceError)
        assertEquals(UiText.of(Res.string.required), sut.state.value.keyError)
        sut.service.type("Repovale")
        assertNull(sut.state.value.serviceError)
        assertEquals(2, repository.stored.value.size)
    }

    @Test
    fun aWrongLetterShowsAtOnceAndAShortKeyOnlyWhenSaving() = viewModelTest {
        val sut = viewModel(FormMode.Typed)
        sut.service.type("Repovale")
        sut.key.type("ABC1")
        assertEquals(UiText.of(Res.string.the_key_can_only_contain_the_letters_a_z), sut.state.value.keyError)
        sut.key.type("ABCD EFGH")
        assertNull(sut.state.value.keyError)

        sut.save()
        assertEquals(UiText.of(Res.string.this_key_is_too_short), sut.state.value.keyError)
        // No encoder writes 17 symbols.
        sut.key.type(KEY + "A")
        assertEquals(UiText.of(Res.string.the_key_can_only_contain_the_letters_a_z), sut.state.value.keyError)
        assertFalse(sut.state.value.isDone)
    }

    @Test
    fun aScannedCodeOnlyNeedsAName() = viewModelTest {
        val sut = viewModel(FormMode.Scanned(NewAuthenticatorCode("", "", KEY, OtpAlgorithm.SHA256, 8, 45)))
        assertTrue(sut.state.value.hasChanges)
        sut.save()
        assertEquals(UiText.of(Res.string.required), sut.state.value.serviceError)

        sut.account.type("dana")
        sut.save()

        assertTrue(sut.state.value.isDone)
        repository.stored.value.last().run {
            assertEquals(listOf<Any>("dana", KEY, OtpAlgorithm.SHA256, 8, 45), listOf(accountName, secret, algorithm, digits, period))
        }
    }

    @Test
    fun editingChangesOnlyTheNamesAndTheLink() = viewModelTest {
        val sut = viewModel(FormMode.Edit("a"))
        assertEquals("Service a", sut.service.text.toString())
        assertEquals(studio, sut.state.value.linkedAccount)
        assertFalse(sut.state.value.hasChanges)

        sut.service.type("Repovale")
        sut.link(null)
        assertTrue(sut.state.value.hasChanges)
        sut.save()

        assertEquals(code("a", 0, issuer = "Repovale"), repository.stored.value.single { it.id == "a" })
    }

    @Test
    fun theLinkToADeletedAccountIsCleared() = viewModelTest {
        val sut = viewModel(FormMode.Edit("b"))
        assertNull(sut.state.value.linkedAccountId)
        assertFalse(sut.state.value.hasChanges)

        sut.save()

        assertNull(
            repository.stored.value
                .single { it.id == "b" }
                .linkedAccountId,
        )
    }

    @Test
    fun aFailureKeepsTheForm() = viewModelTest {
        val sut = viewModel(FormMode.Edit("a"))
        repository.failsToWrite = true

        sut.save()

        sut.state.value.run {
            assertEquals(UiText.of(Res.string.the_code_couldnt_be_saved_to_the), problem)
            assertFalse(isDone || isSaving || isMissing)
        }
        sut.onProblemClosed()
        assertNull(sut.state.value.problem)
    }

    @Test
    fun aCodeThatIsGoneCannotBeEdited() = viewModelTest {
        val sut = viewModel(FormMode.Edit("nope"))
        assertTrue(sut.state.value.isMissing)

        sut.service.type("Repovale")
        sut.save()

        assertEquals(2, repository.stored.value.size)
    }
}
