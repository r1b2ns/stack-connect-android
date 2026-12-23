package one.zerosixteen.stackconnect.core.push.hooks

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountOrigin
import one.zerosixteen.stackconnect.core.model.GooglePlayCredentials
import one.zerosixteen.stackconnect.core.model.PushHook
import one.zerosixteen.stackconnect.core.model.PushHookApp
import one.zerosixteen.stackconnect.core.model.PushHookKind
import one.zerosixteen.stackconnect.core.providers.ConnectionFactory
import one.zerosixteen.stackconnect.core.providers.firebase.PubSubConnection
import one.zerosixteen.stackconnect.core.providers.google.ServiceAccountFile
import one.zerosixteen.stackconnect.core.push.relay.PushRelay
import one.zerosixteen.stackconnect.core.push.relay.RelayError
import one.zerosixteen.stackconnect.core.push.relay.RelayPlayHook
import one.zerosixteen.stackconnect.core.push.relay.RelayPlayHookApp
import one.zerosixteen.stackconnect.core.push.relay.RelayPlayHookChanges
import one.zerosixteen.stackconnect.core.push.relay.RelayPlayHookRequest
import one.zerosixteen.stackconnect.core.secrets.SecretKeys
import one.zerosixteen.stackconnect.core.secrets.SecretRead
import one.zerosixteen.stackconnect.core.secrets.SecretStore
import one.zerosixteen.stackconnect.core.secrets.readObject
import one.zerosixteen.stackconnect.core.sync.deletion.RemovedHooks
import one.zerosixteen.stackconnect.core.sync.deletion.WebhookLeftover
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class PlayRevenueParts(
    val relay: PushRelay,
    val factory: ConnectionFactory,
    val secrets: SecretStore,
    val store: PushHookStore,
    val clock: Clock,
)

/**
 * The accounts of Google Play that tell the push service of their sales: their notifications go to a topic of the Google
 * Cloud project of the key, and a subscription of it delivers them. The address of that subscription carries a secret: it
 * is used once and never kept. Calls throw a [PushFailure].
 */
class PlayRevenuePush(private val parts: PlayRevenueParts) {
    private val log = StackLog.tag("PlayRevenueAlerts")
    private val relay = parts.relay
    private val store = parts.store
    private val changes = Mutex()

    /** One for each account. */
    val hooks: Flow<List<PushHook>> = store.observe(PushHookKind.GOOGLE_PLAY_REVENUE)

    private class Cloud(val projectId: String, val connection: PubSubConnection)

    suspend fun enable(account: AccountModel, apps: List<PushHookApp>, categories: Map<PlayAlertKind, Boolean>): PushHook = changes
        .withLock {
            if (account.origin != AccountOrigin.CREATED) throw StoreHookRefusals.importedPlayAccount()
            val followed = apps.distinctBy { it.appId }.take(MAX_APPS)
            if (followed.isEmpty()) throw StoreHookRefusals.noApps()
            val wanted = categories.mapKeys { it.key.raw }
            withCloud(account) { cloud ->
                val _ = relay.ensureRegistered()
                val hook = relay.registerPlayHook(RelayPlayHookRequest(account.id, followed.map { RelayPlayHookApp(it.appId) }, wanted))
                orUndo({ attempt { relay.deleteRevenueHook(hook.hookId) } }) {
                    val _ = cloud.connection.createTopic(cloud.projectId, TOPIC).getOrThrow()
                    cloud.connection.allowGooglePlay(cloud.projectId, TOPIC).getOrThrow()
                    cloud.connection.savePushSubscription(cloud.projectId, subscriptionId(hook.hookId), TOPIC, hook.endpoint()).getOrThrow()
                }
                val old = store.of(PushHookKind.GOOGLE_PLAY_REVENUE).filter { it.accountId == account.id && it.hookId != hook.hookId }
                val saved = PushHook(
                    hookId = hook.hookId,
                    kind = PushHookKind.GOOGLE_PLAY_REVENUE,
                    accountId = account.id,
                    apps = followed,
                    enabledAt = parts.clock.now(),
                    projectId = cloud.projectId,
                    subscriptionId = subscriptionId(hook.hookId),
                    categories = hook.categories.ifEmpty { wanted },
                    testReceived = hook.testReceived,
                    lastTestAt = hook.lastTestAt?.let(::instant),
                )
                store.save(saved)
                old.forEach { store.remove(it.hookId) }
                log.i { "Revenue alerts on (${followed.size} apps)" }
                saved
            }
        }

    private fun RelayPlayHook.endpoint(): String = url?.ifEmpty { null } ?: throw RelayError.InvalidResponse()

    suspend fun disable(account: AccountModel, hook: PushHook) = changes.withLock { turnOff(account, hook) }

    /** The topic stays: Play Console points at it, and other tools may read it. */
    private suspend fun turnOff(account: AccountModel, hook: PushHook) {
        try {
            withCloud(account) { it.connection.deleteSubscription(hook.projectId.orEmpty(), hook.subscriptionId.orEmpty()).getOrThrow() }
        } catch (failure: PushFailure) {
            if (failure.isRetryable) throw failure
            log.w { "The subscription stays in Google Cloud: ${failure.category.value}" }
        }
        failing({ pubSubFailure(it, hook.projectId.orEmpty()) }) { ignoringGone { relay.deleteRevenueHook(hook.hookId) } }
        store.remove(hook.hookId)
        log.i { "Revenue alerts off" }
    }

