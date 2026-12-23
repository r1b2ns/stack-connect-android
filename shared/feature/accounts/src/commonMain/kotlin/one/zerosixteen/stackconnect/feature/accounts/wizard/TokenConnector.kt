package one.zerosixteen.stackconnect.feature.accounts.wizard

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.common.outcomeOf
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.model.AccountAuthMethod
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.CodeHostAccountSnapshot
import one.zerosixteen.stackconnect.core.model.CodeHostCredentials
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeHostUser
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeRepositoryVisibility
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.codeHost
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostConnectionFactory
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostErrors
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostInput
import one.zerosixteen.stackconnect.core.providers.errorCategory
import one.zerosixteen.stackconnect.core.providers.errors.joined
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.all
import one.zerosixteen.stackconnect.core.resources.android_paste_the_token
import one.zerosixteen.stackconnect.core.resources.checking_the_token
import one.zerosixteen.stackconnect.core.resources.code_write_reconnect_other_owner
import one.zerosixteen.stackconnect.core.resources.connection
import one.zerosixteen.stackconnect.core.resources.enter_the_address_of_your_gitlab_like
import one.zerosixteen.stackconnect.core.resources.enter_the_organization_name_as_it
import one.zerosixteen.stackconnect.core.resources.personal_access_token
import one.zerosixteen.stackconnect.core.resources.repositories_1e32
import one.zerosixteen.stackconnect.core.resources.selected
import one.zerosixteen.stackconnect.core.resources.stored
import one.zerosixteen.stackconnect.core.resources.the_address_must_start_with_https_like
import one.zerosixteen.stackconnect.core.resources.the_token_in_this_devices_keychain
import one.zerosixteen.stackconnect.core.resources.token_of
import one.zerosixteen.stackconnect.core.resources.where
import one.zerosixteen.stackconnect.core.secrets.SecretRead
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.data.add
import one.zerosixteen.stackconnect.core.sync.data.credentials
import one.zerosixteen.stackconnect.feature.accounts.ui.connection
import org.jetbrains.compose.resources.StringResource
import kotlin.time.Clock

/** Who a token belongs to, and what it reaches. */
internal data class TokenReach(val user: CodeHostUser, val repositories: List<CodeRepository>)

/** The little the wizard asks a code host. */
internal fun interface CodeHostGateway {
    /** @param listsRepositories `false` when only the owner matters */
    suspend fun reach(credentials: CodeHostCredentials, listsRepositories: Boolean): Outcome<TokenReach>
}

/** Real or not, as the app was put together. */
internal class ConnectionGateway(private val connections: CodeHostConnectionFactory) : CodeHostGateway {
    override suspend fun reach(credentials: CodeHostCredentials, listsRepositories: Boolean): Outcome<TokenReach> =
        connections.codeHost(credentials).use { connection ->
            outcomeOf {
                val user = connection.currentUser().getOrThrow()
                TokenReach(user, if (listsRepositories) connection.repositories.list().getOrThrow() else emptyList())
            }
        }
}

