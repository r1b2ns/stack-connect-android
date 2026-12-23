package one.zerosixteen.stackconnect.feature.push.appstore

import androidx.compose.runtime.Immutable
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountOrigin
import one.zerosixteen.stackconnect.core.model.AppModel
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.PushHook
import one.zerosixteen.stackconnect.core.model.PushHookApp
import one.zerosixteen.stackconnect.core.model.StackProject
import one.zerosixteen.stackconnect.core.model.allowsApp
import one.zerosixteen.stackconnect.core.model.isAppleIdSession
import one.zerosixteen.stackconnect.core.model.providerType
import one.zerosixteen.stackconnect.core.push.hooks.AppStoreDelivery
import one.zerosixteen.stackconnect.core.push.hooks.AppStoreHook
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.alerts_work_only_with_accounts_you_added
import one.zerosixteen.stackconnect.core.resources.app_store_connect_alerts_need_an_account
import one.zerosixteen.stackconnect.feature.push.common.ItemKey
import one.zerosixteen.stackconnect.feature.push.common.PushTarget
import one.zerosixteen.stackconnect.feature.push.common.pushItems
import org.jetbrains.compose.resources.StringResource

/** What is known of the last delivery to an app. */
sealed interface DeliveryState {
    /** `null` without any in the last week. */
    data class Last(val delivery: AppStoreDelivery?) : DeliveryState

    data object TestSent : DeliveryState

    /** Somebody deleted the webhook in App Store Connect. */
    data object Removed : DeliveryState
}

/** An app and what of it is on. */
@Immutable
data class AppAlertRow(
    val accountId: String,
    val appId: String,
    val name: String,
    val bundleId: String?,
    val iconUrl: String?,
    /** Left out when the screen is about one account. */
    val accountName: String?,
    val hook: AppStoreHook?,
    val revenueHook: PushHook?,
    /** `false` for an account that can only turn things off. */
    val canTurnOn: Boolean,
    val isFavorite: Boolean = false,
    val delivery: DeliveryState? = null,
) {
    val key: String get() = "$accountId|$appId"
    val isOn: Boolean get() = hook != null
    val isReceiving: Boolean get() = isOn || revenueHook != null
    val hookApp: PushHookApp get() = PushHookApp(appId, name)
}

@Immutable
data class AppAccountSection(
    val accountId: String,
    val name: String,
    /** Why nothing of the account can be turned on. */
    val limit: StringResource?,
    val rows: List<AppAlertRow>,
    /** Nothing was synced yet. */
    val isEmpty: Boolean,
)

@Immutable
data class AppStoreAlerts(
    /** The app or the account the screen is about; `null` for all. */
    val title: String? = null,
    val isOneApp: Boolean = false,
    /** Only some apps: there is room for everything about each. */
    val isLimited: Boolean = false,
    val hasAccounts: Boolean = true,
    val receiving: List<AppAlertRow> = emptyList(),
    val sections: List<AppAccountSection> = emptyList(),
) {
    val rows: List<AppAlertRow> get() = receiving + sections.flatMap { it.rows }
}

internal data class AppStoreSources(
    val accounts: List<AccountModel>,
    val apps: List<AppModel>,
    val hooks: List<AppStoreHook>,
    val revenueHooks: List<PushHook>,
    val project: StackProject?,
    val deliveries: Map<String, DeliveryState> = emptyMap(),
)

private val AccountModel.limit: StringResource?
    get() = when {
        isAppleIdSession -> Res.string.app_store_connect_alerts_need_an_account
        origin != AccountOrigin.CREATED -> Res.string.alerts_work_only_with_accounts_you_added
        else -> null
    }

internal fun AppStoreSources.toAlerts(target: PushTarget): AppStoreAlerts {
    val own = accounts
        .filter { it.providerType == ProviderType.APPLE && (target.accountId == null || it.id == target.accountId) }
        .sortedBy { it.name.lowercase() }
    val items = if (target.projectId == null) null else project?.pushItems().orEmpty()
    val byAccount = own
        .associateWith { account -> rowsOf(account, target, hasName = target.accountId == null && own.size > 1) }
        .mapValues { (_, rows) ->
            rows.filter { row ->
                (target.itemId == null || row.appId == target.itemId) &&
                    (items == null || ItemKey.of(ProviderType.APPLE, row.accountId, row.appId) in items)
            }
        }
    val isLimited = target.isLimited
    val sections = byAccount.mapNotNull { (account, rows) ->
        // The header of the section names the account.
        val off = rows.filter { !it.isReceiving }.map { it.copy(accountName = null) }
        val isEmpty = rows.isEmpty() && !isLimited
        AppAccountSection(account.id, account.name, account.limit, off, isEmpty).takeIf { off.isNotEmpty() || isEmpty }
    }
    return AppStoreAlerts(
        title = if (target.itemId != null) {
            byAccount.values
                .flatten()
                .firstOrNull()
                ?.name ?: own.firstOrNull()?.name
        } else {
            own.firstOrNull()?.name.takeIf { target.accountId != null }
        },
        isOneApp = target.itemId != null,
        isLimited = isLimited,
        hasAccounts = own.isNotEmpty(),
        receiving = byAccount.values
            .flatten()
            .filter { it.isReceiving }
            .sortedBy { it.name.lowercase() },
        sections = sections,
    )
}

private fun AppStoreSources.rowsOf(account: AccountModel, target: PushTarget, hasName: Boolean): List<AppAlertRow> {
    val on = hooks.filter { it.hook.accountId == account.id }.associateBy { it.app.appId }
    val sold = revenueHooks.filter { it.accountId == account.id }.associateBy { it.apps.first().appId }
    val listed = apps.filter { it.accountId == account.id }.associateBy { it.id }
    // Asked for by name, an archived app shows too: it can still be turned on.
    val shown = listed.values.filter { target.isLimited || (!it.isArchived && account.allowsApp(it.bundleId)) }.map { it.id }
    return (shown + on.keys + sold.keys)
        .distinct()
        .map { id ->
            val app = listed[id]
            AppAlertRow(
                accountId = account.id,
                appId = id,
                // One that is on stays, also when the account no longer lists it.
                name = app?.name ?: on[id]?.app?.name ?: sold[id]
                    ?.apps
                    ?.first()
                    ?.name
                    .orEmpty(),
                bundleId = app?.bundleId,
                iconUrl = app?.iconUrl,
                accountName = account.name.takeIf { hasName },
                hook = on[id],
                revenueHook = sold[id],
                canTurnOn = account.limit == null,
                isFavorite = app?.isFavorite == true,
                delivery = on[id]?.let { deliveries[it.hook.hookId] },
            )
        }.sortedWith(compareBy({ !it.isFavorite }, { it.name.lowercase() }))
}
