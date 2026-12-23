package one.zerosixteen.stackconnect.core.billing

import org.koin.core.module.Module
import org.koin.dsl.module

internal actual val platformBillingModule: Module = module {
    single<Store>(StoreOfThisDevice) { NoStore }
}
