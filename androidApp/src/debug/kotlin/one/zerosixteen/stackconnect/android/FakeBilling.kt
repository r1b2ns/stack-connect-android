package one.zerosixteen.stackconnect.android

import one.zerosixteen.stackconnect.core.billing.Store
import one.zerosixteen.stackconnect.core.billing.StoreOfThisDevice
import one.zerosixteen.stackconnect.core.billing.StorePushStore
import one.zerosixteen.stackconnect.core.common.ApplicationScope
import one.zerosixteen.stackconnect.core.fakedata.billing.FakeStore
import one.zerosixteen.stackconnect.core.fakedata.billing.FakeStoreMode
import one.zerosixteen.stackconnect.core.push.entitlement.PushStore
import one.zerosixteen.stackconnect.feature.billing.tips.TipCardOptions
import org.koin.core.module.Module
import org.koin.dsl.module

/** What the launch asked of the Google Play of the demo: `--es StackFakeStore pending`, `--es StackFakeTipCard YES`. */
class FakeBillingOptions {
    var store = FakeStoreMode.NORMAL
    var showsTipCard = false
}

/** In the demo nothing is bought in Google Play. Load it after `fakePushModule`: what the demo buys is what its push service has. */
val fakeBillingModule: Module = module {
    single { FakeBillingOptions() }
    single<Store> {
        if (get<LaunchOptions>().fakeData.isEnabled) {
            FakeStore(get<FakeBillingOptions>().store, get(), get(ApplicationScope))
        } else {
            get(StoreOfThisDevice)
        }
    }
    single<PushStore> { get<StorePushStore>() }
    single { TipCardOptions(isForced = get<FakeBillingOptions>().showsTipCard) }
}
