package one.zerosixteen.stackconnect.core.backup.transfer

import io.github.r1b2ns.stackcore.ExportFileException
import io.github.r1b2ns.stackcore.ScexportFile
import one.zerosixteen.stackconnect.core.backup.ExportContainer
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountOrigin
import one.zerosixteen.stackconnect.core.model.AccountPermission
import one.zerosixteen.stackconnect.core.model.AccountRole
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.AccountRules
import one.zerosixteen.stackconnect.core.model.GooglePlayDeveloperId
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.with
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.an_account_with_these_credentials
import one.zerosixteen.stackconnect.core.resources.failed_to_read_file
import one.zerosixteen.stackconnect.core.resources.failed_to_save_imported_account
import one.zerosixteen.stackconnect.core.resources.invalid_file_format_this_is_not_a
import one.zerosixteen.stackconnect.core.resources.invalid_json_format
import one.zerosixteen.stackconnect.core.resources.invalid_password_or_corrupted_file
import one.zerosixteen.stackconnect.core.resources.missing_or_invalid_credentials_field
import one.zerosixteen.stackconnect.core.resources.missing_or_invalid_name_field
import one.zerosixteen.stackconnect.core.resources.missing_or_invalid_providertype_field
import one.zerosixteen.stackconnect.core.resources.this_file_contains_a_account_but_this_is
import one.zerosixteen.stackconnect.core.resources.this_file_contains_an_account_type_that
import one.zerosixteen.stackconnect.core.resources.unsupported_file_version
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import java.util.UUID
import kotlin.time.Clock
import kotlin.time.Instant

sealed interface AccountImport {
    data class Imported(val account: AccountModel) : AccountImport

    /** Nothing was saved. [reason] is for analytics, [message] for the user. */
    data class Rejected(val reason: Reason, val message: UiText) : AccountImport

    enum class Reason { WRONG_PASSWORD, INVALID_FILE, WRONG_PROVIDER, DUPLICATE, STORAGE, UNKNOWN }
}

/**
 * @param expectedProvider the list the file was opened from, which takes only its own service
 * @param replacingAccountId the account the file renews, as when its access expired: it keeps its id and its data
 */
class AccountImportOptions(
    val customName: String? = null,
    val expectedProvider: ProviderType? = null,
    val replacingAccountId: String? = null,
)

/** What is in a file that was opened with its password. Its credentials stay inside. */
class OpenedAccountFile internal constructor(internal val content: ScexportFile, val provider: ProviderType) {
    val name: String get() = content.name
}

sealed interface AccountFileOpening {
    class Opened(val file: OpenedAccountFile) : AccountFileOpening

    class Refused(val rejection: AccountImport.Rejected) : AccountFileOpening
}

/** Which services take new accounts in this build. */
fun interface AccountAvailability {
    fun canAdd(provider: ProviderType): Boolean
}

