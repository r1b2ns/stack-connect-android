package one.zerosixteen.stackconnect.feature.accounts.export

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsResult
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.backup.ExportPassword
import one.zerosixteen.stackconnect.core.backup.transfer.AccountExportRequest
import one.zerosixteen.stackconnect.core.backup.transfer.AccountExporter
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountPermission
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.AccountRules
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.allAccountPermissions
import one.zerosixteen.stackconnect.core.model.displayName
import one.zerosixteen.stackconnect.core.model.with
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.unable_to_export_the_account_please
import one.zerosixteen.stackconnect.core.security.SecretClipboard
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.data.AppStoreAppRepository
import one.zerosixteen.stackconnect.core.sync.data.PlayAppRepository
import one.zerosixteen.stackconnect.feature.accounts.platform.OutgoingFile
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlin.time.toJavaInstant
import kotlin.time.toKotlinInstant

/** An app of the account. [id] is what the file stores: the bundle ID, or the package name. */
@Immutable
internal data class ExportableApp(val id: String, val name: String, val iconUrl: String?)

@Immutable
internal data class ExportAccountState(
    val account: AccountModel? = null,
    /** `null` until chosen: "no permission" is a choice too. */
    val permissions: Map<AccountRuleResource, List<AccountPermission>?> = emptyMap(),
    val apps: List<ExportableApp> = emptyList(),
    /** Empty for every app, also for those that come later. */
    val selectedApps: Set<String> = emptySet(),
    val hasExpiration: Boolean = false,
    val expiration: Instant,
    val isPasswordCopied: Boolean = false,
    val showsErrors: Boolean = false,
    /** Grows each time an export is refused: the form then scrolls to what is missing. */
    val refusals: Int = 0,
    val isExporting: Boolean = false,
    val failure: UiText? = null,
    /** The encrypted file, until the dialog closes. It is only in memory. */
    val file: OutgoingFile? = null,
)

internal class ExportFields {
    val name = TextFieldState()
    val password = TextFieldState()
    val confirmation = TextFieldState()
}

