package one.zerosixteen.stackconnect.core.push.hooks

import io.github.r1b2ns.stackcore.WebhookDeliveryInfo
import io.github.r1b2ns.stackcore.WebhookDeliveryState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AppStoreDeliveryRecoveryRecord
import one.zerosixteen.stackconnect.core.model.PushHook
import one.zerosixteen.stackconnect.core.model.PushHookApp
import one.zerosixteen.stackconnect.core.model.PushHookKind
import one.zerosixteen.stackconnect.core.sync.deletion.RemovedHooks
import one.zerosixteen.stackconnect.core.sync.deletion.WebhookLeftover
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/** An app of App Store Connect with alerts on, and its webhook when it was read. */
data class AppStoreHook(val hook: PushHook, val webhook: AppStoreWebhookState?) {
    val app: PushHookApp get() = hook.apps.first()

    /** Someone turned the webhook off in App Store Connect. */
    val isWebhookOff: Boolean get() = webhook?.isEnabled == false
}

/** The last thing App Store Connect sent for an app. */
data class AppStoreDelivery(
    val date: Instant?,
    val state: State,
    val httpStatus: Int? = null,
    /** What the server said, without addresses. */
    val reason: String? = null,
) {
    enum class State { SUCCEEDED, PENDING, FAILED }

    companion object {
        private const val LONGEST_REASON = 60
        private val address = Regex("""[A-Za-z][A-Za-z0-9+.\-]*://\S+|\b[\w\-]+(\.[\w\-]+)+(:\d+)?(/\S*)?""")
        private val emptyPair = Regex("""\(\s*\)|\[\s*]|<\s*>|"\s*"|'\s*'""")
        private val spaces = Regex("""\s+""")
        private const val EDGES = " .:;,-–—"

        /** The address of the push service never shows: a message can carry it. */
        internal fun shortReason(message: String?): String? {
            val text = message
                .orEmpty()
                .replace(address, " ")
                .replace(emptyPair, " ")
                .replace(spaces, " ")
                .trim { it in EDGES }
            if (text.length <= LONGEST_REASON) return text.ifEmpty { null }
            return text.take(LONGEST_REASON - 1).trim { it in EDGES } + "…"
        }
    }
}

