package one.zerosixteen.stackconnect.core.push.hooks

import io.github.r1b2ns.stackcore.AppServerNotificationUrls
import io.github.r1b2ns.stackcore.AppServerNotificationUrlsUpdate
import io.github.r1b2ns.stackcore.ServerNotificationFieldChange
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.PushHook
import one.zerosixteen.stackconnect.core.model.PushHookApp
import one.zerosixteen.stackconnect.core.model.PushHookKind
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import one.zerosixteen.stackconnect.core.providers.appstore.AppStoreConnection
import one.zerosixteen.stackconnect.core.push.RelayAccess
import one.zerosixteen.stackconnect.core.push.relay.PushRelay
import java.net.URI
import java.net.URISyntaxException
import kotlin.time.Clock

sealed interface AppStoreRevenueOutcome {
    data class Enabled(val hook: PushHook) : AppStoreRevenueOutcome

    /** The app already tells another server of its sales: that is never replaced. */
    data object UrlInUse : AppStoreRevenueOutcome
}

class AppStoreRevenueParts(
    val relay: PushRelay,
    val connections: AccountConnections,
    val store: PushHookStore,
    val access: RelayAccess,
    val clock: Clock,
)

/**
 * The apps of the App Store that tell the push service of their sales, through the App Store Server Notifications. It fills
 * an empty address only, and clears only its own. Calls throw a [PushFailure].
 */
class AppStoreRevenuePush(private val parts: AppStoreRevenueParts) {
    private val log = StackLog.tag("RevenueAlerts")
    private val relay = parts.relay
    private val store = parts.store
    private val changes = Mutex()

    val hooks: Flow<List<PushHook>> = store.observe(PushHookKind.APP_STORE_REVENUE)

    suspend fun enable(account: AccountModel, app: PushHookApp): AppStoreRevenueOutcome = changes.withLock {
        try {
            failing(::appStoreFailure) { turnOn(account, app) }
        } catch (failure: PushFailure) {
            throw failure.orTooManyRevenueHooks()
        }
    }

    private suspend fun turnOn(account: AccountModel, app: PushHookApp): AppStoreRevenueOutcome {
        val connection = appStoreConnection(parts.connections, account)
        val addresses = connection.serverNotificationUrls(app.appId).getOrThrow().addresses
        val known = if (addresses.isEmpty()) null else ownHook(addresses)
        if (known != null) return AppStoreRevenueOutcome.Enabled(saved(account, app, known))
        // One of ours that the push service no longer has is replaced.
        if (!addresses.all(::isRelayAddress)) return AppStoreRevenueOutcome.UrlInUse
        val _ = relay.ensureRegistered()
        val hook = relay.createRevenueHook()
        orUndo({ attempt { relay.deleteRevenueHook(hook.hookId) } }) { setAddresses(connection, app.appId, hook.url, both) }
        log.i { "Revenue alerts on" }
        return AppStoreRevenueOutcome.Enabled(saved(account, app, hook.hookId to hook.url))
    }

    /** The app has this device's address already, as after it was turned on and the app data was lost. */
    private suspend fun ownHook(addresses: List<String>): Pair<String, String>? {
        if (relay.identity() == null) return null
        var hook: Pair<String, String>? = null
        val _ = attempt { hook = relay.revenueHooks().find { it.url in addresses }?.let { it.hookId to it.url } }
        return hook
    }

    private suspend fun saved(account: AccountModel, app: PushHookApp, hook: Pair<String, String>): PushHook {
        val old = store.of(PushHookKind.APP_STORE_REVENUE).filter { it.accountId == account.id && it.apps.first().appId == app.appId }
        val (id, url) = hook
        val saved = PushHook(id, PushHookKind.APP_STORE_REVENUE, account.id, listOf(app), url, parts.clock.now())
        store.save(saved)
        old.filter { it.hookId != id }.forEach { store.remove(it.hookId) }
        return saved
    }

    suspend fun disable(account: AccountModel, hook: PushHook) = changes.withLock { turnOff(account, hook) }

    private suspend fun turnOff(account: AccountModel, hook: PushHook) {
        failing(::appStoreFailure) {
            try {
                clearOwn(account, hook)
            } catch (error: AppError) {
                if (error.isUnanswered) throw error
                log.w { "The address stays on App Store Connect: ${error::class.simpleName}" }
            } catch (failure: PushFailure) {
                log.w { "The address stays on App Store Connect: ${failure.category.value}" }
            }
            ignoringGone { relay.deleteRevenueHook(hook.hookId) }
        }
        store.remove(hook.hookId)
        log.i { "Revenue alerts off" }
    }

