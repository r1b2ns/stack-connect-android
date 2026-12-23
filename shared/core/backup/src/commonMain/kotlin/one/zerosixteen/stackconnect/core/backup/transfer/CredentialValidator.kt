package one.zerosixteen.stackconnect.core.backup.transfer

import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AppleCredentials
import one.zerosixteen.stackconnect.core.model.CodeHostCredentials
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.FirebaseCredentials
import one.zerosixteen.stackconnect.core.model.GooglePlayCredentials
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.codeHost
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostInput
import one.zerosixteen.stackconnect.core.providers.google.ServiceAccountFile
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.backup_import_invalid_code_host_credentials
import one.zerosixteen.stackconnect.core.resources.invalid_apple_credentials_required
import one.zerosixteen.stackconnect.core.resources.invalid_firebase_credentials_required
import one.zerosixteen.stackconnect.core.resources.invalid_google_play_credentials_required
import one.zerosixteen.stackconnect.core.resources.the_google_play_service_account_key_in
import one.zerosixteen.stackconnect.core.resources.this_file_contains_an_account_type_that
import one.zerosixteen.stackconnect.core.secrets.SecretKeys
import one.zerosixteen.stackconnect.core.secrets.SecretRead
import one.zerosixteen.stackconnect.core.secrets.SecretStore
import one.zerosixteen.stackconnect.core.secrets.readObject
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.data.add

/** Credentials that were read from a file and checked. */
sealed interface ValidatedCredentials {
    class Apple(val value: AppleCredentials) : ValidatedCredentials

    class Firebase(val value: FirebaseCredentials) : ValidatedCredentials

    class GooglePlay(val value: GooglePlayCredentials) : ValidatedCredentials

    class CodeHost(val value: CodeHostCredentials) : ValidatedCredentials
}

internal suspend fun AccountRepository.add(account: AccountModel, credentials: ValidatedCredentials): Outcome<Unit> = when (credentials) {
    is ValidatedCredentials.Apple -> add(account, credentials.value)
    is ValidatedCredentials.Firebase -> add(account, credentials.value)
    is ValidatedCredentials.GooglePlay -> add(account, credentials.value)
    is ValidatedCredentials.CodeHost -> add(account, credentials.value)
}

sealed interface CredentialCheck {
    class Valid(val credentials: ValidatedCredentials) : CredentialCheck

    class Invalid(val message: UiText) : CredentialCheck

    class Duplicate(val account: AccountModel) : CredentialCheck
}

/**
 * Checks the credentials of a file: their shape and whether another account has them, never the live service. The import
 * of one account and the backup share it, so both agree on what the same account is.
 */
class CredentialValidator(private val secrets: SecretStore) {
    /**
     * @param name the account's name once saved: one App Store Connect key can be added again under another name
     * @param others the stored accounts of the same service, without the one that is replaced
     * @param allowsCodeHosts a personal token is only in a full backup, never in the file of one account
     */
    suspend fun check(
        values: Map<String, String>,
        provider: ProviderType,
        name: String,
        others: List<AccountModel>,
        allowsCodeHosts: Boolean = false,
    ): CredentialCheck = when (provider) {
        ProviderType.APPLE -> {
            apple(values, name, others)
        }

        ProviderType.FIREBASE -> {
            firebase(values, others)
        }

        ProviderType.GOOGLE_PLAY -> {
            googlePlay(values, others)
        }

        else -> {
            val host = provider.codeHost
            if (host == null || !allowsCodeHosts) {
                CredentialCheck.Invalid(UiText.of(Res.string.this_file_contains_an_account_type_that))
            } else {
                codeHost(values, host, others)
            }
        }
    }

