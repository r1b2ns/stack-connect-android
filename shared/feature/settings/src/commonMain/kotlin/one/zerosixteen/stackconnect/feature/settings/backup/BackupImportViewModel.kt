package one.zerosixteen.stackconnect.feature.settings.backup

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsResult
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.UserPropertySetter
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.countBucket
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsUserProperty
import one.zerosixteen.stackconnect.core.backup.BackupDataItem
import one.zerosixteen.stackconnect.core.backup.BackupImportEvent
import one.zerosixteen.stackconnect.core.backup.BackupImportReport
import one.zerosixteen.stackconnect.core.backup.BackupImportSelection
import one.zerosixteen.stackconnect.core.backup.BackupImportStep
import one.zerosixteen.stackconnect.core.backup.BackupOpening
import one.zerosixteen.stackconnect.core.backup.BackupPreview
import one.zerosixteen.stackconnect.core.backup.BackupReader
import one.zerosixteen.stackconnect.core.backup.BackupRestorer
import one.zerosixteen.stackconnect.core.backup.ConflictChoice
import one.zerosixteen.stackconnect.core.backup.ImportOutcome
import one.zerosixteen.stackconnect.core.backup.OnboardingBackupStore
import one.zerosixteen.stackconnect.core.files.ChosenFile
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.navigation.AccountFileInbox
import one.zerosixteen.stackconnect.core.navigation.BackupSource
import one.zerosixteen.stackconnect.core.resources.action
import one.zerosixteen.stackconnect.core.resources.after
import one.zerosixteen.stackconnect.core.resources.change
import one.zerosixteen.stackconnect.core.resources.file
import one.zerosixteen.stackconnect.core.resources.override
import one.zerosixteen.stackconnect.core.resources.waiting
import one.zerosixteen.stackconnect.core.sync.SyncService
import one.zerosixteen.stackconnect.core.sync.data.AccountAttention
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository

/** What the import needs beside the file. */
internal class BackupImportDependencies(
    val inbox: BackupInbox,
    val accountFiles: AccountFileInbox,
    val reader: BackupReader,
    val restorer: BackupRestorer,
    val sync: SyncService,
    val accounts: AccountRepository,
    val attention: AccountAttention,
    val flags: FeatureFlags,
    val userProperties: UserPropertySetter,
    val onboarding: OnboardingBackupStore,
    /** The import goes on when its screen is gone: half of one is worse than none. */
    val applicationScope: CoroutineScope,
)

