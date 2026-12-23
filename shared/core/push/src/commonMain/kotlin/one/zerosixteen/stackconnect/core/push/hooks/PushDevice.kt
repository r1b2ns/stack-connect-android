package one.zerosixteen.stackconnect.core.push.hooks

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.consumeEach
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.push.PushTokens
import one.zerosixteen.stackconnect.core.push.relay.PushRelay
import one.zerosixteen.stackconnect.core.push.relay.RelayError
import one.zerosixteen.stackconnect.core.push.relay.RelayEvent
import one.zerosixteen.stackconnect.core.push.relay.RelayStore

/** Whether the user lets this app show notifications. */
interface NotificationAccess {
    val isAllowed: StateFlow<Boolean>

    /** Reads it again: Android does not tell of a change. */
    fun refresh()

    /** The page of the system for the notifications of this app. */
    fun openSettings()
}

/** Tries again what the push service did not hear, also after the app is closed. */
fun interface RefreshLater {
    fun refreshLater()
}

/**
 * Keeps this device on the push service while it may show notifications, with the address messages go to. Without the
 * permission the address is taken back, so that nothing is sent for nothing.
 */
class PushDevice(
    private val relay: PushRelay,
    private val store: RelayStore,
    private val tokens: PushTokens,
    private val access: NotificationAccess,
    private val keeper: HookKeeper,
    private val later: RefreshLater,
    private val scope: CoroutineScope,
) {
    private val log = StackLog.tag("Push")
    private val refreshing = Mutex()
    private val requests = Channel<Unit>(Channel.CONFLATED)

    /** @param isAppActive the permission can change while the app is behind */
    fun start(isAppActive: Flow<Boolean>) {
        if (!relay.isConfigured) return
        scope.launch { requests.consumeEach { if (!refresh()) later.refreshLater() } }
        scope.launch {
            isAppActive.distinctUntilChanged().filter { it }.collect {
                access.refresh()
                requestRefresh()
            }
        }
        scope.launch { access.isAllowed.collect { requestRefresh() } }
        scope.launch { relay.events.filter { it == RelayEvent.HOOKS_LOST }.collect { requestRefresh() } }
    }

    fun requestRefresh() {
        val _ = requests.trySend(Unit)
    }

    /** `false` when the push service could not be told: another try can help. */
    suspend fun refresh(): Boolean = refreshing.withLock {
        if (!relay.isConfigured) return@withLock true
        val isAllowed = access.isAllowed.first()
        val isTold = try {
            if (isAllowed && relay.identity() == null) {
                val _ = relay.ensureRegistered(tokens.current())
            }
            if (relay.identity() == null) return@withLock true
            if (!isAllowed) {
                if (store.lastToken() != null) relay.updateAlertToken(null)
            } else {
                tokens.current()?.let { relay.updateAlertToken(it) }
            }
            true
        } catch (error: RelayError) {
            log.w { "The address of this device was not brought up to date: ${error.category}" }
            !error.isRetryable
        }
        keeper.rebuildLost()
        keeper.alignOnce()
        isTold
    }
}
