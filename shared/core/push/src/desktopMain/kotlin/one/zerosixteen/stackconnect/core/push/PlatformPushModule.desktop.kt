package one.zerosixteen.stackconnect.core.push

import one.zerosixteen.stackconnect.core.push.relay.DeviceKeyLost
import one.zerosixteen.stackconnect.core.push.relay.DeviceKeys
import one.zerosixteen.stackconnect.core.push.relay.DevicePublicKey
import one.zerosixteen.stackconnect.core.push.relay.IntegrityTokens
import one.zerosixteen.stackconnect.core.push.relay.IntegrityUnavailable
import org.koin.core.module.Module
import org.koin.dsl.module

/** Messages reach phones only. */
internal actual val platformPushModule: Module = module {
    single<DeviceKeys> { NoDeviceKeys }
    single { IntegrityTokens { throw IntegrityUnavailable(isTransient = false) } }
    single<PushTokens> { NoPushTokens }
}

private object NoDeviceKeys : DeviceKeys {
    override suspend fun create(): DevicePublicKey = throw DeviceKeyLost()

    override suspend fun sign(alias: String, data: ByteArray): ByteArray = throw DeviceKeyLost()

    override suspend fun delete(alias: String) = Unit
}
