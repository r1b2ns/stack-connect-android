package one.zerosixteen.stackconnect.feature.accounts

import one.zerosixteen.stackconnect.core.common.AppDispatchers
import one.zerosixteen.stackconnect.feature.accounts.platform.SharedExports
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.dsl.module

internal actual val platformAccountsModule: Module = module {
    single { SharedExports(androidContext(), get(), get<AppDispatchers>().io) }
}
