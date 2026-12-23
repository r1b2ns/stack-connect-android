package one.zerosixteen.stackconnect.core.push.hooks

import io.github.r1b2ns.stackcore.WebhookCreate
import io.github.r1b2ns.stackcore.WebhookEventType
import io.github.r1b2ns.stackcore.WebhookInfo
import io.github.r1b2ns.stackcore.WebhookUpdate
import kotlinx.serialization.Serializable
import kotlinx.serialization.serializer
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.CacheType
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountOrigin
import one.zerosixteen.stackconnect.core.model.PushAlertCategory
import one.zerosixteen.stackconnect.core.model.PushHook
import one.zerosixteen.stackconnect.core.model.PushHookApp
import one.zerosixteen.stackconnect.core.model.PushHookKind
import one.zerosixteen.stackconnect.core.model.isAppleIdSession
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import one.zerosixteen.stackconnect.core.providers.appstore.AppStoreConnection
import one.zerosixteen.stackconnect.core.push.relay.PushRelay
import one.zerosixteen.stackconnect.core.push.relay.RelayAppStoreHookSummary
import one.zerosixteen.stackconnect.core.push.relay.RelayHook
import kotlin.time.Clock

/** What App Store Connect says of the webhook of a hook. Kept beside the hook, for the rows. */
@Serializable
data class AppStoreWebhookState(
    val hookId: String,
    val webhookId: String,
    /** `false` when someone turned it off in App Store Connect. */
    val isEnabled: Boolean = true,
    val eventTypes: List<String> = emptyList(),
) {
    companion object {
        val type = CacheType("AppStoreWebhookState", serializer())

        fun cacheId(hookId: String) = "ascpush.webhook.$hookId"
    }
}

/** The event types a webhook carries: each delivery costs, so only what somebody wants to hear of. */
internal object AppStoreWebhookEvents {
    /** The review of a version is always followed, for its live notification. */
    private val all: List<Pair<WebhookEventType, PushAlertCategory?>> = listOf(
        WebhookEventType.AppStoreVersionAppVersionStateUpdated to null,
        WebhookEventType.BuildUploadStateUpdated to PushAlertCategory.BUILD_PROCESSING,
        WebhookEventType.BuildBetaDetailExternalBuildStateUpdated to PushAlertCategory.TESTFLIGHT_REVIEW,
        WebhookEventType.BetaFeedbackScreenshotSubmissionCreated to PushAlertCategory.TESTFLIGHT_FEEDBACK,
        WebhookEventType.BetaFeedbackCrashSubmissionCreated to PushAlertCategory.TESTFLIGHT_FEEDBACK,
    )

    fun wanted(preferences: Map<PushAlertCategory, Boolean>): List<WebhookEventType> =
        all.filter { (_, category) -> category == null || preferences[category] ?: category.isOnByDefault }.map { it.first }

    /** A name for the comparison only. */
    fun name(type: WebhookEventType): String = if (type is WebhookEventType.Unknown) type.toString() else type::class.simpleName.orEmpty()
}