    private suspend fun clearOwn(account: AccountModel, hook: PushHook) {
        val connection = appStoreConnection(parts.connections, account)
        val appId = hook.apps.first().appId
        val current = connection.serverNotificationUrls(appId).getOrThrow()
        val places = Places(current.productionUrl == hook.url, current.sandboxUrl == hook.url)
        if (places.isNone) return
        val _ = connection
            .updateServerNotificationUrls(
                appId,
                places.change(ServerNotificationFieldChange.Clear, version = null),
            ).getOrThrow()
    }

    /** Somebody changed the address in App Store Connect: it is off then. `true` when it was turned off here for that. */
    suspend fun reconcile(account: AccountModel, hook: PushHook): Boolean = changes.withLock {
        val current = failing(::appStoreFailure) {
            appStoreConnection(parts.connections, account).serverNotificationUrls(hook.apps.first().appId).getOrThrow()
        }
        if (hook.url in current.addresses) return@withLock false
        log.i { "The address was changed in App Store Connect: revenue alerts off" }
        val _ = attempt { ignoringGone { relay.deleteRevenueHook(hook.hookId) } }
        store.remove(hook.hookId)
        true
    }

    suspend fun removeAll(account: AccountModel) = changes.withLock {
        for (hook in store.of(PushHookKind.APP_STORE_REVENUE).filter { it.accountId == account.id }) {
            val _ = attempt({ log.w { "Revenue hook of a deleted account not removed: $it" } }) { turnOff(account, hook) }
            store.remove(hook.hookId)
        }
    }

    /** `false` when some address could not be changed to a new hook. */
    suspend fun rebuild(): Boolean = changes.withLock {
        store.of(PushHookKind.APP_STORE_REVENUE).count { hook ->
            val account = store.account(hook.accountId)
            account != null &&
                !settled({ log.w { "Revenue hook not made again: $it" } }) { failing(::appStoreFailure) { move(account, hook) } }
        } == 0
    }

    private suspend fun move(account: AccountModel, hook: PushHook) {
        val connection = appStoreConnection(parts.connections, account)
        val appId = hook.apps.first().appId
        val current = connection.serverNotificationUrls(appId).getOrThrow()
        val places = Places(isOurs(current.productionUrl, hook), isOurs(current.sandboxUrl, hook))
        if (places.isNone) {
            store.remove(hook.hookId)
            return
        }
        val _ = relay.ensureRegistered()
        val made = relay.createRevenueHook()
        orUndo({ attempt { relay.deleteRevenueHook(made.hookId) } }) { setAddresses(connection, appId, made.url, places) }
        store.replace(hook, hook.copy(hookId = made.hookId, url = made.url))
    }

    private suspend fun setAddresses(connection: AppStoreConnection, appId: String, url: String, places: Places) {
        val change = places.change(ServerNotificationFieldChange.Set(url), ServerNotificationFieldChange.Set(VERSION))
        val _ = connection.updateServerNotificationUrls(appId, change).orReadBack {
            connection.serverNotificationUrls(appId).getOrNull()?.takeIf { url in it.addresses }
        }
    }

    private fun isOurs(address: String?, hook: PushHook) =
        !address.isNullOrBlank() && (address == hook.url || isRelayAddress(address))

    /** Which of the two addresses of an app a change is about. */
    private class Places(val production: Boolean, val sandbox: Boolean) {
        val isNone: Boolean get() = !production && !sandbox

        fun change(url: ServerNotificationFieldChange, version: ServerNotificationFieldChange?): AppServerNotificationUrlsUpdate {
            val keep = ServerNotificationFieldChange.Keep
            return AppServerNotificationUrlsUpdate(
                productionUrl = if (production) url else keep,
                productionVersion = if (production) version ?: url else keep,
                sandboxUrl = if (sandbox) url else keep,
                sandboxVersion = if (sandbox) version ?: url else keep,
            )
        }
    }

    /** An address of the push service for one app: `<relay>/assn/<id>`. */
    internal fun isRelayAddress(address: String): Boolean {
        val relayUrl = parts.access.address ?: return false
        return try {
            val base = URI(relayUrl.trimEnd('/'))
            val url = URI(address.trim())
            val id = url.rawPath.orEmpty().removePrefix("${base.rawPath.orEmpty()}/assn/")
            url.scheme.equals(base.scheme, ignoreCase = true) &&
                url.rawAuthority.equals(base.rawAuthority, ignoreCase = true) &&
                url.rawQuery == null && id != url.rawPath && id.isNotEmpty() && '/' !in id
        } catch (_: URISyntaxException) {
            false
        }
    }

    private companion object {
        const val VERSION = "V2"
        val both = Places(production = true, sandbox = true)
        val AppServerNotificationUrls.addresses: List<String> get() = listOfNotNull(productionUrl, sandboxUrl).filter { it.isNotBlank() }
    }
}
