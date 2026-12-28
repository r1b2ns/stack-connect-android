package one.zerosixteen.stackconnect.core.billing

import one.zerosixteen.stackconnect.core.common.AppInfo
import one.zerosixteen.stackconnect.core.common.ApplicationScope
import one.zerosixteen.stackconnect.core.push.OfThisDevice
import one.zerosixteen.stackconnect.core.push.entitlement.PushStore
import org.koin.core.module.Module
import org.koin.core.qualifier.Qualifier
import org.koin.core.qualifier.named
import org.koin.dsl.module

/** The store the demo replaces. */
val StoreOfThisDevice: Qualifier = named("billing.ofThisDevice")

/** Load it after `pushModule`: it takes the place of the store that sells nothing. */
val billingModule: Module = module {
    includes(platformBillingModule)
    single<Store> { get(StoreOfThisDevice) }
    single { StorePushStore(get()) }
    single<PushStore>(OfThisDevice) { get<StorePushStore>() }
    single { PushShop(get(), get(), get(), get(ApplicationScope)) }
    single { TipJar(get(), get(), get(), get(), get(ApplicationScope), isSold = get<AppInfo>().hasPaidExtras) }
    single { BillingStartup(get(), get(), get(), get(), get(), get(), get(ApplicationScope)) }
}

/** Google Play on Android, no store on the desktop. */
internal expect val platformBillingModule: Module
