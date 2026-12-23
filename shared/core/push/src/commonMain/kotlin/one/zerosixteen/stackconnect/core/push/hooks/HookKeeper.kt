package one.zerosixteen.stackconnect.core.push.hooks

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.model.PushAlertCategory
import one.zerosixteen.stackconnect.core.push.relay.PushRelay
import one.zerosixteen.stackconnect.core.push.relay.RelayStore

/** Everything that sends alerts to this device. */
class PushSources(
    val code: CodePush,
    val appStore: AppStorePush,
    val appStoreRevenue: AppStoreRevenuePush,
    val playRevenue: PlayRevenuePush,
) {
    /** How many repositories, apps and accounts have something on. */
    val count: Flow<Int> =
        combine(code.subscriptions, appStore.apps, appStoreRevenue.hooks, playRevenue.hooks) { repositories, apps, sales, play ->
            repositories.size + apps.size + sales.size + play.size
        }
}

/** Keeps the hooks as the push service and the user want them. */
class HookKeeper(
    private val relay: PushRelay,
    private val store: RelayStore,
    private val preferences: AlertPreferences,
    private val sources: PushSources,
) {
    private val log = StackLog.tag("Push")
    private val rebuilding = Mutex()
    private var isAligned = false

    /** After the push service gave this device another owner: every hook of the old one is gone. Goes on at the next launch. */
    suspend fun rebuildLost() = rebuilding.withLock {
        if (!store.areHooksLost()) return@withLock
        val parts = listOf(
            sources.code.rebuild(),
            sources.appStore.rebuild(),
            sources.appStoreRevenue.rebuild(),
            sources.playRevenue.rebuild(),
        )
        val isDone = parts.all { it }
        if (isDone) store.setHooksLost(false)
        log.i { "Hooks made again: $isDone" }
    }

    /** Once in each process: an earlier change can have failed halfway, or a new version wants other events. */
    suspend fun alignOnce() {
        if (isAligned || relay.identity() == null || sources.count.first() == 0) return
        isAligned = true
        sources.code.alignEvents()
        sources.appStore.alignEvents()
    }

    /** Reads what the user wants to hear of. Throws a [PushFailure]. */
    suspend fun loadPreferences(): Map<PushAlertCategory, Boolean> = onPushService {
        relay.alertPreferences().also { preferences.save(it) }
    }

    /** Throws a [PushFailure] when the push service does not take them. The webhooks follow after it answered. */
    suspend fun setPreferences(changes: Map<PushAlertCategory, Boolean>): Map<PushAlertCategory, Boolean> {
        val saved = onPushService { relay.updateAlertPreferences(changes) }
        val previous = preferences.read()
        preferences.save(saved)
        sources.code.applyPreferences(previous, saved)
        sources.appStore.alignEvents()
        return saved
    }
}
