package one.zerosixteen.stackconnect.core.backup.transfer

import io.github.r1b2ns.stackcore.ExportFileException
import io.github.r1b2ns.stackcore.ScexportFile
import one.zerosixteen.stackconnect.core.backup.ExportContainer
import one.zerosixteen.stackconnect.core.backup.ExportedFile
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.outcomeOf
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.AccountRules
import one.zerosixteen.stackconnect.core.model.get
import one.zerosixteen.stackconnect.core.providers.canBeExported
import java.util.UUID
import kotlin.time.Instant

/** @param appsBundles the only apps the file gives access to; empty for all */
class AccountExportRequest(
    val account: AccountModel,
    val name: String,
    val rules: AccountRules,
    val password: String,
    val expirationDate: Instant? = null,
    val appsBundles: List<String> = emptyList(),
)

/** Writes the encrypted file (`.scexport`) that gives someone else access to one account. */
class AccountExporter(private val credentials: TransferCredentialReader, private val container: ExportContainer) {
    /** `AppError.Unsupported` for an account that cannot be shared, `AppError.Storage` when its key cannot be read. */
    suspend fun export(request: AccountExportRequest): Outcome<ExportedFile> = outcomeOf {
        if (!request.account.canBeExported) throw AppError.Unsupported("This account cannot be exported")
        val values = (credentials.read(request.account) as? TransferCredentials.Available)?.values ?: throw AppError.Storage()
        val file = ScexportFile(
            id = request.account.id,
            name = request.name,
            providerType = request.account.providerType.raw,
            createdAt = request.account.createdAt.wholeSeconds(),
            role = request.account.role.raw,
            expirationDate = request.expirationDate?.wholeSeconds(),
            rules = request.rules.toFile(),
            appsBundles = request.appsBundles.ifEmpty { null },
            googlePlayDeveloperId = request.account.googlePlayDeveloperId,
            credentials = values,
        )
        try {
            // The name does not tell whose file it is.
            ExportedFile("export-${UUID.randomUUID().toString().uppercase()}.scexport", container.sealAccount(file, request.password))
        } catch (error: ExportFileException) {
            throw AppError.Validation(detail = error::class.simpleName)
        }
    }
}

// iOS does not read a date with a fraction, and the account would never expire.
private fun Instant.wholeSeconds(): String = Instant.fromEpochSeconds(epochSeconds).toString()

internal val AccountRuleResource.fileKey: String
    get() = when (this) {
        AccountRuleResource.APPS -> "apps"
        AccountRuleResource.VERSION -> "version"
        AccountRuleResource.USERS -> "users"
        AccountRuleResource.REVIEW -> "review"
        AccountRuleResource.TEST_FLIGHT -> "testFlight"
        AccountRuleResource.ANALYTICS -> "analytics"
        AccountRuleResource.PROVISIONING -> "provisioning"
    }

private fun AccountRules.toFile(): Map<String, List<String>> =
    AccountRuleResource.entries.associate { resource -> resource.fileKey to this[resource].map { it.raw } }