/** Builds the file that shares one account, with less than it can do, and protected by a password. */
internal class ExportAccountViewModel(
    accountId: String,
    private val accounts: AccountRepository,
    apps: ExportableApps,
    private val exporter: AccountExporter,
    private val clipboard: SecretClipboard,
    private val analytics: AnalyticsTracker,
    private val clock: Clock,
) : ViewModel() {
    val fields = ExportFields()

    private val current = MutableStateFlow(ExportAccountState(expiration = clock.now() + DEFAULT_LIFETIME))
    val state: StateFlow<ExportAccountState> = current.asStateFlow()

    init {
        viewModelScope.launch {
            val account = accounts.find(accountId) ?: return@launch
            fields.name.setTextAndPlaceCursorAtEnd(account.name)
            current.update { it.copy(account = account, permissions = AccountRuleResource.of(account.providerType).associateWith { null }) }
            apps.of(account).collect { found -> current.update { it.copy(apps = found) } }
        }
    }

    /** What closing loses. */
    fun hasChanges(state: ExportAccountState): Boolean = state.file == null && (
        fields.name.text.toString() != state.account?.name.orEmpty() ||
            fields.password.text.isNotEmpty() ||
            fields.confirmation.text.isNotEmpty() ||
            state.permissions.values.any { it != null } ||
            state.selectedApps.isNotEmpty() ||
            state.hasExpiration
    )

    fun choosePermissions(resource: AccountRuleResource, permissions: List<AccountPermission>?) =
        current.update { it.copy(permissions = it.permissions + (resource to permissions)) }

    fun chooseApps(ids: Set<String>) = current.update { it.copy(selectedApps = ids) }

    fun setHasExpiration(isOn: Boolean) = current.update { it.copy(hasExpiration = isOn) }

    /** @param day as the date picker gives it: midnight UTC. The account works until the end of that day here. */
    fun setExpiration(day: Long) {
        val end = Instant
            .fromEpochMilliseconds(day)
            .toJavaInstant()
            .atZone(ZoneOffset.UTC)
            .toLocalDate()
            .atTime(HOUR, MINUTE)
        current.update { it.copy(expiration = end.atZone(ZoneId.systemDefault()).toInstant().toKotlinInstant()) }
    }

    fun generatePassword() {
        tap(AnalyticsButton.GENERATE_PASSWORD)
        val password = ExportPassword.generate()
        fields.password.setTextAndPlaceCursorAtEnd(password)
        fields.confirmation.setTextAndPlaceCursorAtEnd(password)
        copy(password)
    }

    fun copyPassword() {
        tap(AnalyticsButton.COPY_PASSWORD)
        fields.password.text
            .toString()
            .takeIf(String::isNotEmpty)
            ?.let(::copy)
    }

    private fun copy(password: String) {
        clipboard.copy(password, SecretClipboard.CREDENTIAL_LIFETIME)
        current.update { it.copy(isPasswordCopied = true) }
    }

    fun export() {
        tap(AnalyticsButton.EXPORT)
        val state = current.value
        val account = state.account ?: return
        if (state.isExporting) return
        if (!isComplete(state)) {
            current.update { it.copy(showsErrors = true, refusals = it.refusals + 1) }
            return
        }
        current.update { it.copy(isExporting = true, failure = null) }
        viewModelScope.launch {
            val request = AccountExportRequest(
                account,
                fields.name.text
                    .toString()
                    .trim(),
                state.permissions.entries.fold(AccountRules()) { rules, (resource, chosen) -> rules.with(resource, chosen.orEmpty()) },
                fields.password.text.toString(),
                state.expiration.takeIf { state.hasExpiration },
                state.selectedApps.sorted(),
            )
            val exported = exporter.export(request)
            analytics.track(
                AnalyticsEvent.action(
                    AnalyticsAction.EXPORT_ACCOUNT,
                    if (exported is Outcome.Success) AnalyticsResult.SUCCESS else AnalyticsResult.FAILURE,
                    AnalyticsScreen.EXPORT_ACCOUNT,
                    mapOf(
                        AnalyticsParameterKey.HAS_EXPIRATION to state.hasExpiration.analytics,
                        AnalyticsParameterKey.SCOPED to state.selectedApps.isNotEmpty().analytics,
                    ),
                ),
            )
            when (exported) {
                is Outcome.Success -> {
                    // The copy of the password on the clipboard stays: the user is about to send it.
                    fields.password.clearText()
                    fields.confirmation.clearText()
                    current.update { it.copy(isExporting = false, file = OutgoingFile(exported.value.name, exported.value.bytes)) }
                }

                is Outcome.Failure -> {
                    current.update {
                        it.copy(isExporting = false, failure = UiText.of(Res.string.unable_to_export_the_account_please, account.name))
                    }
                }
            }
        }
    }

    fun onFailureClosed() = current.update { it.copy(failure = null) }

    fun tap(button: AnalyticsButton) = analytics.track(AnalyticsEvent.buttonTap(button, AnalyticsScreen.EXPORT_ACCOUNT))

    private fun isComplete(state: ExportAccountState): Boolean = fields.name.text.isNotBlank() &&
        state.permissions.values.none { it == null } &&
        passwordProblem(fields.password.text, fields.confirmation.text) == null &&
        !state.isExpirationPast(clock.now())

    companion object {
        const val MINIMUM_PASSWORD = 12
        private val DEFAULT_LIFETIME = 30.days
        private const val HOUR = 23
        private const val MINUTE = 59

        fun passwordProblem(password: CharSequence, confirmation: CharSequence): PasswordProblem? = when {
            password.isNotEmpty() && confirmation.isNotEmpty() && !password.contentEquals(confirmation) -> PasswordProblem.DIFFERENT
            password.length < MINIMUM_PASSWORD -> PasswordProblem.TOO_SHORT
            confirmation.isEmpty() -> PasswordProblem.NOT_CONFIRMED
            else -> null
        }
    }
}

internal enum class PasswordProblem { DIFFERENT, TOO_SHORT, NOT_CONFIRMED }

internal fun ExportAccountState.isExpirationPast(now: Instant): Boolean = hasExpiration && expiration <= now

/** To add or to delete, one has to edit and to see. */
internal val List<AccountPermission>.withImplied: List<AccountPermission>
    get() {
        val all = toMutableSet()
        if (AccountPermission.ADD in all || AccountPermission.DELETE in all) all += AccountPermission.EDIT
        if (AccountPermission.EDIT in all) all += AccountPermission.VIEW
        return allAccountPermissions.filter { it in all }
    }

/** Only what is on the device. */
internal class ExportableApps(private val appStore: AppStoreAppRepository, private val play: PlayAppRepository) {
    fun of(account: AccountModel): Flow<List<ExportableApp>> = when (account.providerType) {
        ProviderType.APPLE -> {
            appStore.observeApps(account.id).map { apps -> apps.map { ExportableApp(it.bundleId, it.name, it.iconUrl) } }
        }

        ProviderType.GOOGLE_PLAY -> {
            play.observeApps(account.id).map { apps -> apps.map { ExportableApp(it.packageName, it.displayName, it.iconUrl) } }
        }

        else -> {
            flowOf(emptyList())
        }
    }.map { apps -> apps.sortedBy { it.name.lowercase() } }
}