/** The apps of App Store Connect whose alerts reach this device. Calls throw a [PushFailure]. */
class AppStorePush(
    private val registrar: AppStoreWebhookRegistrar,
    private val store: PushHookStore,
    private val preferences: AlertPreferences,
    private val caches: CacheStore,
    private val clock: Clock,
) {
    private val log = StackLog.tag("AppStorePush")
    private val changes = Mutex()

    val apps: Flow<List<AppStoreHook>> = combine(
        store.observe(PushHookKind.APP_STORE),
        caches.observeAll(AppStoreWebhookState.type),
    ) { hooks, states -> hooks.map { hook -> AppStoreHook(hook, states.find { it.hookId == hook.hookId }) } }

    suspend fun enable(account: AccountModel, app: PushHookApp): PushHook = changes.withLock { register(account, app) }

    private suspend fun register(account: AccountModel, app: PushHookApp): PushHook {
        val old = store.of(PushHookKind.APP_STORE).filter { it.accountId == account.id && it.apps.first().appId == app.appId }
        val made = registrar.register(account, app, AppStoreWebhookEvents.wanted(preferences.read()))
        save(made)
        old.filter { it.hookId != made.hook.hookId }.forEach { forget(it) }
        return made.hook
    }

    suspend fun disable(account: AccountModel, hook: PushHook) = changes.withLock {
        registrar.unregister(account, hook)
        forget(hook)
    }

    /** Makes again a webhook that somebody deleted in App Store Connect. */
    suspend fun recreate(account: AccountModel, hook: PushHook): PushHook = changes.withLock {
        val _ = attempt({ log.w { "Leftovers of a deleted webhook stay: $it" } }) { registrar.unregister(account, hook) }
        register(account, hook.apps.first())
    }

    suspend fun removeAll(account: AccountModel): RemovedHooks = changes.withLock {
        val owned = store.of(PushHookKind.APP_STORE).filter { it.accountId == account.id }
        val leftovers = owned.mapNotNull { hook ->
            val isGone = attempt({ log.w { "Webhook of a deleted account not removed: $it" } }) { registrar.unregister(account, hook) }
            forget(hook)
            // App Store Connect has no page for the webhooks of an app.
            WebhookLeftover(hook.apps.first().name, itemId = hook.hookId).takeIf { !isGone }
        }
        RemovedHooks(owned.size, leftovers)
    }

    /** Asks App Store Connect for a test delivery: its alert arrives like any other. */
    suspend fun sendTest(account: AccountModel, hook: PushHook) = registrar.ping(account, hook)

    /** Also learns whether the webhook is still there and on. `null` without a delivery in the last seven days. */
    suspend fun lastDelivery(account: AccountModel, hook: PushHook): AppStoreDelivery? {
        saveState(hook, registrar.refresh(account, hook))
        val last = deliveries(account, hook, clock.now() - window).maxByOrNull { it.date ?: Instant.DISTANT_PAST } ?: return null
        val state = when (last.deliveryState) {
            WebhookDeliveryState.Succeeded -> AppStoreDelivery.State.SUCCEEDED
            WebhookDeliveryState.Failed -> AppStoreDelivery.State.FAILED
            else -> AppStoreDelivery.State.PENDING
        }
        return AppStoreDelivery(last.date, state, last.responseStatusCode, AppStoreDelivery.shortReason(last.errorMessage))
    }

    private suspend fun deliveries(account: AccountModel, hook: PushHook, since: Instant): List<WebhookDeliveryInfo> =
        registrar.withWebhook(account, hook) { connection, webhook ->
            connection.webhookDeliveries(webhook, since, DELIVERIES).getOrThrow()
        }

    /** Brings the webhooks in line with what the user wants to hear of. */
    suspend fun alignEvents() = changes.withLock {
        val events = AppStoreWebhookEvents.wanted(preferences.read())
        for (hook in store.of(PushHookKind.APP_STORE)) {
            val account = store.account(hook.accountId) ?: continue
            val _ = attempt({ log.w { "Event types of a webhook not changed: $it" } }) {
                registrar.updateEvents(account, hook, events)?.let { saveState(hook, it) }
            }
        }
    }

    /** `false` when some webhook could not be made again. */
    suspend fun rebuild(): Boolean = changes.withLock {
        val events = AppStoreWebhookEvents.wanted(preferences.read())
        val hooks = store.of(PushHookKind.APP_STORE)
        val rebuilt = hooks.count { hook ->
            val account = store.account(hook.accountId) ?: return@count true
            settled({ log.w { "Webhook not moved to a new hook: $it" } }) {
                val made = registrar.move(account, hook, events)
                save(made)
                if (made.hook.hookId != hook.hookId) forget(hook)
            }
        }
        log.i { "Webhooks moved to new hooks: $rebuilt of ${hooks.size}" }
        rebuilt == hooks.size
    }

    /** Asks App Store Connect to send again what did not arrive in the last week, once each. */
    suspend fun resendFailed() {
        val hooks = store.of(PushHookKind.APP_STORE)
        if (hooks.isEmpty()) return
        val now = clock.now()
        val oldest = now - window
        val record =
            caches.find(CacheTypes.appStoreDeliveryRecovery, CacheIds.APP_STORE_DELIVERY_RECOVERY) ?: AppStoreDeliveryRecoveryRecord()
        val checked = record.lastCheckedAt.toMutableMap()
        val resent = record.resent.toMutableMap()
        // The one checked longest ago first: a sync can end before the last one.
        for (hook in hooks.sortedBy { checked[it.hookId] ?: Instant.DISTANT_PAST }) {
            val account = store.account(hook.accountId) ?: continue
            val since = maxOf((checked[hook.hookId] ?: oldest) - margin, oldest)
            val _ = attempt({ log.w { "Deliveries not read: $it" } }) {
                val deliveries = deliveries(account, hook, since)
                val done = resent[hook.hookId].orEmpty().toSet() intersect deliveries.map { it.id }.toSet()
                resent[hook.hookId] = (done + resend(account, hook, deliveries.filter { it.id !in done })).sorted()
                checked[hook.hookId] = now
            }
        }
        val ids = hooks.map { it.hookId }.toSet()
        val updated = AppStoreDeliveryRecoveryRecord(checked.filterKeys { it in ids }, resent.filterKeys { it in ids })
        val _ = caches.save(CacheTypes.appStoreDeliveryRecovery, CacheIds.APP_STORE_DELIVERY_RECOVERY, updated, accountId = null)
    }

    private suspend fun resend(account: AccountModel, hook: PushHook, deliveries: List<WebhookDeliveryInfo>): List<String> =
        deliveries
            .filter { it.deliveryState == WebhookDeliveryState.Failed && it.redelivery != true }
            .filter { delivery ->
                attempt({ log.w { "Delivery not sent again: $it" } }) {
                    registrar.withWebhook(account, hook) { connection, _ -> connection.redeliver(delivery.id).getOrThrow() }
                }
            }.map { it.id }

    private suspend fun save(made: AppStoreWebhookRegistrar.Registered) {
        saveState(made.hook, made.state)
        store.save(made.hook)
    }

    private suspend fun saveState(hook: PushHook, state: AppStoreWebhookState) {
        val _ = caches.save(AppStoreWebhookState.type, AppStoreWebhookState.cacheId(hook.hookId), state, hook.accountId)
    }

    private suspend fun forget(hook: PushHook) {
        store.remove(hook.hookId)
        caches.delete(AppStoreWebhookState.type, AppStoreWebhookState.cacheId(hook.hookId))
    }

    private val WebhookDeliveryInfo.date: Instant?
        get() = (createdDate ?: sentDate)?.let(Instant::parseOrNull)

    private companion object {
        const val DELIVERIES = 200

        /** What App Store Connect can still send again. */
        val window = 7.days
        val margin = 1.days
    }
}
