package one.zerosixteen.stackconnect.core.push.hooks

import one.zerosixteen.stackconnect.core.push.relay.PushRelay
import one.zerosixteen.stackconnect.core.sync.PostSyncPhase
import one.zerosixteen.stackconnect.core.sync.PostSyncStep
import one.zerosixteen.stackconnect.core.sync.SyncChange
import one.zerosixteen.stackconnect.core.sync.SyncMode

/** After the accounts: deliveries that failed go out again, and what a backup had on is turned on once its apps are here. */
class PushSyncStep(private val relay: PushRelay, private val appStore: AppStorePush, private val reconnection: PushReconnection) :
    PostSyncStep {
    override val phase = PostSyncPhase.PUSH

    override suspend fun run(mode: SyncMode, changes: SyncChange) {
        if (!relay.isConfigured || relay.identity() == null) return
        appStore.resendFailed()
        val _ = reconnection.reconnect()
    }
}
