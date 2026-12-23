package one.zerosixteen.stackconnect.core.push

import kotlinx.coroutines.flow.MutableStateFlow
import one.zerosixteen.stackconnect.core.push.hooks.NotificationAccess
import one.zerosixteen.stackconnect.core.push.hooks.RefreshLater
import one.zerosixteen.stackconnect.core.push.live.LiveNotification
import one.zerosixteen.stackconnect.core.push.live.LiveNotifier
import one.zerosixteen.stackconnect.core.push.notify.Notifier
import one.zerosixteen.stackconnect.core.push.notify.PushChannel
import one.zerosixteen.stackconnect.core.push.notify.PushNotification
import one.zerosixteen.stackconnect.core.push.relay.DeviceKeyLost
import one.zerosixteen.stackconnect.core.push.relay.DeviceKeys
import one.zerosixteen.stackconnect.core.push.relay.DevicePublicKey
import one.zerosixteen.stackconnect.core.push.relay.IntegrityTokens
import one.zerosixteen.stackconnect.core.push.relay.IntegrityUnavailable
import org.koin.core.module.Module
import org.koin.dsl.binds
import org.koin.dsl.module
import kotlin.time.Instant

/** Messages reach phones only. */
internal actual val platformPushModule: Module = module {
    single<DeviceKeys> { NoDeviceKeys }
    single { IntegrityTokens { throw IntegrityUnavailable(isTransient = false) } }
    single<PushTokens>(OfThisDevice) { NoPushTokens }
    single { RefreshLater {} }
    single { NoNotifier } binds arrayOf(Notifier::class, LiveNotifier::class)
    single<NotificationAccess> { NoNotificationAccess }
}

private object NoNotifier : Notifier, LiveNotifier {
    override suspend fun show(notification: PushNotification) = Unit

    override suspend fun show(notification: LiveNotification) = Unit

    override fun cancel(tag: String) = Unit

    override fun scheduleStale(key: String, at: Instant) = Unit

    override fun isBlocked(channel: PushChannel) = false

    override fun openSettings(channel: PushChannel) = Unit
}

private object NoNotificationAccess : NotificationAccess {
    override val isAllowed = MutableStateFlow(false)

    override fun refresh() = Unit

    override fun openSettings() = Unit
}

private object NoDeviceKeys : DeviceKeys {
    override suspend fun create(): DevicePublicKey = throw DeviceKeyLost()

    override suspend fun sign(alias: String, data: ByteArray): ByteArray = throw DeviceKeyLost()

    override suspend fun delete(alias: String) = Unit
}
