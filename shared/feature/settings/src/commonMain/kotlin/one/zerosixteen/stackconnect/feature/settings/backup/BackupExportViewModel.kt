package one.zerosixteen.stackconnect.feature.settings.backup

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsResult
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.countBucket
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.backup.BackupDataItem
import one.zerosixteen.stackconnect.core.backup.BackupExportEvent
import one.zerosixteen.stackconnect.core.backup.BackupExportStep
import one.zerosixteen.stackconnect.core.backup.BackupExporter
import one.zerosixteen.stackconnect.core.backup.BackupPayload
import one.zerosixteen.stackconnect.core.backup.BackupSelection
import one.zerosixteen.stackconnect.core.backup.ExportPassword
import one.zerosixteen.stackconnect.core.backup.transfer.TransferCredentialReader
import one.zerosixteen.stackconnect.core.backup.transfer.TransferCredentials
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.files.FileType
import one.zerosixteen.stackconnect.core.files.OutgoingFile
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.preferences.get
import one.zerosixteen.stackconnect.core.resources.action
import one.zerosixteen.stackconnect.core.resources.finished
import one.zerosixteen.stackconnect.core.resources.profiles
import one.zerosixteen.stackconnect.core.resources.read
import one.zerosixteen.stackconnect.core.resources.started
import one.zerosixteen.stackconnect.core.security.SecretClipboard
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import kotlin.time.Clock

@Immutable
internal data class BackupExportState(
    val isLoading: Boolean = true,
    val accounts: List<AccountModel> = emptyList(),
    val selectedAccounts: Set<String> = emptySet(),
    val dataItems: Set<BackupDataItem> = BackupDataItem.entries.toSet(),
    /** Goes with every backup, once the user has one. */
    val profile: String? = null,
    val isProtected: Boolean = true,
    /** To write down, `null` once the user typed another one. */
    val generatedPassword: String? = null,
    val dialog: BackupExportDialog? = null,
    val run: RunProgress<BackupExportStep>? = null,
    val done: BackupExportDone? = null,
) {
    val itemCount: Int get() = selectedAccounts.size + dataItems.size
    val areAllAccountsSelected: Boolean get() = selectedAccounts.size == accounts.size

    val selection: BackupSelection
        get() = BackupSelection(dataItems, selectedAccounts.isNotEmpty(), selectedAccounts.takeIf { it.isNotEmpty() })
}

@Immutable
internal sealed interface BackupExportDialog {
    /** Accounts without anything stored to connect with: they cannot go. */
    data class MissingCredentials(val accounts: List<AccountModel>) : BackupExportDialog

    data object Failed : BackupExportDialog

    /** The file is about to be lost. */
    data object NotSaved : BackupExportDialog
}

/** @param isSafe the file was saved, or given to another app */
@Immutable
internal data class BackupExportDone(
    val file: OutgoingFile,
    val accountCount: Int,
    val dataItems: Set<BackupDataItem>,
    val isProtected: Boolean,
    val isSaved: Boolean = false,
    val isSafe: Boolean = false,
)

internal class BackupPasswordFields {
    val password = TextFieldState()
    val confirmation = TextFieldState()

    val doMatch: Boolean get() = password.text.contentEquals(confirmation.text)

    fun set(password: String) {
        this.password.setTextAndPlaceCursorAtEnd(password)
        confirmation.setTextAndPlaceCursorAtEnd(password)
    }
}

