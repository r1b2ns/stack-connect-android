package one.zerosixteen.stackconnect.core.sync.deletion

import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.secrets.SecretKeys
import one.zerosixteen.stackconnect.core.secrets.SecretStore
import java.net.URI
import java.net.URISyntaxException

/** The webhooks a push feature created for an account. Bind one per kind of hook. */
interface AccountHooks {
    /** How many apps or repositories of the account have push on. Reads what is stored only. */
    suspend fun count(account: AccountModel): Int

    /** On the push service and on the provider, with the credentials that are still there. Reports failures, never throws. */
    suspend fun removeAll(account: AccountModel, repositories: List<CodeRepository>): RemovedHooks
}

data class RemovedHooks(val total: Int = 0, val leftovers: List<WebhookLeftover> = emptyList()) {
    operator fun plus(other: RemovedHooks) = RemovedHooks(total + other.total, leftovers + other.leftovers)
}

/** Ends a Google sign-in that no account uses any more. */
fun interface GoogleSignOut {
    suspend fun signOut(loginId: String)
}

/**
 * "Delete All Accounts" ends each Google sign-in with its last account. This one ends those that no account had, such as
 * the one of a wizard that the system closed.
 */
internal class LeftoverGoogleLogins(private val secrets: SecretStore, private val signOut: GoogleSignOut) : ResetStep {
    override val phase = ResetStep.Phase.REMOTE

    override suspend fun run() = secrets.keys().mapNotNull(SecretKeys::googleLoginId).forEach { signOut.signOut(it) }
}

/** The page that lists the webhooks of a repository. */
fun CodeRepository.webhookSettingsUrl(): String? = webUrl?.let { web ->
    when (host) {
        CodeHostKind.GITHUB -> "${web.trimEnd('/')}/settings/hooks"
        CodeHostKind.GITLAB -> "${web.trimEnd('/')}/-/hooks"
        CodeHostKind.AZURE_DEV_OPS -> azureServiceHooks(web)
        CodeHostKind.UNKNOWN -> null
    }
}

// https://dev.azure.com/{organization}/{project}/_git/{repository}: the hooks belong to the project.
private fun azureServiceHooks(web: String): String? = try {
    val url = URI(web)
    val project = url.rawPath.orEmpty().substringBefore("/_git/", missingDelimiterValue = "")
    if (project.isEmpty()) null else "${url.scheme}://${url.rawAuthority}$project/_settings/serviceHooks"
} catch (_: URISyntaxException) {
    null
}
