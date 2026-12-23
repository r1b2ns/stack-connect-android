package one.zerosixteen.stackconnect.feature.accounts.wizard

import androidx.compose.runtime.Immutable
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.model.AccountAuthMethod
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountRole
import one.zerosixteen.stackconnect.core.model.AccountRules
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.full
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.an_account_with_these_credentials
import one.zerosixteen.stackconnect.core.resources.android_account_not_saved
import kotlin.time.Instant
import kotlin.uuid.Uuid

/** Where an error belongs. [analytics] is `null` when iOS does not report the field. */
internal enum class WizardField(val analytics: String? = null) {
    ISSUER_ID("issuer_id"),
    KEY_ID("key_id"),
    PRIVATE_KEY("private_key"),
    SERVICE_ACCOUNT,
    ADDRESS,
    TOKEN,
    FILE,
    FILE_PASSWORD,
    APPLE_ID,
    APPLE_PASSWORD,
    CODE,

    /** Not a field: a card over the form says it, with the way out. */
    APPLE_ATTENTION,
    ITEMS,
    NAME,
    DEVELOPER_ID,
}

/**
 * Why a step does not go on.
 *
 * @param field `null` when it is about no field in particular
 * @param analyticsField more exact than the one of [field], such as the missing part of a key file
 */
@Immutable
internal data class WizardProblem(
    val text: UiText,
    val category: AnalyticsErrorCategory,
    val field: WizardField? = null,
    val analyticsField: String? = field?.analytics,
    /** The page that solves it. */
    val link: String? = null,
)

/** Something of the service to add. */
@Immutable
internal data class WizardItem(
    val id: String,
    val title: String,
    val subtitle: String? = null,
    val isAlreadyAdded: Boolean = false,
    val isPrivate: Boolean = false,
)

/** What came out of a step. */
internal sealed interface StepResult {
    /** On to the next step. */
    data object Next : StepResult

    /** Nothing changed, as when the user closed the page of the service. */
    data object Stay : StepResult

    data class Refused(val problem: WizardProblem) : StepResult

    /** Everything is saved. [names] of the accounts. */
    data class Saved(val names: List<String>) : StepResult
}

/** What the last step adds to the credentials. */
internal class ReviewInput(
    val name: String,
    val role: AccountRole,
    val developerId: String,
    /** Of the items. */
    val selected: Set<String>,
)

/** A line of the last step. */
@Immutable
internal data class ReviewRow(val title: UiText, val value: UiText)

/**
 * One way to connect. It keeps what the user typed, also the secrets, for as long as the wizard is open: never in the saved
 * state, never in a log.
 */
internal interface AccountConnector {
    /** What there is to choose from, once [check] said to go on. */
    val items: List<WizardItem> get() = emptyList()

    /** With everything selected, what the service adds later shows up by itself. */
    val startsWithAll: Boolean get() = true

    val suggestedName: String? get() = null

    /** Whether closing the wizard loses something. */
    val hasInput: Boolean

    /** What is going on while [check] runs, when it needs words. */
    val activity: UiText? get() = null

    /** The "Continue" of the credentials. */
    suspend fun check(): StepResult

    /** The "Add" of the review. */
    suspend fun save(input: ReviewInput): StepResult

    fun review(selected: Set<String>): List<ReviewRow> = emptyList()

    /** The user goes to another service, or is done. */
    fun clear()
}

/** What the connectors share. */
internal fun problem(text: UiText, field: WizardField? = null, category: AnalyticsErrorCategory = AnalyticsErrorCategory.VALIDATION) =
    StepResult.Refused(WizardProblem(text, category, field))

internal fun duplicate(name: String) =
    problem(UiText.of(Res.string.an_account_with_these_credentials, name), category = AnalyticsErrorCategory.DUPLICATE)

/** An account the user connects on this device can do everything. */
internal fun newAccount(name: String, provider: ProviderType, method: AccountAuthMethod, now: Instant) = AccountModel(
    id = Uuid.random().toString().uppercase(),
    name = name.trim(),
    providerType = provider,
    createdAt = now,
    rules = AccountRules.full,
    authMethod = method,
)

/** The database did not take the account; its credentials are gone again. */
internal val notSaved: StepResult
    get() = problem(UiText.of(Res.string.android_account_not_saved), category = AnalyticsErrorCategory.STORAGE)