    suspend fun setCategories(hook: PushHook, categories: Map<PlayAlertKind, Boolean>): PushHook = changes.withLock {
        val wanted = categories.mapKeys { it.key.raw }
        val answer = failing({ pubSubFailure(it, hook.projectId.orEmpty()) }) {
            relay.updatePlayHook(hook.hookId, RelayPlayHookChanges(categories = wanted))
        }
        val changed = hook.copy(categories = answer.categories.ifEmpty { hook.categories + wanted })
        store.save(changed)
        changed
    }

    /**
     * Waits for the test notification that the user sends in Play Console. `null` when none came in time. An earlier test does
     * not count: its date is not after the one that is known.
     */
    suspend fun awaitTest(hook: PushHook): PushHook? {
        repeat(TEST_READS) { read ->
            if (read > 0) delay(testInterval)
            val answer = try {
                relay.playHook(hook.hookId)
            } catch (error: RelayError) {
                if (!error.isRetryable) throw PushFailure.of(error)
                return@repeat
            }
            val date = answer.lastTestAt?.let(::instant)
            val isNew = date != null && (hook.lastTestAt?.let { date > it } ?: true)
            if (answer.testReceived && isNew) {
                log.i { "Test notification received" }
                return hook.copy(testReceived = true, lastTestAt = date).also { store.save(it) }
            }
        }
        return null
    }

    suspend fun removeAll(account: AccountModel): RemovedHooks = changes.withLock {
        val owned = store.of(PushHookKind.GOOGLE_PLAY_REVENUE).filter { it.accountId == account.id }
        val leftovers = owned.mapNotNull { hook ->
            val isGone = attempt({ log.w { "Hook of a deleted account not removed: $it" } }) { turnOff(account, hook) }
            store.remove(hook.hookId)
            WebhookLeftover(account.name, itemId = hook.hookId).takeIf { !isGone }
        }
        RemovedHooks(owned.size, leftovers)
    }

    /** `false` when some hook could not be made again. */
    suspend fun rebuild(): Boolean = changes.withLock {
        store.of(PushHookKind.GOOGLE_PLAY_REVENUE).count { hook ->
            val account = store.account(hook.accountId)
            account != null && !settled({ log.w { "Revenue hook not made again: $it" } }) { move(account, hook) }
        } == 0
    }

    private suspend fun move(account: AccountModel, hook: PushHook) = withCloud(account) { cloud ->
        val _ = relay.ensureRegistered()
        val request = RelayPlayHookRequest(account.id, hook.apps.map { RelayPlayHookApp(it.appId) }, hook.categories.ifEmpty { null })
        val made = relay.registerPlayHook(request)
        val project = hook.projectId ?: cloud.projectId
        orUndo({ attempt { relay.deleteRevenueHook(made.hookId) } }) {
            cloud.connection.savePushSubscription(project, subscriptionId(made.hookId), TOPIC, made.endpoint()).getOrThrow()
        }
        val old = hook.subscriptionId
        if (old != null && old != subscriptionId(made.hookId)) {
            // It delivers to an address that is gone: harmless when it stays.
            val _ = cloud.connection.deleteSubscription(project, old)
        }
        store.replace(hook, hook.copy(hookId = made.hookId, projectId = project, subscriptionId = subscriptionId(made.hookId)))
    }

    @Suppress("ThrowsCount")
    private suspend fun <T> withCloud(account: AccountModel, block: suspend (Cloud) -> T): T {
        val credentials = when (val read = parts.secrets.readObject<GooglePlayCredentials>(SecretKeys.credentials(account.id))) {
            is SecretRead.Found -> read.value
            else -> throw pubSubFailure(AppError.Refused(AppError.Refused.Reason.MISSING_CREDENTIALS), projectId = "")
        }
        if (credentials.googleLoginId != null) throw StoreHookRefusals.serviceAccountRequired()
        val key = ServiceAccountFile.parse(credentials.serviceAccountJson)
        val projectId = key?.projectId ?: throw StoreHookRefusals.missingProject()
        return try {
            failing({ pubSubFailure(it, projectId, key.clientEmail) }) {
                parts.factory.pubSub(credentials.serviceAccountJson).use { block(Cloud(projectId, it)) }
            }
        } catch (failure: PushFailure) {
            throw failure.orTooManyRevenueHooks()
        }
    }

    companion object {
        const val TOPIC = "stackconnect-play-rtdn"
        const val MAX_APPS = 50
        private const val TEST_READS = 60
        private val testInterval = 3.seconds

        fun subscriptionId(hookId: String) = "$TOPIC-${hookId.take(8)}"

        /** What Play Console asks for. */
        fun topicName(projectId: String) = "projects/$projectId/topics/$TOPIC"

        private fun instant(seconds: Double) = Instant.fromEpochMilliseconds((seconds * 1000).toLong())
    }
}
