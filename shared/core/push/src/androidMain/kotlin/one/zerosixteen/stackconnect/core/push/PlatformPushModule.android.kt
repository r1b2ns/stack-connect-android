package one.zerosixteen.stackconnect.core.push

import one.zerosixteen.stackconnect.core.common.AppDispatchers
import one.zerosixteen.stackconnect.core.push.relay.DeviceKeys
import one.zerosixteen.stackconnect.core.push.relay.IntegrityTokens
import one.zerosixteen.stackconnect.core.push.relay.KeystoreDeviceKeys
import one.zerosixteen.stackconnect.core.push.relay.PlayIntegrityTokens
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.dsl.module

internal actual val platformPushModule: Module = module {
    single<DeviceKeys> { KeystoreDeviceKeys(get<AppDispatchers>().io) }
    single<IntegrityTokens> { PlayIntegrityTokens(androidContext()) }
    single<PushTokens> { firebasePushTokens(androidContext()) }
}