/** The webhook of one app, on App Store Connect and on the push service. Every call throws a [PushFailure]. */
class AppStoreWebhookRegistrar(
    private val relay: PushRelay,
    private val connections: AccountConnections,
    private val caches: CacheStore,
    private val clock: Clock,
) {
    private val log = StackLog.tag("AppStorePush")

    class Registered(val hook: PushHook, val state: AppStoreWebhookState)

    suspend fun register(account: AccountModel, app: PushHookApp, events: List<WebhookEventType>): Registered = failing(::appStoreFailure) {
        val connection = connection(account)
        val name = webhookName(relay.ensureRegistered().ownerId)
        val relayHooks = knownHooks()
        val addresses = relayHooks.map { it.url }.toSet()
        // By the name of this device, or by an address of it when somebody renamed it. Every other webhook is left alone.
        val ours = connection
            .webhooks(app.appId)
            .getOrThrow()
            .filter { it.name == name || (it.name.orEmpty().startsWith(NAME) && it.url in addresses) }
        val made = make(connection, account, app, ours.firstOrNull(), name, events)
        ours.drop(1).forEach { connection.deleteWebhook(it.id) }
        val old = ours.mapNotNull { it.url }.toSet() - made.hook.url.orEmpty()
        relayHooks.filter { it.url in old }.forEach { attempt { relay.deleteAppStoreHook(it.hookId) } }
        log.i { "Webhook ready (${events.size} event types, reused: ${ours.isNotEmpty()})" }
        made
    }

    private suspend fun knownHooks(): List<RelayAppStoreHookSummary> {
        var hooks = emptyList<RelayAppStoreHookSummary>()
        val _ = attempt { hooks = relay.appStoreHooks() }
        return hooks
    }

    private suspend fun make(
        connection: AppStoreConnection,
        account: AccountModel,
        app: PushHookApp,
        reused: WebhookInfo?,
        name: String,
        events: List<WebhookEventType>,
    ): Registered {
        val hook = relay.createAppStoreHook()
        val webhook =
            orUndo({ attempt { relay.deleteAppStoreHook(hook.hookId) } }) { write(connection, app.appId, reused?.id, hook, name, events) }
        val saved = PushHook(hook.hookId, PushHookKind.APP_STORE, account.id, listOf(app), hook.url, clock.now())
        return Registered(saved, webhook.toState(hook.hookId))
    }

    private suspend fun write(
        connection: AppStoreConnection,
        appId: String,
        reused: String?,
        hook: RelayHook,
        name: String,
        events: List<WebhookEventType>,
    ): WebhookInfo {
        val answer = if (reused == null) {
            connection.createWebhook(WebhookCreate(appId, name, hook.url, hook.secret, events, enabled = true))
        } else {
            connection.updateWebhook(reused, WebhookUpdate(name, hook.url, hook.secret, events, enabled = true))
        }
        return answer.orReadBack { connection.webhooks(appId).getOrNull()?.find { it.url == hook.url } }
    }

    /** Points the webhook at a new hook, after the push service forgot the old one. */
    suspend fun move(account: AccountModel, hook: PushHook, events: List<WebhookEventType>): Registered = failing(::appStoreFailure) {
        val connection = connection(account)
        val app = hook.apps.first()
        val name = webhookName(relay.ensureRegistered().ownerId)
        val existing = connection.webhooks(app.appId).getOrThrow()
        val known = state(hook)?.webhookId
        val match = existing.find { it.id == known }
            ?: existing.find { it.name == name }
            ?: existing.find { it.name.orEmpty().startsWith(NAME) }
        val made = make(connection, account, app, match, name, events)
        Registered(made.hook.copy(enabledAt = hook.enabledAt), made.state)
    }

    /**
     * A webhook that stays, for want of a role, delivers to an address that refuses it. When App Store Connect does not
     * answer nothing changes, and it can be tried again.
     */
    suspend fun unregister(account: AccountModel, hook: PushHook) = failing(::appStoreFailure) {
        try {
            removeWebhook(account, hook)
        } catch (error: AppError) {
            if (error.isUnanswered) throw error
            log.w { "Webhook left on App Store Connect: ${error::class.simpleName}" }
        } catch (failure: PushFailure) {
            // The account can no longer manage webhooks at all.
            log.w { "Webhook left on App Store Connect: ${failure.category.value}" }
        }
        ignoringGone { relay.deleteAppStoreHook(hook.hookId) }
        log.i { "Webhook removed" }
    }

    private suspend fun removeWebhook(account: AccountModel, hook: PushHook) {
        val connection = connection(account)
        val webhook = webhookId(connection, hook) ?: return
        val error = connection.deleteWebhook(webhook).errorOrNull()
        if (error == null || error is AppError.NotFound) return
        // An answer with an error can still mean that it is gone.
        val left = if (error.isServerError) connection.webhooks(hook.apps.first().appId).getOrNull() else null
        if (left == null || left.any { it.id == webhook }) throw error
    }

    /** `null` when it had them already. */
    suspend fun updateEvents(account: AccountModel, hook: PushHook, events: List<WebhookEventType>): AppStoreWebhookState? =
        failing({ appStoreFailure(it, isWebhookCall = true) }) {
            val wanted = events.map(AppStoreWebhookEvents::name).toSet()
            val known = state(hook)
            if (known != null && (!known.isEnabled || known.eventTypes.toSet() == wanted)) return@failing null
            val connection = connection(account)
            val webhook = webhookId(connection, hook) ?: throw AppError.NotFound()
            val change = WebhookUpdate(name = null, url = null, secret = null, eventTypes = events, enabled = null)
            connection
                .updateWebhook(webhook, change)
                .orReadBack {
                    val current = connection.webhook(webhook).getOrNull()
                    current?.takeIf { it.eventTypes.map(AppStoreWebhookEvents::name).toSet() == wanted }
                }.toState(hook.hookId)
        }

    /** What App Store Connect says of it now. */
    suspend fun refresh(account: AccountModel, hook: PushHook): AppStoreWebhookState =
        failing({ appStoreFailure(it, isWebhookCall = true) }) {
            val connection = connection(account)
            val webhook = webhookId(connection, hook) ?: throw AppError.NotFound()
            connection.webhook(webhook).getOrThrow().toState(hook.hookId)
        }

    suspend fun ping(account: AccountModel, hook: PushHook) = failing({ appStoreFailure(it, isWebhookCall = true) }) {
        if (state(hook)?.isEnabled == false) throw StoreHookRefusals.webhookOff()
        val connection = connection(account)
        val _ = connection.pingWebhook(webhookId(connection, hook) ?: throw AppError.NotFound()).getOrThrow()
    }

    suspend fun <T> withWebhook(account: AccountModel, hook: PushHook, block: suspend (AppStoreConnection, String) -> T): T =
        failing({ appStoreFailure(it, isWebhookCall = true) }) {
            val connection = connection(account)
            block(connection, webhookId(connection, hook) ?: throw AppError.NotFound())
        }

    suspend fun state(hook: PushHook): AppStoreWebhookState? =
        caches.find(AppStoreWebhookState.type, AppStoreWebhookState.cacheId(hook.hookId))

    /** What was kept, else the webhook that delivers to the address of the hook. */
    private suspend fun webhookId(connection: AppStoreConnection, hook: PushHook): String? = state(hook)?.webhookId
        ?: connection
            .webhooks(hook.apps.first().appId)
            .getOrThrow()
            .find { it.url == hook.url }
            ?.id

    private suspend fun connection(account: AccountModel): AppStoreConnection = appStoreConnection(connections, account)

    private fun WebhookInfo.toState(hookId: String) =
        AppStoreWebhookState(hookId, id, enabled ?: true, eventTypes.map(AppStoreWebhookEvents::name))

    companion object {
        private const val NAME = "StackConnect"

        fun webhookName(ownerId: String) = "$NAME ${ownerId.take(8)}"
    }
}

/** Only for accounts of this device with a key: a shared key would give every device of a team its own webhooks. */
internal suspend fun appStoreConnection(connections: AccountConnections, account: AccountModel): AppStoreConnection {
    if (account.origin != AccountOrigin.CREATED) throw StoreHookRefusals.importedAppStoreAccount()
    if (account.isAppleIdSession) throw StoreHookRefusals.apiKeyRequired()
    return connections.appStore(account.id).getOrThrow()
}

/** App Store Connect sometimes makes a change and answers an error: [read] finds out. */
internal suspend fun <T : Any> Outcome<T>.orReadBack(read: suspend () -> T?): T {
    val error = (this as? Outcome.Failure)?.error ?: return getOrThrow()
    if (!error.isServerError) throw error
    return read() ?: throw error
}
