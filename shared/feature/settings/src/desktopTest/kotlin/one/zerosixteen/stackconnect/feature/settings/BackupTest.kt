package one.zerosixteen.stackconnect.feature.settings

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.backup.BackupDataItem
import one.zerosixteen.stackconnect.core.backup.ImportOutcome
import one.zerosixteen.stackconnect.core.backup.ImportedAccount
import one.zerosixteen.stackconnect.core.backup.OnboardingBackupStore
import one.zerosixteen.stackconnect.core.backup.transfer.AccountExportRequest
import one.zerosixteen.stackconnect.core.backup.transfer.AccountExporter
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.designsystem.component.PasswordStrength
import one.zerosixteen.stackconnect.core.designsystem.component.StepState
import one.zerosixteen.stackconnect.core.model.AccountAuthMethod
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountOrigin
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.navigation.AccountFileInbox
import one.zerosixteen.stackconnect.core.navigation.BackupSource
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.get
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.feature.settings.backup.AccountToFix
import one.zerosixteen.stackconnect.feature.settings.backup.BackupExportDialog
import one.zerosixteen.stackconnect.feature.settings.backup.BackupExportViewModel
import one.zerosixteen.stackconnect.feature.settings.backup.BackupImportDialog
import one.zerosixteen.stackconnect.feature.settings.backup.BackupImportPhase
import one.zerosixteen.stackconnect.feature.settings.backup.BackupImportViewModel
import one.zerosixteen.stackconnect.feature.settings.backup.BackupInbox
import one.zerosixteen.stackconnect.feature.settings.backup.MAX_BACKUP_MEGABYTES
import one.zerosixteen.stackconnect.feature.settings.backup.RunProgress
import one.zerosixteen.stackconnect.feature.settings.backup.accountsToFix
import one.zerosixteen.stackconnect.feature.settings.backup.paced
import one.zerosixteen.stackconnect.feature.settings.backup.passwordStrength
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class BackupTest {
    private suspend fun BackupExportViewModel.ready() = state.first { !it.isLoading }

    /** A backup of the demo, made by the screen. */
    private suspend fun SettingsFixture.backup(password: String?): ByteArray {
        val viewModel = viewModel<BackupExportViewModel>()
        viewModel.ready()
        if (password == null) viewModel.setProtected(false) else viewModel.fields.set(password)
        viewModel.export()
        return assertNotNull(viewModel.state.first { it.done != null || it.dialog != null }.done).file.bytes
    }

    @Test
    fun aBackupNeedsAPasswordThatWasTypedTwice() = settingsTest { app ->
        app.seed()
        val viewModel = app.viewModel<BackupExportViewModel>()
        val state = viewModel.ready()
        assertTrue(state.areAllAccountsSelected)
        assertFalse(viewModel.canExport(state))
        viewModel.fields.password.setTextAndPlaceCursorAtEnd("secret one")
        assertFalse(viewModel.canExport(state))
        viewModel.fields.confirmation.setTextAndPlaceCursorAtEnd("secret one")
        assertTrue(viewModel.canExport(state))
        assertTrue(viewModel.canExport(state.copy(isProtected = false)))
        assertFalse(viewModel.canExport(state.copy(selectedAccounts = emptySet(), dataItems = emptySet())))
    }

    @Test
    fun aGeneratedPasswordFillsBothAndLeavesTheClipboard() = settingsTest { app ->
        val viewModel = app.viewModel<BackupExportViewModel>()
        viewModel.ready()
        viewModel.generatePassword()
        assertTrue(viewModel.fields.doMatch)
        assertEquals(
            viewModel.fields.password.text
                .toString(),
            viewModel.state.value.generatedPassword,
        )
        assertTrue(viewModel.copyPassword(), "an older Android does not tell")
        assertEquals(
            viewModel.state.value.generatedPassword,
            app.clipboard.copied
                .single()
                .first,
        )
    }

    @Test
    fun aFileThatNobodyHasIsAskedAbout() = settingsTest { app ->
        app.seed()
        val viewModel = app.viewModel<BackupExportViewModel>()
        viewModel.ready()
        assertTrue(viewModel.finish())
        viewModel.setProtected(false)
        viewModel.export()
        val done = assertNotNull(viewModel.state.first { it.done != null }.done)
        assertTrue(done.file.name.endsWith(".scbackup"))
        assertFalse(viewModel.finish())
        assertEquals(BackupExportDialog.NotSaved, viewModel.state.value.dialog)
        assertEquals(0, app.preferences.get(PreferenceKeys.backupLastExportAt))
        viewModel.onSaved()
        runCurrent()
        assertTrue(viewModel.finish())
        assertEquals(app.clock.now().toEpochMilliseconds(), app.preferences.get(PreferenceKeys.backupLastExportAt))
        assertEquals("no", app.event("export_backup")?.get("password"))
    }

    @Test
    fun accountsWithoutAKeyAreLeftOutOnlyWhenTheUserAgrees() = settingsTest { app ->
        app.seed()
        val accounts = app.koin.get<AccountRepository>()
        accounts.update(AccountModel("empty", "No key", ProviderType.APPLE, app.clock.now()))
        val viewModel = app.viewModel<BackupExportViewModel>()
        viewModel.ready()
        viewModel.setProtected(false)
        viewModel.export()
        val dialog = viewModel.state.first { it.dialog != null }.dialog
        assertEquals(listOf("empty"), (dialog as BackupExportDialog.MissingCredentials).accounts.map { it.id })
        viewModel.exportWithoutMissing()
        val done = assertNotNull(viewModel.state.first { it.done != null }.done)
        assertEquals(accounts.all().size - 1, done.accountCount)
    }

    @Test
    fun aProtectedBackupComesBackOnAnotherDevice() {
        var file = ByteArray(0)
        var count = 0
        settingsTest { app ->
            app.seed()
            file = app.backup("a long password")
            count = app.koin
                .get<AccountRepository>()
                .all()
                .size
        }
        settingsTest { app ->
            val viewModel = app.viewModel<BackupImportViewModel>(BackupSource.SETTINGS)
            viewModel.onFileChosen(TextFile("a.scbackup", file))
            viewModel.state.first { it.phase == BackupImportPhase.PASSWORD }
            assertFalse(viewModel.state.value.isPasswordWrong)
            viewModel.password.setTextAndPlaceCursorAtEnd("wrong")
            viewModel.openWithPassword()
            viewModel.state.first { it.isPasswordWrong }
            assertEquals("wrong_password", app.event("import_backup")?.get("error_category"))
            viewModel.password.setTextAndPlaceCursorAtEnd("a long password")
            viewModel.openWithPassword()
            val preview = viewModel.state.first { it.phase == BackupImportPhase.PREVIEW }
            assertEquals(count, preview.selection.accountIds.size)
            assertEquals("", viewModel.password.text.toString())

            viewModel.toggleData(BackupDataItem.HOME)
            assertFalse(BackupDataItem.HOME in viewModel.state.value.selection.dataItems)
            viewModel.import()
            val done = viewModel.state.first { it.phase == BackupImportPhase.DONE }
            assertEquals(count, assertNotNull(done.report).accounts.size)
            assertNull(done.preview, "the keys of the file are gone")
            assertEquals(
                count,
                app.koin
                    .get<AccountRepository>()
                    .all()
                    .size,
            )
            assertEquals(
                count,
                app.koin
                    .get<OnboardingBackupStore>()
                    .read()
                    .accountIds.size,
            )
            viewModel.state.first { !it.isCheckingAccounts }
            assertEquals("success", app.event("import_backup_result")?.get("result"))
        }
    }

    @Test
    fun theFileOfOneAccountGoesToTheWizard() = settingsTest { app ->
        app.seed()
        val account = app.koin
            .get<AccountRepository>()
            .all()
            .first { it.providerType == ProviderType.APPLE }
        val export = app.koin.get<AccountExporter>().export(
            AccountExportRequest(account, "One", account.rules, "password"),
        ) as Outcome.Success
        val viewModel = app.viewModel<BackupImportViewModel>(BackupSource.SETTINGS)
        viewModel.onFileChosen(TextFile("one.scexport", export.value.bytes))
        assertEquals(BackupImportDialog.ACCOUNT_EXPORT, viewModel.state.first { it.dialog != null }.dialog)
        viewModel.handOverAccountFile()
        assertContentEquals(export.value.bytes, assertNotNull(app.koin.get<AccountFileInbox>().take()).content)
        assertNull(viewModel.state.value.dialog)
    }

    @Test
    fun somethingElseIsRefused() = settingsTest { app ->
        val viewModel = app.viewModel<BackupImportViewModel>(BackupSource.SETTINGS)
        for (content in listOf("hello".encodeToByteArray(), null)) {
            viewModel.onFileChosen(TextFile("notes.txt", content))
            assertEquals(BackupImportDialog.UNREADABLE, viewModel.state.first { it.dialog != null }.dialog)
            assertEquals(BackupImportPhase.PICK, viewModel.state.value.phase)
            viewModel.closeDialog()
        }
    }

    @Test
    fun aFileThatIsTooLargeIsToldFromOneThatCannotBeRead() = settingsTest { app ->
        val viewModel = app.viewModel<BackupImportViewModel>(BackupSource.OPEN_FILE)
        viewModel.onFileChosen(TextFile("huge.scbackup", ByteArray(MAX_BACKUP_MEGABYTES * 1024 * 1024 + 1)))
        assertEquals(BackupImportDialog.TOO_LARGE, viewModel.state.first { it.dialog != null }.dialog)
        assertEquals(BackupImportPhase.PICK, viewModel.state.value.phase)
    }

    @Test
    fun aFileFromAnotherAppOpensInTheImport() = settingsTest { app ->
        val inbox = app.koin.get<BackupInbox>()
        inbox.put(TextFile("notes.txt", "hello".encodeToByteArray()))
        val viewModel = app.viewModel<BackupImportViewModel>(BackupSource.OPEN_FILE)
        assertEquals("notes.txt", viewModel.state.first { it.dialog != null }.fileName)
        assertNull(inbox.take())
    }

    @Test
    fun theMeterCountsLengthAndKinds() {
        val expected = mapOf(
            "" to null,
            "short" to PasswordStrength.WEAK,
            "twelve chars" to PasswordStrength.FAIR,
            "Sixteen chars, 1" to PasswordStrength.STRONG,
            "onlylowercaseletters" to PasswordStrength.STRONG,
        )
        assertEquals(expected, expected.keys.associateWith { passwordStrength(it) })
    }

    @Test
    fun aStepThatTakesNoTimeCanStillBeRead() = runTest {
        val shown = mutableListOf<Pair<String, Long>>()
        val result =
            paced<String, Int>(isEnd = { it.startsWith("end") }, show = { shown += it to currentTime }, minimum = 100.milliseconds) {
                listOf("start 1", "end 1", "start 2", "end 2").forEach(it)
                7
            }
        assertEquals(7, result)
        assertEquals(listOf("start 1" to 0L, "end 1" to 100L, "start 2" to 100L, "end 2" to 200L), shown)
    }

    @Test
    fun theProgressKnowsItsStep() {
        val start = RunProgress(listOf("a", "b"))
        val run = start
            .started("a")
            .finished("a", hasWarning = true)
            .started("b")
            .copy(fraction = 0.5f)
        assertEquals(0.75f, run.progress)
        assertEquals(2, run.number)
        assertEquals(listOf(StepState.WARNING, StepState.ACTIVE), run.steps.map(run::state))
        assertEquals(run, run.started("unknown").finished("unknown"))
    }

    @Test
    fun onlyAccountsThatNeedTheUserAreListed() {
        fun imported(
            id: String,
            needsSignIn: Boolean = false,
            method: AccountAuthMethod = AccountAuthMethod.ACCESS_TOKEN,
            origin: AccountOrigin = AccountOrigin.CREATED,
        ) = ImportedAccount(
            id,
            id,
            ProviderType.APPLE,
            ImportOutcome.IMPORTED,
            AccountModel(id, id, ProviderType.APPLE, Instant.fromEpochSeconds(0), origin = origin, authMethod = method),
            needsSignIn,
            choice = null,
        )
        val all = listOf(
            imported("fine"),
            imported("broken"),
            imported("session", true, AccountAuthMethod.APPLE_ID_SIGN_IN),
            imported("key", method = AccountAuthMethod.KEY_FILE),
            imported("shared key", method = AccountAuthMethod.KEY_FILE, origin = AccountOrigin.IMPORTED),
        )

        fun reasons(failed: Set<String>?, canSignIn: Boolean) =
            accountsToFix(all, setOf("session"), failed, canSignIn).associate { it.account.id to it.reason }
        assertEquals(mapOf("session" to AccountToFix.Reason.SIGN_IN), reasons(failed = null, canSignIn = true))
        assertEquals(
            mapOf(
                "broken" to AccountToFix.Reason.RECONNECT,
                "session" to AccountToFix.Reason.LATER,
                "key" to AccountToFix.Reason.LATER,
                "shared key" to AccountToFix.Reason.RECONNECT,
            ),
            reasons(failed = setOf("broken", "key", "shared key"), canSignIn = false),
        )
    }
}
