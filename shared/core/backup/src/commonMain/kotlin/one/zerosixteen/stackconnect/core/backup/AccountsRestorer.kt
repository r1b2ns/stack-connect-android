package one.zerosixteen.stackconnect.core.backup

import one.zerosixteen.stackconnect.core.backup.transfer.CredentialCheck
import one.zerosixteen.stackconnect.core.backup.transfer.CredentialValidator
import one.zerosixteen.stackconnect.core.backup.transfer.ValidatedCredentials
import one.zerosixteen.stackconnect.core.backup.transfer.add
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountRole
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import java.util.UUID

internal class AccountsRestorer(
    private val accounts: AccountRepository,
    private val validator: CredentialValidator,
    private val restored: RestoredAccounts,
) {
    suspend fun restore(
        preview: BackupPreview,
        selection: BackupImportSelection,
        run: RestoreRun,
        progress: (BackupImportEvent) -> Unit,
    ) {
        progress(BackupImportEvent.Started(BackupImportStep.PREPARING))
        val stored = accounts.all().associateByTo(mutableMapOf()) { it.id }
        progress(BackupImportEvent.Finished(BackupImportStep.PREPARING, hasSucceeded = true))
        // Also for those not selected: what the file has about them points at the account here.
        preview.accounts.forEach { account -> account.existing?.let { run.accountIds[account.fileId] = it.id } }

        val selected = preview.accounts.filter { it.fileId in selection.accountIds }
        if (selected.isNotEmpty()) progress(BackupImportEvent.Started(BackupImportStep.ACCOUNTS))
        for (account in selected) {
            progress(BackupImportEvent.AccountStarted(account.fileId))
            val choice = if (account.isAlreadyHere) selection.choice(account.fileId) else null
            val result = restore(account, choice, stored.values, run)
            if (result.outcome == ImportOutcome.IMPORTED && result.account != null) stored[result.account.id] = result.account
            run.report = run.report.copy(accounts = run.report.accounts + result)
            progress(BackupImportEvent.AccountFinished(result))
        }
        run.localAccountIds = stored.keys.toSet()
        if (selected.isNotEmpty()) {
            val hasSucceeded = run.report.accounts.none { it.outcome.isFailure }
            progress(BackupImportEvent.Finished(BackupImportStep.ACCOUNTS, hasSucceeded))
        }
    }

    private suspend fun restore(
        preview: PreviewAccount,
        choice: ConflictChoice?,
        stored: Collection<AccountModel>,
        run: RestoreRun,
    ): ImportedAccount {
        fun ended(outcome: ImportOutcome, account: AccountModel? = null) = ImportedAccount(
            fileId = preview.fileId,
            name = account?.name ?: preview.entry.account.name,
            provider = preview.entry.account.providerType,
            outcome = outcome,
            account = account,
            needsSignIn = preview.entry.needsSignIn,
            choice = choice,
        )
        if (choice == ConflictChoice.SKIP) return ended(ImportOutcome.SKIPPED, preview.existing)

        val account = target(preview, choice, stored)
        val credentials = credentials(preview.entry, account, choice, stored)
        val needsSignIn = preview.entry.needsSignIn
        if (preview.isUnusable || (credentials == null && !needsSignIn)) return ended(ImportOutcome.INVALID_CREDENTIALS)
        val saved = if (credentials == null) accounts.update(account) else accounts.add(account, credentials)
        if (!run.count(saved)) return ended(ImportOutcome.STORAGE_FAILED)
        run.accountIds[preview.fileId] = account.id
        restored.record(account.id)
        return ended(ImportOutcome.IMPORTED, account)
    }

    private fun target(preview: PreviewAccount, choice: ConflictChoice?, stored: Collection<AccountModel>): AccountModel {
        val file = preview.entry.account.toModel()
        return when (choice) {
            // Its id, and so its data, and what only this device knows.
            ConflictChoice.REPLACE -> preview.existing?.let {
                file.copy(
                    id = it.id,
                    createdAt = it.createdAt,
                    hasPendingAgreements = it.hasPendingAgreements,
                    pendingAgreementsDetectedAt = it.pendingAgreementsDetectedAt,
                )
            } ?: file

            ConflictChoice.KEEP_BOTH -> file.copy(
                id = newId(),
                name = copyName(file.name, stored.filter { it.providerType == file.providerType }.mapTo(mutableSetOf()) { it.name }),
            )

            ConflictChoice.SKIP, null -> if (stored.any { it.id == file.id }) file.copy(id = newId()) else file
        }
    }

    /** The user already decided about an account that is here: then only the shape counts. */
    private suspend fun credentials(
        entry: BackupAccountEntry,
        account: AccountModel,
        choice: ConflictChoice?,
        stored: Collection<AccountModel>,
    ): ValidatedCredentials? {
        val values = entry.credentials.takeIf { !entry.needsSignIn } ?: return null
        val others = if (choice == null) stored.filter { it.providerType == account.providerType } else emptyList()
        val check = validator.check(values, account.providerType, account.name, others, allowsCodeHosts = true)
        return (check as? CredentialCheck.Valid)?.credentials
    }

    private fun newId() = UUID.randomUUID().toString().uppercase()

    companion object {
        /** "Northwind (2)", or the next number that is free. */
        fun copyName(name: String, taken: Set<String>): String =
            generateSequence(2) { it + 1 }.map { "$name ($it)" }.first { it !in taken }
    }
}

private fun BackupAccount.toModel() = AccountModel(
    id = id,
    name = name,
    providerType = providerType,
    createdAt = createdAt,
    rules = rules,
    origin = origin,
    role = if (providerType == ProviderType.GOOGLE_PLAY) AccountRole.UNSPECIFIED else role,
    expirationDate = expirationDate,
    appsBundles = appsBundles,
    googlePlayDeveloperId = googlePlayDeveloperId,
    authMethod = authMethod,
)
