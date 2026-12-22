package one.zerosixteen.stackconnect.desktop

import one.zerosixteen.stackconnect.core.common.AppDispatchers
import one.zerosixteen.stackconnect.core.common.AppInfo
import one.zerosixteen.stackconnect.core.common.PrivateConfig
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.StackDatabase
import one.zerosixteen.stackconnect.core.database.createInMemoryDatabase
import one.zerosixteen.stackconnect.core.secrets.SecretStore
import one.zerosixteen.stackconnect.core.secrets.createDesktopSecretStore
import org.koin.core.module.Module
import org.koin.dsl.module

val desktopModule: Module = module {
    single {
        AppInfo(
            applicationId = "one.zerosixteen.stackconnect.desktop",
            versionName = "0.1.0",
            versionCode = 1,
            isDebug = true,
            osVersion = System.getProperty("os.version").orEmpty(),
        )
    }
    single { PrivateConfig() }
    single<SecretStore> { createDesktopSecretStore() }
    single<StackDatabase> { createInMemoryDatabase(get<AppDispatchers>().io) }
    single { CacheStore(get<StackDatabase>().cacheBlobDao(), get()) }
}
