package one.zerosixteen.stackconnect.feature.accounts.wizard

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.key
import androidx.compose.ui.semantics.role
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.common.AppDispatchers
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.model.AccountAuthMethod
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AppleCredentials
import one.zerosixteen.stackconnect.core.model.FirebaseCredentials
import one.zerosixteen.stackconnect.core.model.GooglePlayCredentials
import one.zerosixteen.stackconnect.core.model.GooglePlayDeveloperId
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.providers.ConnectionFactory
import one.zerosixteen.stackconnect.core.providers.StoredIdentities
import one.zerosixteen.stackconnect.core.providers.appstore.AppStoreKeyField
import one.zerosixteen.stackconnect.core.providers.appstore.AppStoreKeyFormat
import one.zerosixteen.stackconnect.core.providers.appstore.AppStoreKeyType
import one.zerosixteen.stackconnect.core.providers.errorCategory
import one.zerosixteen.stackconnect.core.providers.errors.AppStoreErrors
import one.zerosixteen.stackconnect.core.providers.errors.PlayErrors
import one.zerosixteen.stackconnect.core.providers.errors.joined
import one.zerosixteen.stackconnect.core.providers.errors.text
import one.zerosixteen.stackconnect.core.providers.google.ServiceAccountCheck
import one.zerosixteen.stackconnect.core.providers.google.ServiceAccountUse
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.app_store_connect_didnt_accept_this
import one.zerosixteen.stackconnect.core.resources.app_store_connect_didnt_accept_this_team
import one.zerosixteen.stackconnect.core.resources.connection
import one.zerosixteen.stackconnect.core.resources.individual_api_key_9cdc
import one.zerosixteen.stackconnect.core.resources.service_account_key
import one.zerosixteen.stackconnect.core.resources.stored
import one.zerosixteen.stackconnect.core.resources.team_api_key_14e1
import one.zerosixteen.stackconnect.core.resources.the_developer_id_must_be_the_number_from
import one.zerosixteen.stackconnect.core.resources.the_file_name_suggests_the_key_id_check
import one.zerosixteen.stackconnect.core.resources.the_key_in_this_devices_keychain
import one.zerosixteen.stackconnect.core.secrets.SecretRead
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.data.add
import one.zerosixteen.stackconnect.core.sync.data.credentials
import kotlin.time.Clock

/** The API key of App Store Connect. The team key and the individual key share what is typed. */
internal class AppStoreKeyConnector(
    private val accounts: AccountRepository,
    private val connections: ConnectionFactory,
    private val clock: Clock,
    private val dispatchers: AppDispatchers,
) : AccountConnector {
    val issuerId = TextFieldState()
    val keyId = TextFieldState()
    val privateKey = TextFieldState()
    var type: AppStoreKeyType = AppStoreKeyType.TEAM

    override val hasInput: Boolean get() = issuerId.text.isNotEmpty() || keyId.text.isNotEmpty() || privateKey.text.isNotEmpty()

    private val credentials: AppleCredentials
        get() = AppleCredentials(
            issuerId = if (type == AppStoreKeyType.TEAM) AppStoreKeyFormat.normalizedId(issuerId.text.toString()) else "",
            privateKeyId = AppStoreKeyFormat.normalizedId(keyId.text.toString()).uppercase(),
            privateKey = AppStoreKeyFormat.normalizedPrivateKey(privateKey.text.toString()),
        )

    /** Fills the key, and the Key ID that is in the name of the file. The hint says when that is another one. */
    fun import(fileName: String, content: String): UiText? {
        privateKey.setTextAndPlaceCursorAtEnd(content.trim())
        val suggested = AppStoreKeyFormat.keyIdFromFileName(fileName) ?: return null
        val typed = AppStoreKeyFormat.normalizedId(keyId.text.toString())
        if (typed.isEmpty()) keyId.setTextAndPlaceCursorAtEnd(suggested)
        return if (typed.isEmpty() || typed.equals(suggested, ignoreCase = true)) {
            null
        } else {
            UiText.of(Res.string.the_file_name_suggests_the_key_id_check, suggested)
        }
    }

    override suspend fun check(): StepResult = withContext(dispatchers.default) {
        val key = credentials
        val issue = AppStoreKeyFormat.issue(type, key.issuerId, key.privateKeyId, key.privateKey) ?: return@withContext StepResult.Next
        val field = when (issue.field) {
            AppStoreKeyField.ISSUER_ID -> WizardField.ISSUER_ID
            AppStoreKeyField.PRIVATE_KEY -> WizardField.PRIVATE_KEY
            AppStoreKeyField.KEY_ID, AppStoreKeyField.SWAPPED_IDS -> WizardField.KEY_ID
        }
        StepResult.Refused(WizardProblem(issue.text, AnalyticsErrorCategory.VALIDATION, field, issue.field.raw))
    }

    override suspend fun save(input: ReviewInput): StepResult {
        val key = credentials
        val account = newAccount(input.name, ProviderType.APPLE, AccountAuthMethod.KEY_FILE, clock.now()).copy(role = input.role)
        // The same key twice is fine under another name: one per role.
        val existing = accounts
            .all()
            .filter {
                it.providerType == ProviderType.APPLE && it.name.equals(account.name, ignoreCase = true)
            }.firstOrNull {
                val stored = (accounts.credentials<AppleCredentials>(it.id) as? SecretRead.Found)?.value
                stored?.privateKey?.let(AppStoreKeyFormat::normalizedPrivateKey) == key.privateKey
            }
        if (existing != null) return duplicate(existing.name)
        val answer = connections.appStore(key).use { it.validate() }
        if (answer is Outcome.Failure) return refusal(answer.error)
        return if (accounts.add(account, key) is Outcome.Success) StepResult.Saved(listOf(account.name)) else notSaved
    }

    private fun refusal(error: AppError): StepResult {
        val isTeam = type == AppStoreKeyType.TEAM
        val text = if (error is AppError.Unauthorized) {
            UiText.of(if (isTeam) Res.string.app_store_connect_didnt_accept_this_team else Res.string.app_store_connect_didnt_accept_this)
        } else {
            AppStoreErrors.text(error)
        }
        return problem(text, category = error.errorCategory)
    }

    override fun review(selected: Set<String>): List<ReviewRow> = listOf(
        ReviewRow(
            UiText.of(Res.string.connection),
            UiText.of(if (type == AppStoreKeyType.TEAM) Res.string.team_api_key_14e1 else Res.string.individual_api_key_9cdc),
        ),
        ReviewRow(UiText.of(Res.string.stored), UiText.of(Res.string.the_key_in_this_devices_keychain)),
    )

    override fun clear() = listOf(issuerId, keyId, privateKey).forEach { it.clearText() }
}

