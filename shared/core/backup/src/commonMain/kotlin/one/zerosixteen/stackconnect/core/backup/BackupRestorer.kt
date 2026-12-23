package one.zerosixteen.stackconnect.core.backup

import one.zerosixteen.stackconnect.core.backup.transfer.CredentialValidator
import kotlin.time.Clock

/**
 * Writes what the user selected of a backup. It never deletes what the file does not have, and one part that fails does
 * not stop the others: the report tells how each ended. The accounts of the file get their id here first, and everything
 * else follows them.
 *
 * Run it in the application's scope. After it, sync the accounts: `SyncService.syncAgain`.
 */
class BackupRestorer(
    stores: BackupStores,
    validator: CredentialValidator,
    restored: RestoredAccounts,
    host: BackupHost,
    clock: Clock,
) {
    private val accounts = AccountsRestorer(stores.accounts, validator, restored)
    private val projects = ProjectsRestorer(stores)
    private val marks = MarksRestorer(stores, clock)
    private val settings = SettingsRestorer(stores, host)

    suspend fun restore(
        preview: BackupPreview,
        selection: BackupImportSelection,
        progress: (BackupImportEvent) -> Unit = {},
    ): BackupImportReport {
        val run = RestoreRun()
        accounts.restore(preview, selection, run, progress)
        val items = preview.dataItems.filter { it in selection.dataItems }
        // This device refused every account: leave it exactly as it was.
        if (run.storageFailures > 0 && run.writes == 0) {
            val failed = items.map { ImportedData(it, ImportOutcome.STORAGE_FAILED) }
            return run.report.copy(data = failed, stoppedWithoutChanges = true)
        }
        // It travels with every backup, whatever was selected.
        preview.payload.knownProfile?.let { settings.restoreProfile(it, run) }

        val results = BackupImportStep.entries.mapNotNull { step ->
            val item = step.dataItem?.takeIf { it in items } ?: return@mapNotNull null
            progress(BackupImportEvent.Started(step))
            val hasSucceeded = restore(item, preview.payload.sections, run)
            progress(BackupImportEvent.Finished(step, hasSucceeded))
            ImportedData(item, if (hasSucceeded) ImportOutcome.IMPORTED else ImportOutcome.STORAGE_FAILED)
        }
        val report = run.report.copy(data = results.sortedBy { it.item })
        return report.copy(stoppedWithoutChanges = run.writes == 0 && run.storageFailures > 0)
    }

    private suspend fun restore(item: BackupDataItem, sections: BackupSections, run: RestoreRun): Boolean = when (item) {
        BackupDataItem.PROJECTS -> sections.projects?.let { projects.restore(it, run) }
        BackupDataItem.HOME -> sections.home?.let { settings.restoreHome(it, run) }
        BackupDataItem.FAVORITES -> marks.restore(sections, run)
        BackupDataItem.PUSH -> sections.push?.let { settings.restorePush(it, run) }
        BackupDataItem.AUTHENTICATOR -> sections.authenticator?.let { settings.restoreCodes(it, run) }
        BackupDataItem.PREFERENCES -> sections.preferences?.let { settings.restorePreferences(it, run) }
    } ?: true
}
