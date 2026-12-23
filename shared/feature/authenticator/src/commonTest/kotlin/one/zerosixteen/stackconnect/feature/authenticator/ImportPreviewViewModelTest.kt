package one.zerosixteen.stackconnect.feature.authenticator

import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.the_codes_couldnt_be_saved_to_the
import one.zerosixteen.stackconnect.core.secrets.NewAuthenticatorCode
import one.zerosixteen.stackconnect.feature.authenticator.add.ImportPreviewViewModel
import one.zerosixteen.stackconnect.feature.authenticator.imports.ImportSource
import one.zerosixteen.stackconnect.feature.authenticator.imports.ImportedCodes
import one.zerosixteen.stackconnect.feature.authenticator.imports.SkippedEntry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ImportPreviewViewModelTest {
    private val repository = FakeAuthenticatorRepository(code("a", 0))
    private val tracker = FakeTracker()
    private val new = NewAuthenticatorCode("Repovale", "dana", KEY)
    private val other = NewAuthenticatorCode("Basalt Cloud", "", KEY)

    private fun ViewModelScope.viewModel(vararg codes: NewAuthenticatorCode) = ImportPreviewViewModel(
        ImportSource.GOOGLE_AUTHENTICATOR,
        ImportedCodes(codes.toList(), listOf(SkippedEntry("x", SkippedEntry.Reason.Steam))),
        repository,
        tracker,
    ).kept()

    @Test
    fun everyNewCodeStartsChosen() = viewModelTest {
        val saved = NewAuthenticatorCode("SERVICE A ", " Dana+A@example.com", KEY.lowercase())
        val sut = viewModel(saved, new, other, new.copy(issuer = "repovale"))

        sut.state.value.run {
            assertEquals(listOf(true, false, false, true), rows.map { it.isAdded })
            assertEquals(setOf(1, 2), selected)
            assertEquals(1, skipped.size)
        }
        sut.toggle(0)
        assertEquals(setOf(1, 2), sut.state.value.selected)
    }

    @Test
    fun codesCanBeChosenOneByOneOrTogether() = viewModelTest {
        val sut = viewModel(new, other)
        sut.toggle(0)
        assertEquals(setOf(1), sut.state.value.selected)
        sut.toggleAll()
        assertTrue(sut.state.value.isEverythingSelected)
        sut.toggleAll()
        assertEquals(emptySet(), sut.state.value.selected)

        sut.save()
        assertNull(sut.state.value.importedCount)
    }

    @Test
    fun onlyTheChosenOnesAreSaved() = viewModelTest {
        val sut = viewModel(new, other)
        sut.toggle(0)

        sut.save()
        sut.save()

        assertEquals(1, sut.state.value.importedCount)
        assertEquals(listOf("Service a", "Basalt Cloud"), repository.stored.value.map { it.issuer })
        val event = tracker.events.last().toString()
        listOf(
            "import_authenticator_codes",
            "result=Text(value=success)",
            "kind=Text(value=google_authenticator)",
            "count=Integer(value=1)",
        ).forEach { assertTrue(it in event, event) }
    }

    @Test
    fun aFailureKeepsTheChoice() = viewModelTest {
        val sut = viewModel(new)
        repository.failsToWrite = true

        sut.save()

        sut.state.value.run {
            assertEquals(UiText.of(Res.string.the_codes_couldnt_be_saved_to_the), problem)
            assertEquals(setOf(0), selected)
        }
        assertTrue("error_category=Text(value=storage)" in tracker.events.last().toString())
    }
}
