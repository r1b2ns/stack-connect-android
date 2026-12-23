package one.zerosixteen.stackconnect.core.backup

import io.github.r1b2ns.stackcore.ExportFileException
import one.zerosixteen.stackconnect.core.backup.transfer.AccountAvailability
import one.zerosixteen.stackconnect.core.backup.transfer.CredentialCheck
import one.zerosixteen.stackconnect.core.backup.transfer.CredentialValidator
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository

sealed interface BackupOpening {
    class Opened(val preview: BackupPreview) : BackupOpening

    data object PasswordRequired : BackupOpening

    /** Or the file is damaged: they look the same. */
    data object WrongPassword : BackupOpening

    /** The file of one account: `AccountImporter` takes it. */
    data object AccountExport : BackupOpening

    /** The app has to be updated first. */
    data object NewerVersion : BackupOpening

    data object Unreadable : BackupOpening
}

/** Opens a backup and compares it with this device. Writes nothing. */
class BackupReader(
    private val accounts: AccountRepository,
    private val validator: CredentialValidator,
    private val container: ExportContainer,
    private val availability: AccountAvailability,
) {
    /**
     * Call it without a password first: a file without one opens at once.
     *
     * @param fileName tells the file of one account, which always has a password, before asking for it
     */
    suspend fun open(file: ByteArray, password: String = "", fileName: String? = null): BackupOpening {
        if (fileName?.endsWith(ACCOUNT_EXTENSION, ignoreCase = true) == true) return BackupOpening.AccountExport
        return try {
            read(container.open(file, password))
        } catch (_: ExportFileException.InvalidPassword) {
            if (password.isEmpty()) BackupOpening.PasswordRequired else BackupOpening.WrongPassword
        } catch (_: ExportFileException.UnsupportedVersion) {
            // Only a newer app writes a newer container.
            BackupOpening.NewerVersion
        } catch (_: ExportFileException) {
            BackupOpening.Unreadable
        }
    }

    private suspend fun read(content: ByteArray): BackupOpening = when (val decoded = BackupPayload.decode(content)) {
        is BackupPayload.Decoded.Backup -> BackupOpening.Opened(preview(decoded.payload))
        BackupPayload.Decoded.AccountExport -> BackupOpening.AccountExport
        is BackupPayload.Decoded.NewerSchema -> BackupOpening.NewerVersion
        BackupPayload.Decoded.Unreadable -> BackupOpening.Unreadable
    }

    private suspend fun preview(payload: BackupPayload): BackupPreview {
        val stored = accounts.all()
        val (available, hidden) = payload.sections.accounts
            .orEmpty()
            .partition { availability.canAdd(it.account.providerType) }
        val compared = available.map { entry -> compare(entry, stored.filter { it.providerType == entry.account.providerType }) }
        return BackupPreview(payload, compared, hidden.size)
    }

    private suspend fun compare(entry: BackupAccountEntry, stored: List<AccountModel>): PreviewAccount {
        val account = entry.account
        if (entry.needsSignIn) {
            // Nothing else to compare.
            val same = stored.firstOrNull { it.authMethod == account.authMethod && it.name == account.name }
            return PreviewAccount(entry, same, isUnusable = false)
        }
        val check = entry.credentials?.let { validator.check(it, account.providerType, account.name, stored, allowsCodeHosts = true) }
        return PreviewAccount(
            entry = entry,
            existing = (check as? CredentialCheck.Duplicate)?.account,
            isUnusable = check == null || check is CredentialCheck.Invalid,
        )
    }

    private companion object {
        const val ACCOUNT_EXTENSION = ".scexport"
    }
}
