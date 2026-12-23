package one.zerosixteen.stackconnect.feature.push.hub

import androidx.compose.runtime.Immutable
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.CIPushSubscription
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.PushAlertCategory
import one.zerosixteen.stackconnect.core.model.PushHook
import one.zerosixteen.stackconnect.core.model.codeHost
import one.zerosixteen.stackconnect.core.model.providerType
import one.zerosixteen.stackconnect.core.push.entitlement.PushEntitlement
import one.zerosixteen.stackconnect.core.push.hooks.AppStoreHook
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.sync.data.PlayApp
import one.zerosixteen.stackconnect.feature.push.common.AlertSwitchesState
import one.zerosixteen.stackconnect.feature.push.common.storeProviders

/** What a provider sends. */
sealed interface ProviderAlerts {
    data object NotConnected : ProviderAlerts

    /** @param count apps or repositories */
    data class On(val count: Int) : ProviderAlerts
}

@Immutable
data class HubState(
    /** `null` inside the pages that sell the subscription, which tell it themselves. */
    val subscription: SubscriptionState? = null,
    /** Empty until read. */
    val providers: Map<ProviderType, ProviderAlerts> = emptyMap(),
    val stores: List<ProviderType> = storeProviders,
    val isConfigured: Boolean = true,
    val areNotificationsAllowed: Boolean = true,
    val switches: AlertSwitchesState = AlertSwitchesState(),
) {
    val isBackgroundOn: Boolean get() = switches.isOn(PushAlertCategory.BACKGROUND_SYNC)
}

@Immutable
data class SubscriptionState(
    val entitlement: PushEntitlement,
    val isRestoring: Boolean = false,
    val problem: UiText? = null,
    /** A purchase waits for its payment. */
    val isPending: Boolean = false,
) {
    /** Only where nothing is owned: a change of plan can wait too, and the old plan goes on. */
    val isWaitingForPayment: Boolean
        get() = isPending && (entitlement == PushEntitlement.None || entitlement is PushEntitlement.Lapsed)
}

/** What counts what sends alerts. */
data class HubSources(
    val accounts: List<AccountModel>,
    val playApps: List<PlayApp>,
    val releaseAlertAccountIds: Set<String>,
    val appStoreHooks: List<AppStoreHook>,
    val appStoreRevenueHooks: List<PushHook>,
    val playRevenueHooks: List<PushHook>,
    val repositories: List<CIPushSubscription>,
    /** Google Play is there while it can be added, or has an account. */
    val stores: List<ProviderType> = storeProviders,
) {
    fun alerts(provider: ProviderType): ProviderAlerts {
        val ids = accounts.filter { it.providerType == provider }.map { it.id }.toSet()
        if (ids.isEmpty()) return ProviderAlerts.NotConnected
        val host = provider.codeHost
        val count = when {
            host != null -> repositories.count { it.host == host && it.accountId in ids }

            provider == ProviderType.GOOGLE_PLAY -> playCount(ids)

            else -> (appStoreHooks.map { it.hook } + appStoreRevenueHooks)
                .filter { it.accountId in ids }
                .flatMap { hook -> hook.apps.map { hook.accountId to it.appId } }
                .distinct()
                .size
        }
        return ProviderAlerts.On(count)
    }

    private fun playCount(ids: Set<String>): Int {
        val released = playApps
            .filter { !it.item.isArchived && it.accountId in ids && it.accountId in releaseAlertAccountIds }
            .map { it.accountId to it.item.packageName }
        val sold = playRevenueHooks.filter { it.accountId in ids }.flatMap { hook -> hook.apps.map { hook.accountId to it.appId } }
        return (released + sold).distinct().size
    }
}
