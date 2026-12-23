package one.zerosixteen.stackconnect.feature.authenticator

import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.no_qr_code_was_found_in_this_picture
import one.zerosixteen.stackconnect.core.resources.no_two_factor_codes_were_found_in_this
import one.zerosixteen.stackconnect.core.resources.the_file_couldnt_be_read
import one.zerosixteen.stackconnect.core.resources.this_code_is_from_a_different_export
import one.zerosixteen.stackconnect.core.resources.this_export_is_encrypted_in_bitwarden
import one.zerosixteen.stackconnect.core.resources.this_google_authenticator_export_code
import one.zerosixteen.stackconnect.core.resources.this_isnt_a_google_authenticator_export
import one.zerosixteen.stackconnect.core.resources.this_isnt_a_two_factor_setup_qr_code
import one.zerosixteen.stackconnect.core.testing.testDispatchers
import one.zerosixteen.stackconnect.feature.authenticator.add.AddCodeViewModel
import one.zerosixteen.stackconnect.feature.authenticator.add.AddStep
import one.zerosixteen.stackconnect.feature.authenticator.add.FormMode
import one.zerosixteen.stackconnect.feature.authenticator.imports.ImportSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AddCodeViewModelTest {
    private val tracker = FakeTracker()
    private val setupLink = "otpauth://totp/Repovale:dana?secret=$KEY"
    private val key = ByteArray(10) { 7 }

    private fun ViewModelScope.viewModel() = AddCodeViewModel(tracker, test.testDispatchers()).kept()

    private fun part(index: Int, total: Int = 2, id: Int = 1) =
        googleExportLink(googleEntry(key, "code$index") + googleExportPlace(total, index, id))

    private val AddCodeViewModel.steps get() = state.value.steps
    private val AddCodeViewModel.problem get() = state.value.problem
    private val AddCodeViewModel.preview get() = assertIs<AddStep.Preview>(state.value.current)

    @Test
    fun aSetupCodeTakesThePlaceOfTheScanner() = viewModelTest {
        val sut = viewModel()
        sut.open()
        sut.goTo(AddStep.Scanner())

        sut.onScanned(setupLink)

        assertEquals(AddStep.Options, sut.steps.first())
        assertEquals("Repovale", assertIs<FormMode.Scanned>(assertIs<AddStep.Form>(sut.steps[1]).mode).code.issuer)
        sut.back()
        assertEquals(listOf<AddStep>(AddStep.Options), sut.steps)
        sut.back()
        assertEquals(emptyList(), sut.steps)
    }

    @Test
    fun aWrongCodeIsReportedAndScanningGoesOn() = viewModelTest {
        val sut = viewModel()
        sut.open(AddStep.Scanner())

        sut.onScanned("https://example.com")
        assertEquals(UiText.of(Res.string.this_isnt_a_two_factor_setup_qr_code), sut.problem)
        sut.onScanned("otpauth-migration://offline?data=AAAA")
        assertEquals(UiText.of(Res.string.this_google_authenticator_export_code), sut.problem)

        sut.onScanned(setupLink)
        assertIs<AddStep.Form>(sut.state.value.current)
        assertNull(sut.problem)
    }

    @Test
    fun anExportTurnsTheScannerIntoAnImport() = viewModelTest {
        val sut = viewModel()
        sut.open(AddStep.Scanner())

        sut.onScanned(part(1))
        assertIs<AddStep.Scanner>(sut.state.value.current).run {
            assertEquals(listOf(true, 1, 2), listOf(isImport, parts.count, parts.total))
        }
        sut.onScanned(part(1))
        assertEquals(1, assertIs<AddStep.Scanner>(sut.state.value.current).parts.count)

        sut.onScanned(setupLink)
        assertEquals(UiText.of(Res.string.this_isnt_a_google_authenticator_export), sut.problem)
        sut.onScanned(part(0, id = 9))
        assertEquals(UiText.of(Res.string.this_code_is_from_a_different_export), sut.problem)

        sut.onScanned(part(0))
        assertEquals(ImportSource.GOOGLE_AUTHENTICATOR, sut.preview.source)
        assertEquals(
            listOf("code0", "code1"),
            sut.preview.codes.codes
                .map { it.accountName },
        )
    }

    @Test
    fun goingBackFromAFinishedImportStartsItAgain() = viewModelTest {
        val sut = viewModel()
        sut.open(AddStep.Scanner(isImport = true))
        sut.onScanned(part(0, total = 1))
        sut.preview

        sut.back()

        assertEquals(AddStep.Scanner(isImport = true), sut.state.value.current)
        sut.onScanned(part(0, total = 1))
        sut.preview
    }

    @Test
    fun anUnfinishedImportCanGoOnWithWhatItHas() = viewModelTest {
        val sut = viewModel()
        sut.open(AddStep.Scanner(isImport = true))
        sut.onScanned(part(1, total = 3))

        sut.continueWithScannedCodes()
        assertEquals(
            listOf("code1"),
            sut.preview.codes.codes
                .map { it.accountName },
        )

        sut.back()
        assertEquals(1, assertIs<AddStep.Scanner>(sut.state.value.current).parts.count)
    }

    @Test
    fun theKeyCanBeTypedInstead() = viewModelTest {
        val sut = viewModel()
        sut.open(AddStep.Scanner())

        sut.enterKeyInstead()

        assertEquals(listOf<AddStep>(AddStep.Form(FormMode.Typed)), sut.steps)
    }

    @Test
    fun aPictureLeadsWhereItsCodeLeads() = viewModelTest {
        val sut = viewModel()
        sut.open()

        sut.onPicturePicked(FakeFile(null))
        assertEquals(UiText.of(Res.string.no_qr_code_was_found_in_this_picture), sut.problem)
        sut.onPicturePicked(FakeFile(null, "https://example.com"))
        assertEquals(UiText.of(Res.string.this_isnt_a_two_factor_setup_qr_code), sut.problem)
        assertFalse(sut.state.value.isReading)

        sut.onPicturePicked(FakeFile(null, "https://example.com", setupLink))
        assertIs<AddStep.Form>(sut.state.value.current)
        sut.back()

        sut.onPicturePicked(FakeFile(null, part(0, total = 1)))
        assertEquals(1, sut.preview.codes.codes.size)
        assertEquals(2, sut.steps.size)
        sut.back()

        sut.onPicturePicked(FakeFile(null, part(0)))
        assertEquals(1, assertIs<AddStep.Scanner>(sut.state.value.current).parts.count)
        assertEquals(2, sut.steps.size)
        sut.onPicturePicked(FakeFile(null, part(1)))
        assertEquals(2, sut.preview.codes.codes.size)
    }

    @Test
    fun aBitwardenFileLeadsToThePreview() = viewModelTest {
        val sut = viewModel()
        sut.open()

        sut.onBitwardenFilePicked(FakeFile("name,login_totp\nRepovale,$KEY"))

        assertEquals(ImportSource.BITWARDEN, sut.preview.source)
        val event = tracker.events.single().toString()
        listOf(
            "read_authenticator_import",
            "kind=Text(value=bitwarden)",
            "result=Text(value=success)",
        ).forEach { assertTrue(it in event, event) }
    }

    @Test
    fun aFileThatCannotBeUsedSaysWhy() = viewModelTest {
        val sut = viewModel()
        sut.open()
        val cases = listOf(
            FakeFile(null) to (Res.string.the_file_couldnt_be_read to "invalid_file"),
            FakeFile(ByteArray(20 * 1024 * 1024 + 1)) to (Res.string.the_file_couldnt_be_read to "invalid_file"),
            FakeFile("""{ "encrypted": true }""") to (Res.string.this_export_is_encrypted_in_bitwarden to "validation"),
            FakeFile("""{ "items": [] }""") to (Res.string.no_two_factor_codes_were_found_in_this to "validation"),
        )

        cases.forEach { (file, expected) ->
            sut.onBitwardenFilePicked(file)
            assertEquals(UiText.of(expected.first), sut.problem)
            assertTrue("error_category=Text(value=${expected.second})" in tracker.events.last().toString())
        }
        assertEquals(listOf<AddStep>(AddStep.Options), sut.steps)
    }

    @Test
    fun nothingIsScannedOnceTheFlowIsClosed() = viewModelTest {
        val sut = viewModel()
        sut.open(AddStep.Scanner())
        sut.close()

        sut.onScanned(setupLink)

        assertEquals(emptyList(), sut.steps)
    }
}
