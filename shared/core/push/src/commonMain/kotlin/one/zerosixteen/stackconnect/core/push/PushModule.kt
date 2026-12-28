package one.zerosixteen.stackconnect.core.push

import one.zerosixteen.stackconnect.core.common.AppInfo
import one.zerosixteen.stackconnect.core.common.ApplicationScope
import one.zerosixteen.stackconnect.core.common.PrivateConfig
import one.zerosixteen.stackconnect.core.network.HttpClientFactory
import one.zerosixteen.stackconnect.core.push.entitlement.NoPushStore
import one.zerosixteen.stackconnect.core.push.entitlement.PushEntitlements
import one.zerosixteen.stackconnect.core.push.entitlement.PushStore
import one.zerosixteen.stackconnect.core.push.entitlement.RelayPushEntitlements
import one.zerosixteen.stackconnect.core.push.hooks.hooksModule
import one.zerosixteen.stackconnect.core.push.notify.notifyModule
import one.zerosixteen.stackconnect.core.push.relay.KtorRelayTransport
import one.zerosixteen.stackconnect.core.push.relay.PushRelay
import one.zerosixteen.stackconnect.core.push.relay.RelayClient
import one.zerosixteen.stackconnect.core.push.relay.RelayEnvironment
import one.zerosixteen.stackconnect.core.push.relay.RelayHooks
import one.zerosixteen.stackconnect.core.push.relay.RelayParts
import one.zerosixteen.stackconnect.core.push.relay.RelayStore
import one.zerosixteen.stackconnect.core.push.relay.RelayTransport
import org.koin.core.module.Module
import org.koin.core.qualifier.Qualifier
import org.koin.core.qualifier.named
import org.koin.core.scope.Scope
import org.koin.dsl.bind
import org.koin.dsl.binds
import org.koin.dsl.module

/** What carries the calls to the push service; without an address there is none. The demo replaces it. */
class RelayAccess(
    val transport: RelayTransport?,
    /** Tells an address of the push service from the one of somebody else. */
    val address: String? = null,
)

/** What the demo puts something else in front of: the push service, the token of Firebase and the store of this device. */
val OfThisDevice: Qualifier = named("push.ofThisDevice")

val pushModule: Module = module {
    includes(platformPushModule, hooksModule, notifyModule)
    // Without Firebase no message could arrive: then there is nothing to turn on either.
    // The push service also refuses a copy of the app that Google Play did not install.
    single(OfThisDevice) {
        val canRegister = get<AppInfo>().hasPaidExtras && get<PushTokens>().isAvailable
        RelayAccess(if (canRegister) ktorTransport() else null, get<PrivateConfig>().pushRelayUrl)
    }
    single { get<RelayAccess>(OfThisDevice) }
    single { get<PushTokens>(OfThisDevice) }
    single { RelayStore(get(), get()) }
    single {
        RelayClient(
            RelayParts(
                transport = get<RelayAccess>().transport,
                store = get(),
                environment = if (get<AppInfo>().isDebug) RelayEnvironment.SANDBOX else RelayEnvironment.PRODUCTION,
                keys = get(),
                integrity = get(),
                clock = get(),
            ),
        )
    } binds arrayOf(PushRelay::class, RelayHooks::class)
    single<PushStore>(OfThisDevice) { NoPushStore }
    single { get<PushStore>(OfThisDevice) }
    single { RelayPushEntitlements(get(), get(), get(), get(), get(ApplicationScope), get()) } bind PushEntitlements::class
}

/** The keys of the device, Play Integrity and the token of Firebase. On the desktop none of them exists. */
internal expect val platformPushModule: Module

private fun Scope.ktorTransport(): RelayTransport? =
    get<PrivateConfig>().pushRelayUrl?.let { url -> KtorRelayTransport(get<HttpClientFactory>().create(), url, get()) }
