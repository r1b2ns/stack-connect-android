package one.zerosixteen.stackconnect.core.backup

import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.ProviderType

enum class ImportOutcome {
    IMPORTED,

    /** Left as it is, because the user chose so. */
    SKIPPED,
    INVALID_CREDENTIALS,
    STORAGE_FAILED,
    ;

    val isFailure: Boolean get() = this == INVALID_CREDENTIALS || this == STORAGE_FAILED
}

/**
 * @param account the account here: the one imported, or the one it was skipped for
 * @param choice what was done about an account already here, `null` for a new one
 */
data class ImportedAccount(
    val fileId: String,
    val name: String,
    val provider: ProviderType,
    val outcome: ImportOutcome,
    val account: AccountModel?,
    val needsSignIn: Boolean,
    val choice: ConflictChoice?,
)

data class ImportedData(val item: BackupDataItem, val outcome: ImportOutcome)

/** What an import did with everything that was selected, and what it had to leave out. */
data class BackupImportReport(
    val accounts: List<ImportedAccount> = emptyList(),
    val data: List<ImportedData> = emptyList(),
    /** Items of projects whose account is not here: kept, shown as unavailable. */
    val unavailableProjectItems: Int = 0,
    /** Widgets of an account that is not here. */
    val droppedWidgets: Int = 0,
    val droppedWatchedRepositories: Int = 0,
    /** The backup had the app lock on, but this device has no screen lock. */
    val appLockNotApplied: Boolean = false,
    val turnedOnAppLock: Boolean = false,
    val importedProjectIds: List<String> = emptyList(),
    /** Push settings wait in `CacheTypes.backupPendingPush` for the push feature to make their hooks again. */
    val hasPendingPush: Boolean = false,
    val restoredProfile: String? = null,
    /** Nothing at all was written, because this device refused. */
    val stoppedWithoutChanges: Boolean = false,
) {
    val importedCount: Int get() = outcomes.count { it == ImportOutcome.IMPORTED }
    val failedCount: Int get() = outcomes.count { it.isFailure }
    val totalCount: Int get() = outcomes.size

    /** For analytics. */
    val conflictChoice: String
        get() {
            val choices = accounts.mapNotNull { it.choice }.distinct()
            return if (choices.size > 1) "mixed" else choices.firstOrNull()?.raw ?: "none"
        }

    private val outcomes: List<ImportOutcome> get() = accounts.map { it.outcome } + data.map { it.outcome }
}