/** Adds the account of a `.scexport` file. Everything is checked, without the network, before anything is saved. */
class AccountImporter(
    private val accounts: AccountRepository,
    private val validator: CredentialValidator,
    private val container: ExportContainer,
    private val availability: AccountAvailability,
    private val clock: Clock,
) {
    suspend fun import(file: ByteArray, password: String, options: AccountImportOptions = AccountImportOptions()): AccountImport =
        when (val opening = open(file, password, options)) {
            is AccountFileOpening.Opened -> import(opening.file, options)
            is AccountFileOpening.Refused -> opening.rejection
        }

    /** Reads the file and saves nothing: to show what is in it, and to ask for a name, before [import]. */
    suspend fun open(file: ByteArray, password: String, options: AccountImportOptions = AccountImportOptions()): AccountFileOpening {
        if (file.isEmpty()) return AccountFileOpening.Refused(rejected(UiText.of(Res.string.failed_to_read_file)))
        val content = try {
            container.openAccount(file, password)
        } catch (error: ExportFileException) {
            return AccountFileOpening.Refused(error.toRejection())
        }
        val provider = ProviderType.fromRaw(content.providerType)
        return refusal(provider, options)?.let(AccountFileOpening::Refused)
            ?: AccountFileOpening.Opened(OpenedAccountFile(content, provider))
    }

    suspend fun import(file: OpenedAccountFile, options: AccountImportOptions = AccountImportOptions()): AccountImport =
        save(file.content, file.provider, options)

    private fun refusal(provider: ProviderType, options: AccountImportOptions): AccountImport.Rejected? {
        val expected = options.expectedProvider
        return when {
            provider == ProviderType.UNKNOWN -> {
                rejected(UiText.of(Res.string.missing_or_invalid_providertype_field))
            }

            // The service is not named: the build does not say it exists. An account that is here can always be renewed.
            options.replacingAccountId == null && !availability.canAdd(provider) -> {
                rejected(UiText.of(Res.string.this_file_contains_an_account_type_that))
            }

            expected != null && expected != provider -> {
                AccountImport.Rejected(
                    AccountImport.Reason.WRONG_PROVIDER,
                    UiText.of(Res.string.this_file_contains_a_account_but_this_is, provider.serviceName, expected.serviceName),
                )
            }

            else -> {
                null
            }
        }
    }

    private suspend fun save(content: ScexportFile, provider: ProviderType, options: AccountImportOptions): AccountImport {
        val id = options.replacingAccountId ?: UUID.randomUUID().toString().uppercase()
        val name = options.customName?.trim()?.ifEmpty { null } ?: content.name
        val others = accounts.all().filter { it.providerType == provider && it.id != id }
        val credentials = when (val check = validator.check(content.credentials, provider, name, others)) {
            is CredentialCheck.Valid -> check.credentials

            is CredentialCheck.Invalid -> return rejected(check.message)

            is CredentialCheck.Duplicate -> return AccountImport.Rejected(
                AccountImport.Reason.DUPLICATE,
                UiText.of(Res.string.an_account_with_these_credentials, check.account.name),
            )
        }
        val account = AccountModel(
            id = id,
            name = name,
            providerType = provider,
            createdAt = clock.now(),
            rules = content.rules.toRules(),
            origin = AccountOrigin.IMPORTED,
            // Google Play accounts have no role.
            role = if (provider == ProviderType.GOOGLE_PLAY) AccountRole.UNSPECIFIED else AccountRole.fromRaw(content.role),
            expirationDate = content.expirationDate?.let(Instant::parseOrNull),
            appsBundles = content.appsBundles,
            googlePlayDeveloperId = content.googlePlayDeveloperId
                ?.takeIf { provider == ProviderType.GOOGLE_PLAY }
                ?.let(GooglePlayDeveloperId::normalized),
        )
        return when (val saved = accounts.add(account, credentials)) {
            is Outcome.Success -> AccountImport.Imported(account)

            is Outcome.Failure -> AccountImport.Rejected(
                AccountImport.Reason.STORAGE,
                UiText.of(Res.string.failed_to_save_imported_account, saved.error::class.simpleName.orEmpty()),
            )
        }
    }

    private fun rejected(message: UiText) = AccountImport.Rejected(AccountImport.Reason.INVALID_FILE, message)

    private fun ExportFileException.toRejection(): AccountImport.Rejected = when (this) {
        // A damaged file looks the same, but it is nearly always the password.
        is ExportFileException.InvalidPassword -> {
            AccountImport.Rejected(AccountImport.Reason.WRONG_PASSWORD, UiText.of(Res.string.invalid_password_or_corrupted_file))
        }

        is ExportFileException.InvalidFormat -> {
            rejected(UiText.of(Res.string.invalid_file_format_this_is_not_a))
        }

        is ExportFileException.UnsupportedVersion -> {
            rejected(UiText.of(Res.string.unsupported_file_version))
        }

        is ExportFileException.InvalidJson -> {
            rejected(UiText.of(Res.string.invalid_json_format))
        }

        is ExportFileException.InvalidField -> {
            rejected(
                when (field) {
                    "name" -> UiText.of(Res.string.missing_or_invalid_name_field)
                    "providerType" -> UiText.of(Res.string.missing_or_invalid_providertype_field)
                    else -> UiText.of(Res.string.missing_or_invalid_credentials_field)
                },
            )
        }

        else -> {
            AccountImport.Rejected(AccountImport.Reason.UNKNOWN, UiText.of(Res.string.failed_to_read_file))
        }
    }
}

/** Without rules the file allows nothing; a permission of a newer version is left out. */
private fun Map<String, List<String>>?.toRules(): AccountRules = AccountRuleResource.entries.fold(AccountRules()) { rules, resource ->
    val permissions = this?.get(resource.fileKey).orEmpty().map(AccountPermission::fromRaw)
    rules.with(resource, permissions - AccountPermission.UNKNOWN)
}

// Names of products: the same in every language.
private val ProviderType.serviceName: String
    get() = when (this) {
        ProviderType.APPLE -> "App Store Connect"
        ProviderType.GOOGLE_PLAY -> "Google Play"
        ProviderType.FIREBASE -> "Firebase"
        ProviderType.GITHUB -> "GitHub"
        ProviderType.GITLAB -> "GitLab"
        ProviderType.AZURE_DEV_OPS -> "Azure DevOps"
        ProviderType.UNKNOWN -> ""
    }
