package one.zerosixteen.stackconnect.feature.push.appstore

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.push.hooks.AppStorePush
import one.zerosixteen.stackconnect.core.push.hooks.AppStoreRevenueOutcome
import one.zerosixteen.stackconnect.core.push.hooks.AppStoreRevenuePush
import one.zerosixteen.stackconnect.core.push.hooks.PushFailure
import one.zerosixteen.stackconnect.core.push.notify.PushChannel
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.revenue_alerts_were_turned_off_because
import one.zerosixteen.stackconnect.core.resources.this_app_already_sends_its_app_store
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.data.AppStoreAppRepository
import one.zerosixteen.stackconnect.core.sync.data.ProjectRepository
import one.zerosixteen.stackconnect.feature.push.common.AdminRequest
import one.zerosixteen.stackconnect.feature.push.common.ChangeReport
import one.zerosixteen.stackconnect.feature.push.common.ProviderViewModel
import one.zerosixteen.stackconnect.feature.push.common.PushServices
import one.zerosixteen.stackconnect.feature.push.common.PushTarget
import one.zerosixteen.stackconnect.feature.push.common.RowProblem
import one.zerosixteen.stackconnect.feature.push.common.missingAccount

class AppStoreParts(
    val accounts: AccountRepository,
    val apps: AppStoreAppRepository,
    val projects: ProjectRepository,
    val push: AppStorePush,
    val revenue: AppStoreRevenuePush,
)

class AppStorePushViewModel(target: PushTarget, private val parts: AppStoreParts, services: PushServices) :
    ProviderViewModel(services, target, AnalyticsScreen.PUSH_SETTINGS_APP_STORE_CONNECT, PushChannel.LIVE_REVIEWS) {
    private val deliveries = MutableStateFlow<Map<String, DeliveryState>>(emptyMap())

    private val alerts: Flow<AppStoreAlerts> = combine(
        combine(parts.accounts.accounts, parts.apps.observeApps(), ::Pair),
        parts.push.apps,
        parts.revenue.hooks,
        target.projectId?.let(parts.projects::observe) ?: flowOf(null),
        deliveries,
    ) { (accounts, apps), hooks, revenue, project, deliveries ->
        AppStoreSources(accounts, apps, hooks, revenue, project, deliveries).toAlerts(target)
    }

    /** `null` until read. */
    val state: StateFlow<AppStoreAlerts?> = alerts.stateIn(viewModelScope, whileShown, null)

    override suspend fun read() {
        val shown = alerts.first().receiving
        shown.forEach { row -> row.hook?.let { readDelivery(account(row.accountId), row) } }
        shown.forEach { row -> row.revenueHook?.let { checkRevenue(account(row.accountId), row) } }
    }

    private suspend fun readDelivery(account: AccountModel?, row: AppAlertRow) {
        val hook = row.hook ?: return
        if (account == null) return
        try {
            val last = parts.push.lastDelivery(account, hook.hook)
            // A test that was just sent is not there yet.
            deliveries.update { it + (hook.hook.hookId to DeliveryState.Last(last)) }
        } catch (failure: PushFailure) {
            // Without an answer the row says nothing about it.
            if (failure.kind == PushFailure.Kind.WEBHOOK_REMOVED) {
                deliveries.update { it + (hook.hook.hookId to DeliveryState.Removed) }
            }
        }
    }

    private suspend fun checkRevenue(account: AccountModel?, row: AppAlertRow) {
        val hook = row.revenueHook ?: return
        if (account == null) return
        val wasTurnedOff = try {
            parts.revenue.reconcile(account, hook)
        } catch (_: PushFailure) {
            false
        }
        if (wasTurnedOff) {
            changes.show(row.revenueKey, RowProblem(UiText.of(Res.string.revenue_alerts_were_turned_off_because)))
        }
    }

    fun onApp(row: AppAlertRow, isOn: Boolean) {
        val action = if (isOn) AnalyticsAction.ENABLE_APP_STORE_PUSH else AnalyticsAction.DISABLE_APP_STORE_PUSH
        changes.run(row.key, ChangeReport(action), { request(it, isRevenue = false) }) {
            val account = accountOf(row)
            val hook = row.hook
            if (isOn) {
                val made = parts.push.enable(account, row.hookApp)
                // The row is on since the webhook was stored: what was learned of it in between stays.
                deliveries.update { if (made.hookId in it) it else it + (made.hookId to DeliveryState.Last(null)) }
            } else if (hook != null) {
                parts.push.disable(account, hook.hook)
            }
        }
    }

    fun onRevenue(row: AppAlertRow, isOn: Boolean) {
        val action = if (isOn) AnalyticsAction.ENABLE_REVENUE_ALERTS else AnalyticsAction.DISABLE_REVENUE_ALERTS
        changes.run(row.revenueKey, ChangeReport(action), { request(it, isRevenue = true) }) {
            val account = accountOf(row)
            val hook = row.revenueHook
            if (isOn) {
                if (parts.revenue.enable(account, row.hookApp) == AppStoreRevenueOutcome.UrlInUse) throw urlInUse()
            } else if (hook != null) {
                parts.revenue.disable(account, hook)
            }
        }
    }

    private fun urlInUse() = PushFailure(
        PushFailure.Kind.OTHER,
        UiText.of(Res.string.this_app_already_sends_its_app_store),
        AnalyticsErrorCategory.VALIDATION,
    )

    fun onSendTest(row: AppAlertRow) {
        val hook = row.hook?.hook ?: return
        changes.run(row.testKey, ChangeReport(AnalyticsAction.SEND_APP_STORE_PUSH_TEST), { request(it, isRevenue = false) }) {
            try {
                parts.push.sendTest(accountOf(row), hook)
            } catch (failure: PushFailure) {
                if (failure.kind != PushFailure.Kind.WEBHOOK_REMOVED) throw failure
                // The row says so, and offers to make it again.
                deliveries.update { it + (hook.hookId to DeliveryState.Removed) }
                return@run
            }
            deliveries.update { it + (hook.hookId to DeliveryState.TestSent) }
        }
    }

    fun onRecreate(row: AppAlertRow) {
        val hook = row.hook?.hook ?: return
        changes.run(row.testKey, ChangeReport(AnalyticsAction.RECREATE_APP_STORE_PUSH), { request(it, isRevenue = false) }) {
            val made = parts.push.recreate(accountOf(row), hook)
            deliveries.update { it - hook.hookId + (made.hookId to DeliveryState.Last(null)) }
        }
    }

    private fun request(failure: PushFailure, isRevenue: Boolean): AdminRequest? =
        if (failure.kind == PushFailure.Kind.APP_STORE_ROLE) services.requests.ofAppStoreKey(isRevenue) else null

    private suspend fun account(id: String): AccountModel? = parts.accounts.find(id)

    /** Deleted while its row was still on screen: there is nothing to change any more. */
    private suspend fun accountOf(row: AppAlertRow): AccountModel = account(row.accountId) ?: throw missingAccount()
}

internal val AppAlertRow.revenueKey: String get() = "$key.revenue"
internal val AppAlertRow.testKey: String get() = "$key.test"
