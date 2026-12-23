package one.zerosixteen.stackconnect.feature.accounts

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import one.zerosixteen.stackconnect.core.backup.transfer.AccountImport
import one.zerosixteen.stackconnect.core.backup.transfer.AccountImporter
import one.zerosixteen.stackconnect.core.fakedata.FakeAccountIds
import one.zerosixteen.stackconnect.core.model.AccountPermission
import one.zerosixteen.stackconnect.core.secrets.SecretKeys
import one.zerosixteen.stackconnect.core.sync.data.credentials
import one.zerosixteen.stackconnect.feature.accounts.export.ExportAccountViewModel
import one.zerosixteen.stackconnect.feature.accounts.export.PasswordProblem
import one.zerosixteen.stackconnect.feature.accounts.export.withImplied
import org.koin.core.parameter.parametersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days

internal class ExportAccountViewModelTest {
    private fun AccountsFixture.export(id: String = FakeAccountIds.APP_STORE): ExportAccountViewModel =
        koin.get<ExportAccountViewModel> { parametersOf(id) }.watched()

    private fun ExportAccountViewModel.allow(vararg permissions: AccountPermission) =
        state.value.permissions.keys
            .forEach { choosePermissions(it, permissions.toList()) }

    @Test
    fun nothingIsBuiltUntilEverythingIsChosen() = accountsTest { fixture ->
        fixture.seed()
        val export = fixture.export()
        export.export()
        assertTrue(export.state.value.showsErrors)
        export.allow(AccountPermission.VIEW)
        export.fields.password.setTextAndPlaceCursorAtEnd("short")
        export.export()
        assertNull(export.state.value.file)
        assertFalse(export.state.value.isExporting)
    }

    @Test
    fun theFileHasTheChosenLimits() = accountsTest { fixture ->
        fixture.seed()
        val export = fixture.export()
        val app = export.state.value.apps
            .first()
        export.allow(AccountPermission.VIEW)
        export.chooseApps(setOf(app.id))
        export.setHasExpiration(true)
        export.generatePassword()
        val password = export.fields.password.text
            .toString()
        assertEquals(
            password,
            fixture.clipboard.copied
                .single()
                .first,
        )
        export.export()

        val file = assertNotNull(export.state.value.file)
        assertTrue(file.name.endsWith(".scexport"))
        assertEquals(
            "",
            export.fields.password.text
                .toString(),
        )
        fixture.database.maintenanceDao().deleteEverything()
        val imported = fixture.koin.get<AccountImporter>().import(file.bytes, password)
        val account = assertIs<AccountImport.Imported>(imported).account
        assertEquals(listOf(app.id), account.appsBundles)
        assertEquals(listOf(AccountPermission.VIEW), account.rules.apps)
        assertNotNull(account.expirationDate)
    }

    @Test
    fun aDayThatIsOverIsRefused() = accountsTest { fixture ->
        fixture.seed()
        val export = fixture.export()
        export.allow()
        export.generatePassword()
        export.setHasExpiration(true)
        export.setExpiration((fixture.clock.now() - 3.days).toEpochMilliseconds())
        export.export()
        assertNull(export.state.value.file)
        // Today still counts: the account works until midnight.
        export.setExpiration((fixture.clock.now() + 1.days).toEpochMilliseconds())
        export.export()
        assertNotNull(export.state.value.file)
    }

    @Test
    fun aFailureKeepsWhatWasTyped() = accountsTest { fixture ->
        fixture.seed()
        val export = fixture.export()
        export.allow(AccountPermission.VIEW)
        export.generatePassword()
        fixture.secrets.delete(SecretKeys.credentials(FakeAccountIds.APP_STORE))
        export.export()
        assertNotNull(export.state.value.failure)
        assertTrue(
            export.fields.password.text
                .isNotEmpty(),
        )
        export.onFailureClosed()
        assertNull(export.state.value.failure)
    }

    @Test
    fun aPasswordHasToBeLongAndTypedTwice() {
        fun problem(password: String, again: String) = ExportAccountViewModel.passwordProblem(password, again)
        assertEquals(PasswordProblem.TOO_SHORT, problem("", ""))
        assertEquals(PasswordProblem.TOO_SHORT, problem("elevenchars", ""))
        assertEquals(PasswordProblem.DIFFERENT, problem("short", "other"))
        assertEquals(PasswordProblem.NOT_CONFIRMED, problem("twelve chars", ""))
        assertNull(problem("twelve chars", "twelve chars"))
    }

    @Test
    fun toDeleteOneHasToSee() {
        assertEquals(
            listOf(AccountPermission.VIEW, AccountPermission.EDIT, AccountPermission.DELETE),
            listOf(AccountPermission.DELETE).withImplied,
        )
        assertEquals(listOf(AccountPermission.VIEW), listOf(AccountPermission.VIEW).withImplied)
        assertEquals(emptyList(), emptyList<AccountPermission>().withImplied)
    }
}
