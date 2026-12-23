package one.zerosixteen.stackconnect.feature.settings.root

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsResult
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.AnalyticsValue
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.DebugInspector
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.resources.action
import one.zerosixteen.stackconnect.core.resources.details
import one.zerosixteen.stackconnect.core.resources.provider
import one.zerosixteen.stackconnect.core.resources.settings
import one.zerosixteen.stackconnect.core.resources.status
import one.zerosixteen.stackconnect.core.secrets.AuthenticatorRepository
import one.zerosixteen.stackconnect.core.security.AppLock
import one.zerosixteen.stackconnect.core.security.AppLockInterval
import one.zerosixteen.stackconnect.core.security.AppLockStatus
import one.zerosixteen.stackconnect.core.security.OwnerCheck
import kotlin.time.Instant

/** The accounts in a line. [attentionCount] of them need the user. */
@Immutable
internal data class AccountsSummary(
    val count: Int = 0,
    val attentionCount: Int = 0,
    val providers: List<Pair<ProviderType, Int>> = emptyList(),
) {
    companion object {
        fun of(accounts: List<AccountModel>, attention: Set<String>) = AccountsSummary(
            accounts.size,
            accounts.count { it.id in attention },
            accounts
                .groupingBy { it.providerType }
                .eachCount()
                .toList()
                .sortedBy { (provider, _) -> provider.ordinal },
        )
    }
}

@Immutable
internal data class SettingsState(
    /** `null` until they were read. */
    val accounts: AccountsSummary? = null,
    val asksBeforeReview: Boolean = true,
    val lock: AppLockStatus = AppLockStatus(),
    val sharesAnalytics: Boolean = true,
    val usesDynamicColor: Boolean = false,
    val hasAudit: Boolean = false,
    val hasBackup: Boolean = false,
    val hasTipJar: Boolean = false,
    val lastBackup: Instant? = null,
    /** The inspector of a debug build, `null` while none runs. */
    val inspectorName: String? = null,
    val dialog: SettingsDialog? = null,
)

@Immutable
internal sealed interface SettingsDialog {
    /** The device has none, and the app lock needs one. */
    data object SetScreenLock : SettingsDialog

    /** @param codeCount the two-factor codes that go too */
    data class DeleteAll(val codeCount: Int) : SettingsDialog
}

/** The switches that apply at once, and what the rows show. The screens behind the rows are other features. */
internal class SettingsViewModel(
    accounts: Flow<List<AccountModel>>,
    attention: Flow<Set<String>>,
    private val preferences: PreferenceStore,
    private val lock: AppLock,
    flags: FeatureFlags,
    private val codes: AuthenticatorRepository,
    /** Through the analytics service, which also applies it. */
    private val setSharesAnalytics: suspend (Boolean) -> Unit,
    private val deleteEverything: () -> Unit,
    private val analytics: AnalyticsTracker,
    private val inspector: DebugInspector,
) : ViewModel() {
    private val dialog = MutableStateFlow<SettingsDialog?>(null)

    val state: StateFlow<SettingsState> = combine(
        combine(accounts, attention, AccountsSummary::of),
        combine(
            preferences.observe(PreferenceKeys.preReviewChecklistEnabled),
            preferences.observe(PreferenceKeys.analyticsEnabled),
            preferences.observe(PreferenceKeys.usesDynamicColor),
            preferences.observe(PreferenceKeys.backupLastExportAt),
        ) { asksBeforeReview, sharesAnalytics, usesDynamicColor, lastBackup ->
            SettingsState(
                asksBeforeReview = asksBeforeReview,
                sharesAnalytics = sharesAnalytics,
                usesDynamicColor = usesDynamicColor,
                lastBackup = lastBackup.takeIf { it > 0 }?.let(Instant::fromEpochMilliseconds),
            )
        },
        lock.status,
        flags.changes,
        dialog,
    ) { summary, settings, lockStatus, values, open ->
        settings.copy(
            accounts = summary,
            lock = lockStatus,
            hasAudit = values.isEnabled(FeatureFlag.NETWORK_AUDIT),
            hasBackup = values.isEnabled(FeatureFlag.FULL_BACKUP),
            hasTipJar = values.isEnabled(FeatureFlag.TIP_JAR),
            inspectorName = inspector.name.takeIf { inspector.isRunning },
            dialog = open,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP_MILLIS), SettingsState())

    fun setAsksBeforeReview(isOn: Boolean) {
        did(AnalyticsAction.TOGGLE_PRE_REVIEW_CHECKLIST, null, AnalyticsParameterKey.ENABLED to isOn.analytics)
        viewModelScope.launch { preferences.set(PreferenceKeys.preReviewChecklistEnabled, isOn) }
    }

    /** The switch moves once the owner of the device confirmed it. */
    fun setLock(isOn: Boolean) {
        if (isOn && !lock.isAvailable) {
            dialog.value = SettingsDialog.SetScreenLock
            return
        }
        viewModelScope.launch {
            val isConfirmed = lock.setEnabled(isOn) == OwnerCheck.SUCCESS
            did(
                AnalyticsAction.TOGGLE_APP_LOCK,
                if (isConfirmed) AnalyticsResult.SUCCESS else AnalyticsResult.CANCELLED,
                AnalyticsParameterKey.ENABLED to isOn.analytics,
            )
        }
    }

    fun openScreenLockSettings() {
        closeDialog()
        lock.openScreenLockSettings()
    }

    fun setLockInterval(interval: AppLockInterval) {
        did(AnalyticsAction.SET_APP_LOCK_INTERVAL, null, AnalyticsParameterKey.KIND to interval.analyticsValue.analytics)
        viewModelScope.launch { lock.setInterval(interval) }
    }

    fun setSharesAnalytics(isOn: Boolean) {
        viewModelScope.launch { setSharesAnalytics.invoke(isOn) }
    }

    fun setUsesDynamicColor(isOn: Boolean) {
        viewModelScope.launch { preferences.set(PreferenceKeys.usesDynamicColor, isOn) }
    }

    fun openInspector() {
        inspector.open()
    }

    fun askDeleteAll() {
        tap(AnalyticsButton.DELETE_ALL_ACCOUNTS)
        viewModelScope.launch {
            // What cannot be read is not a reason to refuse the reset.
            val count = (codes.all() as? Outcome.Success)?.value?.size ?: 0
            dialog.value = SettingsDialog.DeleteAll(count)
        }
    }

    fun deleteAll() {
        tap(AnalyticsButton.CONFIRM_DELETE_ALL_ACCOUNTS)
        closeDialog()
        deleteEverything()
    }

    fun closeDialog() = dialog.update { null }

    fun tap(button: AnalyticsButton, screen: AnalyticsScreen = AnalyticsScreen.SETTINGS) =
        analytics.track(AnalyticsEvent.buttonTap(button, screen))

    private fun did(action: AnalyticsAction, result: AnalyticsResult?, vararg details: Pair<String, AnalyticsValue>) =
        analytics.track(AnalyticsEvent.action(action, result, AnalyticsScreen.SETTINGS, details.toMap()))

    private companion object {
        const val KEEP_MILLIS = 5_000L
    }
}