internal class BackupImportViewModel(
    private val source: BackupSource,
    private val dependencies: BackupImportDependencies,
    private val analytics: AnalyticsTracker,
) : ViewModel() {
    val password = TextFieldState()
    private val current = MutableStateFlow(BackupImportState())
    val state: StateFlow<BackupImportState> = current.asStateFlow()

    /** The file as it was read, until it opens. */
    private var content: ByteArray? = null
    private var checking: Job? = null

    init {
        dependencies.inbox.isImporting = true
        viewModelScope.launch {
            // One that comes in the middle of an import waits for the next.
            dependencies.inbox.waiting.filterNotNull().collect {
                if (current.value.phase in beforeOpening) dependencies.inbox.take()?.let { file -> read(file) }
            }
        }
    }

    override fun onCleared() {
        dependencies.inbox.isImporting = false
    }

    // The file

    fun onFileChosen(file: ChosenFile) {
        viewModelScope.launch { read(file) }
    }

    private suspend fun read(file: ChosenFile) {
        val name = file.name()
        password.clearText()
        current.update { BackupImportState(BackupImportPhase.OPENING, fileName = name) }
        var isTooLarge = false
        content = file.read(MAX_BACKUP_MEGABYTES * BYTES_IN_MEGABYTE) { isTooLarge = true }
        track(if (content == null) AnalyticsResult.FAILURE else AnalyticsResult.SUCCESS)
        when {
            isTooLarge -> refuse(BackupImportDialog.TOO_LARGE)
            content == null -> refuse(BackupImportDialog.UNREADABLE)
            else -> open(password = "")
        }
    }

    fun openWithPassword() {
        tap(AnalyticsButton.OPEN_BACKUP)
        val typed = password.text.toString()
        if (typed.isEmpty() || current.value.phase != BackupImportPhase.PASSWORD) return
        current.update { it.copy(phase = BackupImportPhase.OPENING, isPasswordWrong = false) }
        viewModelScope.launch { open(typed) }
    }

    private suspend fun open(password: String) {
        val bytes = content ?: return refuse(BackupImportDialog.UNREADABLE)
        when (val opening = dependencies.reader.open(bytes, password, current.value.fileName)) {
            is BackupOpening.Opened -> {
                content = null
                this.password.clearText()
                trackOpening(AnalyticsResult.SUCCESS, hasPassword = password.isNotEmpty())
                show(opening.preview)
            }

            // Not an error: now it is known that it has one.
            BackupOpening.PasswordRequired -> {
                current.update { it.copy(phase = BackupImportPhase.PASSWORD) }
            }

            BackupOpening.WrongPassword -> {
                trackOpening(AnalyticsResult.FAILURE, hasPassword = true, AnalyticsErrorCategory.WRONG_PASSWORD)
                current.update { it.copy(phase = BackupImportPhase.PASSWORD, isPasswordWrong = true) }
            }

            // Kept: the wizard may take it.
            BackupOpening.AccountExport -> {
                refuse(BackupImportDialog.ACCOUNT_EXPORT)
            }

            BackupOpening.NewerVersion -> {
                trackOpening(AnalyticsResult.FAILURE, password.isNotEmpty(), AnalyticsErrorCategory.UNSUPPORTED_VERSION)
                refuse(BackupImportDialog.NEWER_VERSION)
            }

            BackupOpening.Unreadable -> {
                trackOpening(AnalyticsResult.FAILURE, password.isNotEmpty(), AnalyticsErrorCategory.INVALID_FILE)
                refuse(BackupImportDialog.UNREADABLE)
            }
        }
    }

    private fun refuse(dialog: BackupImportDialog) = current.update { it.copy(phase = BackupImportPhase.PICK, dialog = dialog) }

    fun askForgotPassword() {
        tap(AnalyticsButton.FORGOT_BACKUP_PASSWORD)
        current.update { it.copy(dialog = BackupImportDialog.FORGOT_PASSWORD) }
    }

    fun closeDialog() {
        if (current.value.dialog == BackupImportDialog.ACCOUNT_EXPORT) content = null
        current.update { it.copy(dialog = null) }
    }

    /** Gives the file of one account to the wizard. */
    fun handOverAccountFile() {
        tap(AnalyticsButton.IMPORT_ACCOUNT_FILE)
        content?.let { dependencies.accountFiles.put(AccountFileInbox.AccountFile(current.value.fileName, it)) }
        closeDialog()
    }

    /** Leaves the password. */
    fun backToPick() {
        if (current.value.phase == BackupImportPhase.PASSWORD) trackOpening(AnalyticsResult.CANCELLED, hasPassword = true)
        content = null
        password.clearText()
        current.value = BackupImportState()
    }

    // What to import

    private fun show(preview: BackupPreview) = current.update {
        val shown = it.copy(phase = BackupImportPhase.PREVIEW, preview = preview)
        shown.copy(selection = BackupImportSelection(shown.usableAccounts, dataItems = preview.dataItems.toSet()))
    }

    fun toggleAccount(fileId: String) {
        if (fileId in current.value.usableAccounts) select { it.copy(accountIds = it.accountIds.toggled(fileId)) }
    }

    fun selectAllAccounts(isOn: Boolean) {
        tap(if (isOn) AnalyticsButton.SELECT_ALL else AnalyticsButton.SELECT_NONE, AnalyticsScreen.BACKUP_IMPORT_PREVIEW)
        val all = if (isOn) current.value.usableAccounts else emptySet()
        select { it.copy(accountIds = all) }
    }

    fun choose(fileId: String, choice: ConflictChoice) {
        val details = mapOf(AnalyticsParameterKey.CONFLICT_CHOICE to choice.raw.analytics)
        val event = AnalyticsEvent.buttonTap(AnalyticsButton.BACKUP_CONFLICT_CHOICE, AnalyticsScreen.BACKUP_IMPORT_PREVIEW, details)
        analytics.track(event)
        select { it.copy(choices = it.choices + (fileId to choice)) }
    }

    fun toggleData(item: BackupDataItem) = select { it.copy(dataItems = it.dataItems.toggled(item)) }

    private fun select(change: (BackupImportSelection) -> BackupImportSelection) =
        current.update { it.copy(selection = change(it.selection)) }

    // The import

    fun import() {
        tap(AnalyticsButton.CONFIRM_IMPORT, AnalyticsScreen.BACKUP_IMPORT_PREVIEW)
        run()
    }

    fun retry() {
        tap(AnalyticsButton.TRY_AGAIN, AnalyticsScreen.BACKUP_IMPORT_RESULT)
        run()
    }

    fun backToSelection() {
        tap(AnalyticsButton.BACK, AnalyticsScreen.BACKUP_IMPORT_RESULT)
        current.update { it.copy(phase = BackupImportPhase.PREVIEW, run = null) }
    }

    private fun run() {
        val state = current.value
        val preview = state.preview
        if (preview == null || state.itemCount == 0 || state.phase == BackupImportPhase.RUNNING) return
        val steps = RunProgress(BackupImportStep.of(state.selection, preview))
        val run = BackupImportRun(steps, accountCount = state.selection.accountIds.size)
        current.update { it.copy(phase = BackupImportPhase.RUNNING, run = run) }
        dependencies.applicationScope.launch {
            var sync: Job? = null
            val report = paced<BackupImportEvent, BackupImportReport>(
                isEnd = { it is BackupImportEvent.Finished || it is BackupImportEvent.AccountFinished },
                show = { event -> current.update { it.copy(run = it.run?.after(event)) } },
            ) { report ->
                val result = dependencies.restorer.restore(preview, state.selection, report)
                if (!result.stoppedWithoutChanges) {
                    report(BackupImportEvent.Started(BackupImportStep.FINISHING))
                    sync = dependencies.sync.syncAgain()
                    report(BackupImportEvent.Finished(BackupImportStep.FINISHING, hasSucceeded = true))
                }
                result
            }
            dependencies.onboarding.add(report)
            finish(report, sync)
        }
    }

    private fun finish(report: BackupImportReport, sync: Job?) {
        track(report)
        report.restoredProfile?.let { dependencies.userProperties.setUserProperties(mapOf(AnalyticsUserProperty.USER_PROFILE to it)) }
        if (report.stoppedWithoutChanges) {
            current.update { it.copy(phase = BackupImportPhase.STOPPED, run = null) }
            return
        }
        // The keys of the file are not needed any more.
        current.update { it.copy(phase = BackupImportPhase.DONE, run = null, preview = null, report = report) }
        check(report, sync)
    }

    /** For as long as the result shows: an account that was fixed leaves the list. */
    private fun check(report: BackupImportReport, sync: Job?) {
        val imported = report.accounts.filter { it.outcome == ImportOutcome.IMPORTED }
        if (imported.isEmpty()) return
        val hasSynced = flow {
            emit(false)
            sync?.join()
            emit(true)
        }
        checking?.cancel()
        checking = viewModelScope.launch {
            combine(
                dependencies.attention.accountIds,
                dependencies.accounts.syncMetadata,
                hasSynced,
                dependencies.flags.changes.map { it.isEnabled(FeatureFlag.APPLE_ID_SIGN_IN) },
            ) { attention, syncs, isChecked, canSignInToApple ->
                val failed = syncs.filterValues { it.lastError != null }.keys.takeIf { isChecked }
                accountsToFix(imported, attention, failed, canSignInToApple) to !isChecked
            }.collect { (attention, isChecking) ->
                current.update { it.copy(attention = attention, isCheckingAccounts = isChecking) }
            }
        }
    }

    // Analytics

    fun tap(button: AnalyticsButton, screen: AnalyticsScreen = AnalyticsScreen.BACKUP_IMPORT) =
        analytics.track(AnalyticsEvent.buttonTap(button, screen))

    fun onPickCancelled() = track(AnalyticsResult.CANCELLED)

    private fun track(result: AnalyticsResult) {
        val details = if (result == AnalyticsResult.FAILURE) {
            mapOf(AnalyticsParameterKey.ERROR_CATEGORY to AnalyticsErrorCategory.UNKNOWN.value.analytics)
        } else {
            emptyMap()
        }
        analytics.track(AnalyticsEvent.action(AnalyticsAction.PICK_BACKUP_FILE, result, AnalyticsScreen.BACKUP_IMPORT, details))
    }

    private fun trackOpening(result: AnalyticsResult, hasPassword: Boolean, category: AnalyticsErrorCategory? = null) {
        val details = buildMap {
            put(AnalyticsParameterKey.SOURCE, source.value.analytics)
            put(AnalyticsParameterKey.PASSWORD, (if (hasPassword) "yes" else "no").analytics)
            if (category != null) put(AnalyticsParameterKey.ERROR_CATEGORY, category.value.analytics)
        }
        analytics.track(AnalyticsEvent.action(AnalyticsAction.IMPORT_BACKUP, result, AnalyticsScreen.BACKUP_IMPORT, details))
    }

    private fun track(report: BackupImportReport) {
        val result = if (report.stoppedWithoutChanges) AnalyticsResult.FAILURE else AnalyticsResult.SUCCESS
        val details = buildMap {
            put(AnalyticsParameterKey.IMPORTED_BUCKET, countBucket(report.importedCount).value.analytics)
            put(AnalyticsParameterKey.FAILED_BUCKET, countBucket(report.failedCount).value.analytics)
            put(AnalyticsParameterKey.CONFLICT_CHOICE, report.conflictChoice.analytics)
            if (report.stoppedWithoutChanges) {
                put(AnalyticsParameterKey.ERROR_CATEGORY, AnalyticsErrorCategory.STORAGE.value.analytics)
            }
        }
        val event = AnalyticsEvent.action(AnalyticsAction.IMPORT_BACKUP_RESULT, result, AnalyticsScreen.BACKUP_IMPORT_RESULT, details)
        analytics.track(event)
    }

    private companion object {
        const val BYTES_IN_MEGABYTE = 1024 * 1024

        val beforeOpening = setOf(BackupImportPhase.PICK, BackupImportPhase.PASSWORD)
    }
}