internal class BackupExportViewModel(
    private val accounts: AccountRepository,
    private val credentials: TransferCredentialReader,
    private val exporter: BackupExporter,
    private val preferences: PreferenceStore,
    private val clipboard: SecretClipboard,
    private val clock: Clock,
    private val analytics: AnalyticsTracker,
) : ViewModel() {
    val fields = BackupPasswordFields()
    private val current = MutableStateFlow(BackupExportState())
    val state: StateFlow<BackupExportState> = current.asStateFlow()

    init {
        viewModelScope.launch {
            val all = accounts.all().sortedBy { it.name.lowercase() }
            val profile = preferences.get(PreferenceKeys.onboardingProfile).takeIf { it in BackupPayload.profiles }
            current.update { it.copy(isLoading = false, accounts = all, selectedAccounts = all.ids(), profile = profile) }
        }
    }

    /** Whether the file can be made as it is set now. */
    fun canExport(state: BackupExportState): Boolean =
        state.itemCount > 0 && (!state.isProtected || (fields.password.text.isNotEmpty() && fields.doMatch))

    fun toggleAccount(id: String) = current.update { it.copy(selectedAccounts = it.selectedAccounts.toggled(id)) }

    fun selectAllAccounts(isOn: Boolean) {
        tap(if (isOn) AnalyticsButton.SELECT_ALL else AnalyticsButton.SELECT_NONE)
        current.update { it.copy(selectedAccounts = if (isOn) it.accounts.ids() else emptySet()) }
    }

    fun toggleData(item: BackupDataItem) = current.update { it.copy(dataItems = it.dataItems.toggled(item)) }

    fun setProtected(isOn: Boolean) {
        val details = mapOf(AnalyticsParameterKey.ENABLED to isOn.analytics)
        analytics.track(AnalyticsEvent.buttonTap(AnalyticsButton.TOGGLE_BACKUP_PASSWORD, AnalyticsScreen.BACKUP_EXPORT, details))
        current.update { it.copy(isProtected = isOn) }
    }

    fun generatePassword() {
        tap(AnalyticsButton.GENERATE_PASSWORD)
        val password = ExportPassword.generate()
        fields.set(password)
        current.update { it.copy(generatedPassword = password) }
    }

    /** @return whether the screen has to say it: newer systems do. */
    fun copyPassword(): Boolean {
        tap(AnalyticsButton.COPY_PASSWORD)
        clipboard.copy(fields.password.text.toString(), SecretClipboard.CREDENTIAL_LIFETIME)
        return !clipboard.confirmsCopies
    }

    fun export() {
        tap(AnalyticsButton.EXPORT)
        val state = current.value
        if (state.run != null || !canExport(state)) return
        viewModelScope.launch {
            val missing = state.accounts.filter { it.id in state.selectedAccounts && credentials.read(it) is TransferCredentials.Missing }
            if (missing.isEmpty()) {
                run()
            } else {
                current.update { it.copy(dialog = BackupExportDialog.MissingCredentials(missing)) }
            }
        }
    }

    fun exportWithoutMissing() {
        tap(AnalyticsButton.EXPORT_WITHOUT_MISSING)
        val missing = (current.value.dialog as? BackupExportDialog.MissingCredentials)?.accounts ?: return
        current.update { it.copy(selectedAccounts = it.selectedAccounts - missing.ids(), dialog = null) }
        if (current.value.itemCount > 0) viewModelScope.launch { run() }
    }

    fun retry() {
        tap(AnalyticsButton.TRY_AGAIN)
        closeDialog()
        viewModelScope.launch { run() }
    }

    /** Cancels what the dialog asked about. */
    fun cancel() {
        tap(AnalyticsButton.CANCEL)
        if (current.value.dialog is BackupExportDialog.MissingCredentials) track(AnalyticsResult.CANCELLED)
        closeDialog()
    }

    fun closeDialog() = current.update { it.copy(dialog = null) }

    private suspend fun run() {
        val state = current.value
        // Where it is saved is decided after it exists.
        val steps = BackupExportStep.of(state.selection) - BackupExportStep.SAVING
        current.update { it.copy(run = RunProgress(steps), dialog = null) }
        val password = fields.password.text
            .toString()
            .takeIf { state.isProtected }
        val outcome = paced(isEnd = { it is BackupExportEvent.Finished }, show = ::show) { report ->
            exporter.export(state.selection, password, report)
        }
        when (outcome) {
            is Outcome.Success -> {
                val export = outcome.value
                track(AnalyticsResult.SUCCESS)
                val done = BackupExportDone(
                    OutgoingFile(export.file.name, export.file.bytes, FileType.BACKUP),
                    export.summary.exportedAccountIds.size,
                    state.dataItems,
                    state.isProtected,
                )
                current.update { it.copy(run = null, done = done) }
            }

            is Outcome.Failure -> {
                track(AnalyticsResult.FAILURE, outcome.error.category)
                current.update { it.copy(run = null, dialog = BackupExportDialog.Failed) }
            }
        }
    }

    private fun show(event: BackupExportEvent) = current.update {
        val run = when (event) {
            is BackupExportEvent.Started -> it.run?.started(event.step)
            is BackupExportEvent.Finished -> it.run?.finished(event.step)
        }
        it.copy(run = run)
    }

    /** Only a file the user has somewhere is the last backup. */
    fun onSaved() {
        current.update { it.copy(done = it.done?.copy(isSaved = true, isSafe = true)) }
        viewModelScope.launch { preferences.set(PreferenceKeys.backupLastExportAt, clock.now().toEpochMilliseconds()) }
    }

    /** Another app was asked to take it. Android does not say whether it did. */
    fun onShared() = current.update { it.copy(done = it.done?.copy(isSafe = true)) }

    /** @return whether the screen can close: a file nobody has yet is asked about first. */
    fun finish(): Boolean {
        val done = current.value.done ?: return true
        if (done.isSafe) return true
        current.update { it.copy(dialog = BackupExportDialog.NotSaved) }
        return false
    }

    fun tap(button: AnalyticsButton) = analytics.track(AnalyticsEvent.buttonTap(button, AnalyticsScreen.BACKUP_EXPORT))

    private fun track(result: AnalyticsResult, category: AnalyticsErrorCategory? = null) {
        val state = current.value
        val details = buildMap {
            put(AnalyticsParameterKey.PASSWORD, (if (state.isProtected) "yes" else "no").analytics)
            put(
                AnalyticsParameterKey.SECTIONS,
                state.selection.sectionKeys
                    .joinToString(",")
                    .analytics,
            )
            put(AnalyticsParameterKey.ACCOUNTS_BUCKET, countBucket(state.selectedAccounts.size).value.analytics)
            if (category != null) put(AnalyticsParameterKey.ERROR_CATEGORY, category.value.analytics)
        }
        analytics.track(AnalyticsEvent.action(AnalyticsAction.EXPORT_BACKUP, result, AnalyticsScreen.BACKUP_EXPORT, details))
    }

    private fun List<AccountModel>.ids(): Set<String> = mapTo(mutableSetOf()) { it.id }

    private val AppError.category: AnalyticsErrorCategory
        get() = when (this) {
            is AppError.Storage -> AnalyticsErrorCategory.STORAGE
            is AppError.Validation -> AnalyticsErrorCategory.VALIDATION
            else -> AnalyticsErrorCategory.UNKNOWN
        }
}

internal fun <T> Set<T>.toggled(item: T): Set<T> = if (item in this) this - item else this + item

/** The names of the sections in the file. */
private val BackupSelection.sectionKeys: List<String>
    get() = listOfNotNull("accounts".takeIf { hasAccounts }) + BackupDataItem.entries.filter { it in dataItems }.flatMap {
        when (it) {
            BackupDataItem.PROJECTS -> listOf("projects")
            BackupDataItem.HOME -> listOf("home")
            BackupDataItem.FAVORITES -> listOf("annotations", "codeRepositories")
            BackupDataItem.PUSH -> listOf("push")
            BackupDataItem.AUTHENTICATOR -> listOf("authenticator")
            BackupDataItem.PREFERENCES -> listOf("preferences")
        }
    }
