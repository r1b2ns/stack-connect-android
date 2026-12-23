package one.zerosixteen.stackconnect.feature.accounts.wizard

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.backup.transfer.AccountFileOpening
import one.zerosixteen.stackconnect.core.backup.transfer.AccountImport
import one.zerosixteen.stackconnect.core.backup.transfer.AccountImportOptions
import one.zerosixteen.stackconnect.core.backup.transfer.AccountImporter
import one.zerosixteen.stackconnect.core.backup.transfer.OpenedAccountFile
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_choose_a_file
import one.zerosixteen.stackconnect.core.resources.android_enter_the_file_password
import one.zerosixteen.stackconnect.core.resources.failed_to_read_file
import one.zerosixteen.stackconnect.core.resources.file
import one.zerosixteen.stackconnect.core.resources.stored
import one.zerosixteen.stackconnect.core.resources.the_key_in_this_devices_keychain
import one.zerosixteen.stackconnect.core.resources.this_isnt_a_stackconnect_export_file
import one.zerosixteen.stackconnect.feature.accounts.platform.ChosenFile

/** A `.scexport` file: an account of another device, or a new file for one that ended. */
internal class FileConnector(private val importer: AccountImporter, private val reconnecting: AccountModel? = null) : AccountConnector {
    val password = TextFieldState()

    /** `null` before one is chosen. */
    val fileName: StateFlow<String?> get() = name
    private val name = MutableStateFlow<String?>(null)
    private var content: ByteArray? = null
    private var opened: OpenedAccountFile? = null

    val provider: ProviderType? get() = opened?.provider

    override val hasInput: Boolean get() = name.value != null || password.text.isNotEmpty()

    override val suggestedName: String? get() = opened?.name

    /** `null` when the file can be used. */
    suspend fun choose(file: ChosenFile): StepResult.Refused? {
        val chosen = file.name()
        val extension = chosen.substringAfterLast('.', "").lowercase()
        // Some storage apps leave the extension out.
        if (extension.isNotEmpty() && extension != EXTENSION) {
            return problem(
                UiText.of(Res.string.this_isnt_a_stackconnect_export_file),
                WizardField.FILE,
                AnalyticsErrorCategory.INVALID_FILE,
            )
        }
        val bytes = file.read(MAX_BYTES)
            ?: return problem(UiText.of(Res.string.failed_to_read_file), WizardField.FILE, AnalyticsErrorCategory.INVALID_FILE)
        opened = null
        content = bytes
        name.value = chosen
        return null
    }

    override suspend fun check(): StepResult {
        val file = content ?: return problem(UiText.of(Res.string.android_choose_a_file), WizardField.FILE)
        if (password.text.isEmpty()) return problem(UiText.of(Res.string.android_enter_the_file_password), WizardField.FILE_PASSWORD)
        val options = AccountImportOptions(
            customName = reconnecting?.name,
            expectedProvider = reconnecting?.providerType,
            replacingAccountId = reconnecting?.id,
        )
        return when (val opening = importer.open(file, password.text.toString(), options)) {
            is AccountFileOpening.Refused -> {
                refusal(opening.rejection)
            }

            is AccountFileOpening.Opened -> {
                opened = opening.file
                if (reconnecting == null) StepResult.Next else import(opening.file, options)
            }
        }
    }

    override suspend fun save(input: ReviewInput): StepResult =
        import(checkNotNull(opened), AccountImportOptions(customName = input.name))

    private suspend fun import(file: OpenedAccountFile, options: AccountImportOptions): StepResult =
        when (val import = importer.import(file, options)) {
            is AccountImport.Imported -> StepResult.Saved(listOf(import.account.name))
            is AccountImport.Rejected -> refusal(import)
        }

    private fun refusal(rejection: AccountImport.Rejected): StepResult = when (rejection.reason) {
        AccountImport.Reason.WRONG_PASSWORD -> {
            problem(rejection.message, WizardField.FILE_PASSWORD, AnalyticsErrorCategory.WRONG_PASSWORD)
        }

        AccountImport.Reason.INVALID_FILE, AccountImport.Reason.WRONG_PROVIDER -> {
            problem(rejection.message, WizardField.FILE, AnalyticsErrorCategory.INVALID_FILE)
        }

        AccountImport.Reason.DUPLICATE -> {
            problem(rejection.message, category = AnalyticsErrorCategory.DUPLICATE)
        }

        AccountImport.Reason.STORAGE -> {
            problem(rejection.message, category = AnalyticsErrorCategory.STORAGE)
        }

        AccountImport.Reason.UNKNOWN -> {
            problem(rejection.message, category = AnalyticsErrorCategory.UNKNOWN)
        }
    }

    override fun review(selected: Set<String>): List<ReviewRow> = listOf(
        ReviewRow(UiText.of(Res.string.file), UiText.Plain(name.value.orEmpty())),
        ReviewRow(UiText.of(Res.string.stored), UiText.of(Res.string.the_key_in_this_devices_keychain)),
    )

    override fun clear() {
        password.clearText()
        content = null
        opened = null
        name.value = null
    }

    private companion object {
        const val EXTENSION = "scexport"

        /** A real one has a few kilobytes. */
        const val MAX_BYTES = 5 * 1024 * 1024
    }
}
