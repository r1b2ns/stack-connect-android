package one.zerosixteen.stackconnect.feature.push.hub

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.FeatureViewModel
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.PushAlertCategory
import one.zerosixteen.stackconnect.core.model.codeHost
import one.zerosixteen.stackconnect.core.push.entitlement.PushReport
import one.zerosixteen.stackconnect.core.push.hooks.PushSources
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.push_onb_paywall_nothing_to_restore
import one.zerosixteen.stackconnect.core.resources.push_onb_paywall_restore_failed
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.data.PlayAppRepository
import one.zerosixteen.stackconnect.feature.push.common.PushServices
import one.zerosixteen.stackconnect.feature.push.common.canConnect
import one.zerosixteen.stackconnect.feature.push.common.hostProviders
import one.zerosixteen.stackconnect.feature.push.common.storeProviders

/** Everything that says which apps and repositories send alerts. */
class HubReader(accounts: AccountRepository, playApps: PlayAppRepository, push: PushSources, flags: FeatureFlags) {
    val sources: Flow<HubSources> = combine(
        combine(accounts.accounts, playApps.observeApps(), accounts.releaseAlertAccountIds, ::Triple),
        push.appStore.apps,
        push.appStoreRevenue.hooks,
        push.playRevenue.hooks,
        combine(push.code.subscriptions, flags.changes, ::Pair),
    ) { (accounts, apps, alerts), appStore, appStoreRevenue, playRevenue, (repositories, flags) ->
        val stores = storeProviders.filter { provider -> flags.canConnect(provider) || accounts.any { it.providerType == provider } }
        HubSources(accounts, apps, alerts, appStore, appStoreRevenue, playRevenue, repositories, stores)
    }
}

/** @param isInFlow it is the last page of what sells the subscription */
class HubViewModel(isInFlow: Boolean, reader: HubReader, private val services: PushServices) :
    FeatureViewModel(services.tracker, if (isInFlow) AnalyticsScreen.ONBOARDING_PUSH_CONFIGURE else AnalyticsScreen.PUSH_SETTINGS) {
    private data class Restore(val isRunning: Boolean = false, val problem: UiText? = null)

    private val restore = MutableStateFlow(Restore())

    val state: StateFlow<HubState> = combine(
        reader.sources,
        services.access.entitlement,
        services.permission.isAllowed,
        services.switches.state,
        combine(restore, services.access.isPending, ::Pair),
    ) { sources, entitlement, isAllowed, switches, (restore, isPending) ->
        HubState(
            subscription = if (isInFlow) null else SubscriptionState(entitlement, restore.isRunning, restore.problem, isPending),
            providers = (storeProviders + hostProviders).associateWith(sources::alerts),
            stores = sources.stores,
            isConfigured = services.access.isConfigured,
            areNotificationsAllowed = isAllowed,
            switches = switches,
        )
    }.stateIn(viewModelScope, whileShown, firstState(isInFlow))

    /** Has the section of the subscription from the start: one that comes later would be above what is on screen. */
    private fun firstState(isInFlow: Boolean) = HubState(
        subscription = if (isInFlow) null else SubscriptionState(services.access.current),
        isConfigured = services.access.isConfigured,
    )

    /** The permission and the subscription can change while the app is behind. */
    fun onResume() {
        services.permission.refresh()
        viewModelScope.launch {
            val _ = services.access.refresh()
            services.switches.load()
        }
    }

    fun onProvider(provider: ProviderType) = tap(provider.pushButton)

    fun onManage() {
        tap(AnalyticsButton.PUSH_SUBSCRIPTION_MANAGE)
        openManagement()
    }

    /** Also for a link that asks for it. */
    fun openManagement() = services.access.openManagement()

    fun onRestore() {
        if (restore.value.isRunning) return
        tap(AnalyticsButton.PUSH_SUBSCRIPTION_RESTORE)
        restore.value = Restore(isRunning = true)
        viewModelScope.launch {
            val problem = when (val report = services.access.restore()) {
                is PushReport.Failed -> Res.string.push_onb_paywall_restore_failed
                is PushReport.Reported -> Res.string.push_onb_paywall_nothing_to_restore.takeIf { !report.canPush }
                PushReport.Skipped -> Res.string.push_onb_paywall_nothing_to_restore
            }
            restore.update { Restore(problem = problem?.let(UiText::of)) }
        }
    }

    fun onOpenNotificationSettings() {
        tap(AnalyticsButton.OPEN_SYSTEM_SETTINGS)
        services.permission.openSettings()
    }

    fun onBackgroundChecks(isOn: Boolean) =
        services.switches.set(viewModelScope, screen, PushAlertCategory.BACKGROUND_SYNC, isOn)
}

internal val ProviderType.pushButton: AnalyticsButton
    get() = when (codeHost) {
        CodeHostKind.GITHUB -> AnalyticsButton.PUSH_SETTINGS_GIT_HUB

        CodeHostKind.GITLAB -> AnalyticsButton.PUSH_SETTINGS_GIT_LAB

        CodeHostKind.AZURE_DEV_OPS -> AnalyticsButton.PUSH_SETTINGS_AZURE_DEV_OPS

        else -> if (this ==
            ProviderType.APPLE
        ) {
            AnalyticsButton.PUSH_SETTINGS_APP_STORE_CONNECT
        } else {
            AnalyticsButton.PUSH_SETTINGS_GOOGLE_PLAY
        }
    }