    private suspend fun apple(values: Map<String, String>, name: String, others: List<AccountModel>): CredentialCheck {
        val keyId = values[CredentialKey.PRIVATE_KEY_ID].orEmpty()
        val key = values[CredentialKey.PRIVATE_KEY].orEmpty()
        if (keyId.isEmpty() || key.isEmpty()) return CredentialCheck.Invalid(UiText.of(Res.string.invalid_apple_credentials_required))
        // An individual key has no issuer.
        val credentials = AppleCredentials(values[CredentialKey.ISSUER_ID].orEmpty(), keyId, key)
        return others.duplicate { it.name == name && stored<AppleCredentials>(it)?.privateKey == key }
            ?: CredentialCheck.Valid(ValidatedCredentials.Apple(credentials))
    }

    private suspend fun firebase(values: Map<String, String>, others: List<AccountModel>): CredentialCheck {
        val json = values[CredentialKey.SERVICE_ACCOUNT].orEmpty()
        if (json.isEmpty()) return CredentialCheck.Invalid(UiText.of(Res.string.invalid_firebase_credentials_required))
        return others.duplicate { stored<FirebaseCredentials>(it)?.serviceAccountJson == json }
            ?: CredentialCheck.Valid(ValidatedCredentials.Firebase(FirebaseCredentials(json)))
    }

    private suspend fun googlePlay(values: Map<String, String>, others: List<AccountModel>): CredentialCheck {
        val json = values[CredentialKey.SERVICE_ACCOUNT].orEmpty()
        if (json.isEmpty()) return CredentialCheck.Invalid(UiText.of(Res.string.invalid_google_play_credentials_required))
        val file = ServiceAccountFile.parse(json)
        val email = file?.clientEmail
        if (email == null || file.privateKey == null || !file.isServiceAccount) {
            return CredentialCheck.Invalid(UiText.of(Res.string.the_google_play_service_account_key_in))
        }
        // Another key of the same service account is still the same account.
        return others.duplicate { account ->
            stored<GooglePlayCredentials>(account)
                ?.let { ServiceAccountFile.parse(it.serviceAccountJson) }
                ?.clientEmail
                .equals(email, ignoreCase = true)
        } ?: CredentialCheck.Valid(ValidatedCredentials.GooglePlay(GooglePlayCredentials(json)))
    }

    private suspend fun codeHost(values: Map<String, String>, host: CodeHostKind, others: List<AccountModel>): CredentialCheck {
        val credentials = codeHostCredentials(values, host)
            ?: return CredentialCheck.Invalid(UiText.of(Res.string.backup_import_invalid_code_host_credentials))
        return others.duplicate { stored<CodeHostCredentials>(it)?.isSameAs(credentials) == true }
            ?: CredentialCheck.Valid(ValidatedCredentials.CodeHost(credentials))
    }

    private fun codeHostCredentials(values: Map<String, String>, host: CodeHostKind): CodeHostCredentials? {
        val token = CodeHostInput.token(values[CredentialKey.TOKEN].orEmpty())
        val isOfHost = values[CredentialKey.HOST].let { it == null || it == host.raw }
        if (token.isEmpty() || !isOfHost) return null
        return when (host) {
            CodeHostKind.GITHUB -> CodeHostCredentials(host, token)

            CodeHostKind.GITLAB -> CodeHostInput.instanceUrl(values[CredentialKey.INSTANCE_URL].orEmpty())?.let {
                CodeHostCredentials(host, token, instanceUrl = it)
            }

            CodeHostKind.AZURE_DEV_OPS -> CodeHostInput.organization(values[CredentialKey.ORGANIZATION].orEmpty())?.let {
                CodeHostCredentials(host, token, organization = it)
            }

            CodeHostKind.UNKNOWN -> null
        }
    }

    private fun CodeHostCredentials.isSameAs(other: CodeHostCredentials): Boolean =
        copy(organization = organization?.lowercase()) == other.copy(organization = other.organization?.lowercase())

    private suspend inline fun List<AccountModel>.duplicate(isSame: (AccountModel) -> Boolean): CredentialCheck.Duplicate? =
        firstOrNull { isSame(it) }?.let(CredentialCheck::Duplicate)

    private suspend inline fun <reified C> stored(account: AccountModel): C? =
        (secrets.readObject<C>(SecretKeys.credentials(account.id)) as? SecretRead.Found)?.value
}
