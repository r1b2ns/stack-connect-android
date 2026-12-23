package one.zerosixteen.stackconnect.desktop

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import one.zerosixteen.stackconnect.core.analytics.AnalyticsService
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.NoOpAnalyticsSender
import one.zerosixteen.stackconnect.core.analytics.UserPropertySetter
import one.zerosixteen.stackconnect.core.common.AppDispatchers
import one.zerosixteen.stackconnect.core.common.AppInfo
import one.zerosixteen.stackconnect.core.common.ApplicationScope
import one.zerosixteen.stackconnect.core.common.Connectivity
import one.zerosixteen.stackconnect.core.common.PrivateConfig
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.StackDatabase
import one.zerosixteen.stackconnect.core.database.createInMemoryDatabase
import one.zerosixteen.stackconnect.core.flags.DefaultFeatureFlags
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.flags.NoFlagOverrides
import one.zerosixteen.stackconnect.core.flags.NoRemoteFlags
import one.zerosixteen.stackconnect.core.preferences.DataStorePreferenceStore
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.preferences.createPreferencesDataStore
import one.zerosixteen.stackconnect.core.secrets.AuthenticatorRepository
import one.zerosixteen.stackconnect.core.secrets.SecretAuthenticatorRepository
import one.zerosixteen.stackconnect.core.secrets.SecretStore
import one.zerosixteen.stackconnect.core.secrets.createDesktopSecretStore
import org.koin.core.module.Module
import org.koin.dsl.binds
import org.koin.dsl.module
import java.io.File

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
    single<AuthenticatorRepository> { SecretAuthenticatorRepository(get(), get()) }
    single<StackDatabase> { createInMemoryDatabase(get<AppDispatchers>().io) }
    single<PreferenceStore> {
        // Nothing is kept yet, preferences neither.
        val file = File.createTempFile("stackconnect", ".preferences_pb").apply {
            delete()
            deleteOnExit()
        }
        DataStorePreferenceStore(createPreferencesDataStore(get(ApplicationScope)) { file.path })
    }
    single<Connectivity> {
        object : Connectivity {
            override val isOnline = MutableStateFlow(true)
        }
    }
    single<FeatureFlags> { DefaultFeatureFlags(get<AppInfo>().isDebug, NoFlagOverrides, NoRemoteFlags, get(ApplicationScope)) }
    single {
        AnalyticsService(NoOpAnalyticsSender, get(), get(ApplicationScope), get(), flowOf(true))
    } binds arrayOf(AnalyticsTracker::class, UserPropertySetter::class)
    single { CacheStore(get<StackDatabase>().cacheBlobDao(), get()) }
}