/** The key file of a Google service account, for Google Play or for Firebase. */
internal class ServiceAccountConnector(
    private val provider: ProviderType,
    private val accounts: AccountRepository,
    private val identities: StoredIdentities,
    private val connections: ConnectionFactory,
    private val clock: Clock,
    private val dispatchers: AppDispatchers,
) : AccountConnector {
    val json = TextFieldState()

    private val use = if (provider == ProviderType.GOOGLE_PLAY) ServiceAccountUse.GOOGLE_PLAY else ServiceAccountUse.FIREBASE

    override val hasInput: Boolean get() = json.text.isNotEmpty()

    fun import(content: String) = json.setTextAndPlaceCursorAtEnd(content.trim())

    /** At once, not when the account is saved: next to the field. */
    override suspend fun check(): StepResult = withContext(dispatchers.default) {
        when (val check = use.check(json.text.toString())) {
            is ServiceAccountCheck.Valid -> StepResult.Next

            is ServiceAccountCheck.Invalid -> StepResult.Refused(
                WizardProblem(use.text(check.issue), AnalyticsErrorCategory.VALIDATION, WizardField.SERVICE_ACCOUNT, check.issue.code),
            )
        }
    }

    override suspend fun save(input: ReviewInput): StepResult {
        if (!GooglePlayDeveloperId.isAcceptable(input.developerId)) {
            return problem(UiText.of(Res.string.the_developer_id_must_be_the_number_from), WizardField.DEVELOPER_ID)
        }
        val key = json.text.toString().trim()
        accountUsing(key)?.let { return duplicate(it.name) }
        return if (provider == ProviderType.GOOGLE_PLAY) savePlay(key, input) else saveFirebase(key, input)
    }

    private suspend fun accountUsing(key: String): AccountModel? = if (provider == ProviderType.GOOGLE_PLAY) {
        identities.playAccountUsing(key)
    } else {
        accounts.all().filter { it.providerType == provider }.firstOrNull {
            (accounts.credentials<FirebaseCredentials>(it.id) as? SecretRead.Found)?.value?.serviceAccountJson == key
        }
    }

    private suspend fun savePlay(key: String, input: ReviewInput): StepResult {
        val credentials = GooglePlayCredentials(key)
        val answer = connections.play(credentials).use { it.validate() }
        if (answer is Outcome.Failure) return refusal(answer.error)
        val account = newAccount(input.name, provider, AccountAuthMethod.KEY_FILE, clock.now())
            .copy(googlePlayDeveloperId = GooglePlayDeveloperId.normalized(input.developerId))
        return if (accounts.add(account, credentials) is Outcome.Success) StepResult.Saved(listOf(account.name)) else notSaved
    }

    private suspend fun saveFirebase(key: String, input: ReviewInput): StepResult {
        val credentials = FirebaseCredentials(key)
        val answer = connections.firebase(credentials).use { it.validate() }
        if (answer is Outcome.Failure) return refusal(answer.error)
        val account = newAccount(input.name, provider, AccountAuthMethod.KEY_FILE, clock.now()).copy(role = input.role)
        return if (accounts.add(account, credentials) is Outcome.Success) StepResult.Saved(listOf(account.name)) else notSaved
    }

    private fun refusal(error: AppError): StepResult {
        val text = if (provider == ProviderType.GOOGLE_PLAY) PlayErrors.text(error) else error.text
        return problem(text.joined, category = error.errorCategory)
    }

    override fun review(selected: Set<String>): List<ReviewRow> = listOf(
        ReviewRow(UiText.of(Res.string.connection), UiText.of(Res.string.service_account_key)),
        ReviewRow(UiText.of(Res.string.stored), UiText.of(Res.string.the_key_in_this_devices_keychain)),
    )

    override fun clear() = json.clearText()
}
