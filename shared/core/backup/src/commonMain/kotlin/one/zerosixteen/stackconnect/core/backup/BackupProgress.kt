package one.zerosixteen.stackconnect.core.backup

/** The steps of an export, in order. Only those of the selection run. */
enum class BackupExportStep {
    ACCOUNTS,
    PROJECTS,
    HOME,
    FAVORITES,
    PUSH,
    AUTHENTICATOR,
    PREFERENCES,
    ENCRYPTING,

    /** Of the screen, which writes the file where the user says. */
    SAVING,
    ;

    companion object {
        fun of(selection: BackupSelection): List<BackupExportStep> = entries.filter { step ->
            when (step) {
                ACCOUNTS -> selection.hasAccounts
                ENCRYPTING, SAVING -> true
                else -> BackupDataItem.valueOf(step.name) in selection.dataItems
            }
        }
    }
}

sealed interface BackupExportEvent {
    data class Started(val step: BackupExportStep) : BackupExportEvent

    /** @param count what the step read: accounts, projects, codes… */
    data class Finished(val step: BackupExportStep, val count: Int = 0) : BackupExportEvent
}

/** The steps of an import, in order: the accounts first, the rest points at them. */
enum class BackupImportStep {
    PREPARING,
    ACCOUNTS,
    FAVORITES,
    PROJECTS,
    HOME,
    PUSH,
    AUTHENTICATOR,
    PREFERENCES,

    /** Of the result screen: the push settings are sent and the accounts sync. */
    FINISHING,
    ;

    internal val dataItem: BackupDataItem? get() = BackupDataItem.entries.firstOrNull { it.name == name }

    companion object {
        fun of(selection: BackupImportSelection, preview: BackupPreview): List<BackupImportStep> = entries.filter { step ->
            when (step) {
                PREPARING, FINISHING -> true
                ACCOUNTS -> selection.accountIds.isNotEmpty()
                else -> step.dataItem.let { it in selection.dataItems && it in preview.dataItems }
            }
        }
    }
}

sealed interface BackupImportEvent {
    data class Started(val step: BackupImportStep) : BackupImportEvent

    /** @param hasSucceeded `false` when a part of it could not be written */
    data class Finished(val step: BackupImportStep, val hasSucceeded: Boolean) : BackupImportEvent

    /** @param fileId the account's id in the file */
    data class AccountStarted(val fileId: String) : BackupImportEvent

    data class AccountFinished(val account: ImportedAccount) : BackupImportEvent
}
