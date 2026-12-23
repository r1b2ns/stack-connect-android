package one.zerosixteen.stackconnect.feature.settings.backup

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.filterNotNull
import one.zerosixteen.stackconnect.core.backup.BackupImportEvent
import one.zerosixteen.stackconnect.core.backup.BackupImportReport
import one.zerosixteen.stackconnect.core.backup.BackupImportSelection
import one.zerosixteen.stackconnect.core.backup.BackupImportStep
import one.zerosixteen.stackconnect.core.backup.BackupPreview
import one.zerosixteen.stackconnect.core.backup.ImportOutcome
import one.zerosixteen.stackconnect.core.backup.ImportedAccount
import one.zerosixteen.stackconnect.core.model.AccountAuthMethod
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountOrigin
import one.zerosixteen.stackconnect.core.resources.finished
import one.zerosixteen.stackconnect.core.resources.imported
import one.zerosixteen.stackconnect.core.resources.started

/** The import, from the file to what it did. The preview holds secrets: only in memory, never saved with the screen. */
@Immutable
internal data class BackupImportState(
    val phase: BackupImportPhase = BackupImportPhase.PICK,
    val dialog: BackupImportDialog? = null,
    val fileName: String = "",
    val isPasswordWrong: Boolean = false,
    val preview: BackupPreview? = null,
    val selection: BackupImportSelection = BackupImportSelection(),
    val run: BackupImportRun? = null,
    val report: BackupImportReport? = null,
    val attention: List<AccountToFix> = emptyList(),
    /** The accounts that came are syncing for the first time. */
    val isCheckingAccounts: Boolean = false,
) {
    val itemCount: Int get() = selection.accountIds.size + selection.dataItems.size
    val usableAccounts: Set<String>
        get() = preview
            ?.accounts
            .orEmpty()
            .filterNot { it.isUnusable }
            .mapTo(mutableSetOf()) { it.fileId }
}

internal enum class BackupImportPhase { PICK, OPENING, PASSWORD, PREVIEW, RUNNING, STOPPED, DONE }

/**
 * What a phone can hold in memory several times over while it opens the file, and the end of the road for a hostile one. A
 * project photo is a JPEG of 512 pixels: some 20 to 200 KB in the file and 400 KB at worst, so even 160 of the worst fit.
 */
internal const val MAX_BACKUP_MEGABYTES = 64

internal enum class BackupImportDialog {
    /** The file of one account, which the wizard imports. */
    ACCOUNT_EXPORT,
    UNREADABLE,
    TOO_LARGE,
    NEWER_VERSION,
    FORGOT_PASSWORD,
}

/** @param accounts by their id in the file: how each ended, `null` while it runs. The ones not there yet wait. */
@Immutable
internal data class BackupImportRun(
    val progress: RunProgress<BackupImportStep>,
    val accounts: Map<String, ImportedAccount?> = emptyMap(),
    val accountCount: Int = 0,
) {
    val finishedAccounts: List<ImportedAccount> get() = accounts.values.filterNotNull()

    /** From 1. */
    val accountNumber: Int get() = accounts.size.coerceIn(1, accountCount.coerceAtLeast(1))

    fun after(event: BackupImportEvent): BackupImportRun = when (event) {
        is BackupImportEvent.Started -> {
            copy(progress = progress.started(event.step))
        }

        is BackupImportEvent.Finished -> {
            copy(progress = progress.finished(event.step, hasWarning = !event.hasSucceeded))
        }

        is BackupImportEvent.AccountStarted -> {
            copy(accounts = accounts + (event.fileId to null))
        }

        is BackupImportEvent.AccountFinished -> {
            val all = accounts + (event.account.fileId to event.account)
            val done = all.values.count { it != null }.toFloat()
            copy(accounts = all, progress = progress.copy(fraction = done / accountCount.coerceAtLeast(1)))
        }
    }
}

/** An account that came over but does not work yet. */
@Immutable
internal data class AccountToFix(val account: AccountModel, val reason: Reason) {
    enum class Reason {
        SIGN_IN,
        RECONNECT,

        /** Nothing on this device can fix it now. */
        LATER,
    }
}

/**
 * The imported accounts that need the user.
 *
 * @param failed the ones whose sync ended with an error, `null` before the sync has ended
 */
internal fun accountsToFix(
    imported: List<ImportedAccount>,
    attention: Set<String>,
    failed: Set<String>?,
    canSignInToApple: Boolean,
): List<AccountToFix> = imported.filter { it.outcome == ImportOutcome.IMPORTED }.mapNotNull { result ->
    val account = result.account ?: return@mapNotNull null
    val reason = when {
        result.needsSignIn && account.id in attention -> AccountToFix.Reason.SIGN_IN
        account.id in attention || account.id in failed.orEmpty() -> AccountToFix.Reason.RECONNECT
        else -> return@mapNotNull null
    }
    val isPossible = when {
        account.origin == AccountOrigin.IMPORTED -> true

        // A key cannot be renewed: the wizard has nothing for it.
        account.authMethod == AccountAuthMethod.KEY_FILE -> false

        account.authMethod == AccountAuthMethod.APPLE_ID_SIGN_IN -> canSignInToApple

        else -> true
    }
    AccountToFix(account, if (isPossible) reason else AccountToFix.Reason.LATER)
}
