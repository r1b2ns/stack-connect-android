package one.zerosixteen.stackconnect.core.backup.transfer

import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AppleCredentials
import one.zerosixteen.stackconnect.core.model.CodeHostCredentials
import one.zerosixteen.stackconnect.core.model.GooglePlayCredentials
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.codeHost
import one.zerosixteen.stackconnect.core.model.isSignIn
import one.zerosixteen.stackconnect.core.secrets.SecretKeys
import one.zerosixteen.stackconnect.core.secrets.SecretRead
import one.zerosixteen.stackconnect.core.secrets.SecretStore
import one.zerosixteen.stackconnect.core.secrets.readObject

/** The names of the credentials inside the files. They are the format: never rename one. */
internal object CredentialKey {
    const val ISSUER_ID = "issuerID"
    const val PRIVATE_KEY_ID = "privateKeyID"
    const val PRIVATE_KEY = "privateKey"
    const val SERVICE_ACCOUNT = "serviceAccountJSON"
    const val HOST = "host"
    const val TOKEN = "token"
    const val INSTANCE_URL = "instanceURL"
    const val ORGANIZATION = "organization"
}

/** What a file can carry of the credentials of one account. */
sealed interface TransferCredentials {
    /** Never log it. */
    class Available(val values: Map<String, String>) : TransferCredentials

    /** A person who signed in: this never leaves the device. The account goes without it. */
    data object PersonalLogin : TransferCredentials

    /** Nothing usable is stored, or it cannot be read now. */
    data object Missing : TransferCredentials
}

class TransferCredentialReader(private val secrets: SecretStore) {
    suspend fun read(account: AccountModel): TransferCredentials {
        // Whatever is stored for it.
        if (account.isSignIn) return TransferCredentials.PersonalLogin
        return when (account.providerType) {
            ProviderType.APPLE -> apple(account.id)
            ProviderType.GOOGLE_PLAY, ProviderType.FIREBASE -> google(account.id)
            else -> codeHost(account)
        }
    }

    private suspend fun apple(accountId: String): TransferCredentials {
        val stored = stored<AppleCredentials>(accountId)
        return when {
            stored == null -> TransferCredentials.Missing

            stored.webSession != null -> TransferCredentials.PersonalLogin

            stored.privateKeyId.isEmpty() || stored.privateKey.isEmpty() -> TransferCredentials.Missing

            else -> TransferCredentials.Available(
                mapOf(
                    CredentialKey.ISSUER_ID to stored.issuerId,
                    CredentialKey.PRIVATE_KEY_ID to stored.privateKeyId,
                    CredentialKey.PRIVATE_KEY to stored.privateKey,
                ),
            )
        }
    }

    // Firebase stores the same two fields.
    private suspend fun google(accountId: String): TransferCredentials {
        val stored = stored<GooglePlayCredentials>(accountId)
        return when {
            stored == null -> TransferCredentials.Missing
            stored.googleLoginId != null -> TransferCredentials.PersonalLogin
            stored.serviceAccountJson.isEmpty() -> TransferCredentials.Missing
            else -> TransferCredentials.Available(mapOf(CredentialKey.SERVICE_ACCOUNT to stored.serviceAccountJson))
        }
    }

    private suspend fun codeHost(account: AccountModel): TransferCredentials {
        val stored = stored<CodeHostCredentials>(account.id)
        if (stored == null || stored.token.isEmpty() || stored.host != account.providerType.codeHost) return TransferCredentials.Missing
        return TransferCredentials.Available(
            buildMap {
                put(CredentialKey.HOST, stored.host.raw)
                put(CredentialKey.TOKEN, stored.token)
                stored.instanceUrl?.let { put(CredentialKey.INSTANCE_URL, it) }
                stored.organization?.let { put(CredentialKey.ORGANIZATION, it) }
            },
        )
    }

    private suspend inline fun <reified C> stored(accountId: String): C? =
        (secrets.readObject<C>(SecretKeys.credentials(accountId)) as? SecretRead.Found)?.value
}
