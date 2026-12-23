package one.zerosixteen.stackconnect.core.push

import androidx.work.WorkManager
import one.zerosixteen.stackconnect.core.common.AppDispatchers
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.push.hooks.NotificationAccess
import one.zerosixteen.stackconnect.core.push.hooks.RefreshLater
import one.zerosixteen.stackconnect.core.push.live.LiveNotifier
import one.zerosixteen.stackconnect.core.push.notify.NotificationImages
import one.zerosixteen.stackconnect.core.push.notify.Notifier
import one.zerosixteen.stackconnect.core.push.notify.PushWork
import one.zerosixteen.stackconnect.core.push.notify.SystemNotifier
import one.zerosixteen.stackconnect.core.push.relay.DeviceKeys
import one.zerosixteen.stackconnect.core.push.relay.IntegrityTokens
import one.zerosixteen.stackconnect.core.push.relay.KeystoreDeviceKeys
import one.zerosixteen.stackconnect.core.push.relay.PlayIntegrityTokens
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.binds
import org.koin.dsl.module

internal actual val platformPushModule: Module = module {
    single<DeviceKeys> { KeystoreDeviceKeys(get<AppDispatchers>().io) }
    single<IntegrityTokens> { PlayIntegrityTokens(androidContext()) }
    single<NotificationAccess> { SystemNotificationAccess(androidContext()) }
    single { PushWork({ WorkManager.getInstance(androidContext()) }, get()) } bind RefreshLater::class
    single {
        val work = get<PushWork>()
        SystemNotifier(androidContext(), NotificationImages(androidContext(), getOrNull()), work::stale)
    } binds arrayOf(Notifier::class, LiveNotifier::class)
    single<PushTokens>(OfThisDevice) { firebasePushTokens(androidContext()) }
}