/** A personal access token of GitHub, GitLab or Azure DevOps. */
internal class TokenConnector(
    private val provider: ProviderType,
    private val accounts: AccountRepository,
    private val caches: CacheStore,
    private val gateway: CodeHostGateway,
    private val clock: Clock,
    /** The account that gets a new token. */
    private val reconnecting: AccountModel? = null,
) : AccountConnector {
    /** The address of GitLab, or the organization of Azure DevOps. */
    val address = TextFieldState()
    val token = TextFieldState()

    private val host = checkNotNull(provider.codeHost)
    private var checked: Pair<CodeHostCredentials, TokenReach>? = null

    override val hasInput: Boolean get() = address.text.isNotEmpty() || token.text.isNotEmpty()

    override val activity: UiText get() = UiText.of(Res.string.checking_the_token)

    override val items: List<WizardItem>
        get() = checked?.second?.repositories.orEmpty().map {
            WizardItem(
                it.fullPath,
                it.name,
                it.fullPath.substringBeforeLast('/', "").ifEmpty { null },
                isPrivate = it.visibility == CodeRepositoryVisibility.PRIVATE,
            )
        }

    override val suggestedName: String?
        get() = checked?.let { (credentials, reach) ->
            credentials.organization ?: reach.user.displayName?.ifBlank { null }
                ?: reach.user.login
        }

    override suspend fun check(): StepResult {
        checked = null
        val typed = when (val input = input()) {
            is Input.Wrong -> return input.result
            is Input.Right -> input.credentials
        }
        accountUsing(typed)?.let { return duplicate(it.name) }
        return when (val answer = gateway.reach(typed, listsRepositories = reconnecting == null)) {
            is Outcome.Failure -> refusal(answer.error)
            is Outcome.Success -> accept(typed, answer.value)
        }
    }

    private suspend fun accept(typed: CodeHostCredentials, reach: TokenReach): StepResult {
        val credentials = typed.organization?.let {
            typed.copy(organization = CodeHostInput.canonicalOrganization(it, reach.user.login))
        } ?: typed
        if (reconnecting != null) return renew(reconnecting, credentials, reach.user)
        checked = credentials to reach
        return StepResult.Next
    }

    private sealed interface Input {
        class Right(val credentials: CodeHostCredentials) : Input

        class Wrong(val result: StepResult) : Input
    }

    private suspend fun input(): Input {
        val raw = address.text.toString()
        val secret = CodeHostInput.token(token.text.toString())
        val stored = reconnecting?.let { (accounts.credentials<CodeHostCredentials>(it.id) as? SecretRead.Found)?.value }

        fun wrong(text: StringResource, field: WizardField = WizardField.ADDRESS) = Input.Wrong(problem(UiText.of(text), field))

        val instance = if (host == CodeHostKind.GITLAB) CodeHostInput.instanceUrl(raw.ifBlank { stored?.instanceUrl.orEmpty() }) else null
        val organization =
            if (host == CodeHostKind.AZURE_DEV_OPS) CodeHostInput.organization(raw.ifBlank { stored?.organization.orEmpty() }) else null
        return when {
            host == CodeHostKind.GITLAB && instance == null -> {
                val isInsecure = CodeHostInput.isInsecure(raw)
                wrong(
                    if (isInsecure) Res.string.the_address_must_start_with_https_like else Res.string.enter_the_address_of_your_gitlab_like,
                )
            }

            host == CodeHostKind.AZURE_DEV_OPS && organization == null -> {
                wrong(Res.string.enter_the_organization_name_as_it)
            }

            secret.isEmpty() -> {
                wrong(Res.string.android_paste_the_token, WizardField.TOKEN)
            }

            else -> {
                Input.Right(CodeHostCredentials(host, secret, instance, organization))
            }
        }
    }

    private suspend fun accountUsing(typed: CodeHostCredentials): AccountModel? =
        accounts.all().filter { it.providerType == provider && it.id != reconnecting?.id }.firstOrNull {
            (accounts.credentials<CodeHostCredentials>(it.id) as? SecretRead.Found)?.value?.token == typed.token
        }

    /** Only the token changes: the token of someone else would show other repositories under the old name. */
    private suspend fun renew(account: AccountModel, credentials: CodeHostCredentials, user: CodeHostUser): StepResult {
        val stored = (accounts.credentials<CodeHostCredentials>(account.id) as? SecretRead.Found)?.value
        val snapshot = caches.find(CacheTypes.codeHostAccount, CacheIds.codeHostAccount(account.id))
        val owner = snapshot?.user?.login
        val isAnother = when {
            stored != null && !stored.instanceUrl.isSame(credentials.instanceUrl) -> stored.instanceUrl
            stored != null && !stored.organization.isSame(credentials.organization) -> stored.organization
            host != CodeHostKind.AZURE_DEV_OPS && owner != null && !owner.isSame(user.login) -> owner
            else -> null
        }
        if (isAnother != null) {
            return problem(UiText.of(Res.string.code_write_reconnect_other_owner, isAnother), WizardField.TOKEN)
        }
        if (accounts.add(account, credentials) is Outcome.Failure) return notSaved
        return StepResult.Saved(listOf(account.name))
    }

    private fun String?.isSame(other: String?): Boolean = orEmpty().trimEnd('/').equals(other.orEmpty().trimEnd('/'), ignoreCase = true)

    override suspend fun save(input: ReviewInput): StepResult {
        val (credentials, reach) = checkNotNull(checked)
        val all = reach.repositories
        val account = newAccount(input.name, provider, AccountAuthMethod.ACCESS_TOKEN, clock.now()).copy(
            // Without a list, what the token reaches later shows up too.
            appsBundles = input.selected.sorted().takeIf { it.isNotEmpty() && it.size < all.size },
        )
        if (accounts.add(account, credentials) is Outcome.Failure) return notSaved
        // A new token is compared with this owner. The sync reads the repositories.
        outcomeOf {
            val owner = CodeHostAccountSnapshot(account.id, reach.user, clock.now())
            caches.save(CacheTypes.codeHostAccount, CacheIds.codeHostAccount(account.id), owner, account.id)
        }
        return StepResult.Saved(listOf(account.name))
    }

    private fun refusal(error: AppError): StepResult {
        val text = CodeHostErrors(host).text(error, CodeHostErrors.Operation.CONNECT).joined
        val field = when {
            error is AppError.Unauthorized -> WizardField.TOKEN
            error is AppError.Refused && error.reason == AppError.Refused.Reason.HOST_NOT_FOUND -> WizardField.ADDRESS
            else -> null
        }
        return StepResult.Refused(WizardProblem(text, error.errorCategory, field, link = (error as? AppError.Refused)?.link))
    }

    override fun review(selected: Set<String>): List<ReviewRow> {
        val (credentials, reach) = checked ?: return emptyList()
        val isAll = selected.size == reach.repositories.size
        return listOf(
            ReviewRow(UiText.of(Res.string.connection), UiText.of(Res.string.personal_access_token)),
            ReviewRow(UiText.of(Res.string.token_of), UiText.Plain(reach.user.displayName?.ifBlank { null } ?: reach.user.login)),
            ReviewRow(
                UiText.of(Res.string.where),
                UiText.Plain(
                    credentials.organization?.let { "dev.azure.com/$it" }
                        ?: (credentials.instanceUrl ?: "https://github.com").removePrefix("https://"),
                ),
            ),
            ReviewRow(
                UiText.of(Res.string.repositories_1e32),
                if (isAll) UiText.of(Res.string.all) else UiText.of(Res.string.selected, selected.size),
            ),
            ReviewRow(UiText.of(Res.string.stored), UiText.of(Res.string.the_token_in_this_devices_keychain)),
        )
    }

    override fun clear() {
        listOf(address, token).forEach { it.clearText() }
        checked = null
    }
}
