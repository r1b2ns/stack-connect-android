package one.zerosixteen.stackconnect.feature.push.common

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.FeatureViewModel
import one.zerosixteen.stackconnect.core.flags.AccountPolicies
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.flags.FlagSnapshot
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.PushAlertCategory
import one.zerosixteen.stackconnect.core.push.notify.Notifier
import one.zerosixteen.stackconnect.core.push.notify.PushChannel

/** What the screens of all the providers use. */
class PushServices(
    val access: PushAccess,
    val switches: AlertSwitches,
    val permission: NotificationPermission,
    val notifier: Notifier,
    val requests: AdminRequests,
    val tracker: AnalyticsTracker,
    val flags: FeatureFlags,
)

/** What holds for every row of a screen: the subscription, the permission and the kinds of alerts. */
@Immutable
data class PushConditions(
    val status: PushStatus = PushStatus.Ready,
    val canTurnOn: Boolean = false,
    val areNotificationsAllowed: Boolean = true,
    /** The user turned the live notifications of this provider off in the settings of the system. */
    val isLiveBlocked: Boolean = false,
    val switches: AlertSwitchesState = AlertSwitchesState(),
    val isRefreshing: Boolean = false,
    /** An account of this provider can be added. */
    val canConnect: Boolean = true,
    val rows: RowsState = RowsState(),
)

abstract class ProviderViewModel(
    protected val services: PushServices,
    val target: PushTarget,
    screen: AnalyticsScreen,
    private val liveChannel: PushChannel? = null,
) : FeatureViewModel(services.tracker, screen) {
    protected val changes = RowChanges(viewModelScope, tracker, screen)
    private val isRefreshing = MutableStateFlow(false)
    private val isLiveBlocked = MutableStateFlow(false)

    val conditions: StateFlow<PushConditions> = combine(
        combine(services.access.status, services.access.canTurnOn, services.permission.isAllowed, ::Triple),
        combine(isLiveBlocked, services.flags.changes) { isBlocked, flags -> isBlocked to flags.canConnect(target.provider) },
        services.switches.state,
        isRefreshing,
        changes.state,
    ) { (status, canTurnOn, isAllowed), (isBlocked, canConnect), switches, isRefreshing, rows ->
        // Without any notification the note about one kind of them says nothing.
        PushConditions(status, canTurnOn, isAllowed, isBlocked && isAllowed, switches, isRefreshing, canConnect, rows)
    }.stateIn(viewModelScope, whileShown, PushConditions())

    /** Reads what the providers say of the rows. Never throws. */
    protected abstract suspend fun read()

    private var isLoaded = false

    /** The settings of the system may have changed while the app was behind. */
    fun onResume() {
        services.permission.refresh()
        isLiveBlocked.value = liveChannel?.let(services.notifier::isBlocked) ?: false
        if (!isLoaded) {
            isLoaded = true
            viewModelScope.launch { load() }
        }
    }

    fun onRefresh() {
        if (!isRefreshing.compareAndSet(expect = false, update = true)) return
        viewModelScope.launch {
            load()
            isRefreshing.value = false
        }
    }

    private suspend fun load() {
        val _ = services.access.refresh()
        services.switches.load()
        read()
    }

    fun onCategory(category: PushAlertCategory, isOn: Boolean) = services.switches.set(viewModelScope, screen, category, isOn)

    fun onRetry(key: String) = changes.retry(key)

    fun onOpenNotificationSettings() {
        tap(AnalyticsButton.OPEN_SYSTEM_SETTINGS)
        services.permission.openSettings()
    }

    fun onOpenLiveSettings() {
        tap(AnalyticsButton.OPEN_SYSTEM_SETTINGS)
        liveChannel?.let(services.notifier::openSettings)
    }

    fun onConnect() = tap(AnalyticsButton.PUSH_SETTINGS_CONNECT_ACCOUNT)
}

/** Google sign-in is not asked about here. */
internal fun FlagSnapshot.canConnect(provider: ProviderType) = AccountPolicies(this, hasGoogleOAuthClient = false).canAddAccounts(provider)
