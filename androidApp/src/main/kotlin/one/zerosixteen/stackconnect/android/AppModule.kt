package one.zerosixteen.stackconnect.android

import android.app.Application
import android.os.Build
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.flow.Flow
import one.zerosixteen.stackconnect.core.analytics.AnalyticsSender
import one.zerosixteen.stackconnect.core.analytics.AnalyticsService
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.CrashReporter
import one.zerosixteen.stackconnect.core.analytics.NoOpAnalyticsSender
import one.zerosixteen.stackconnect.core.analytics.UserPropertySetter
import one.zerosixteen.stackconnect.core.analytics.createFirebaseAnalyticsSender
import one.zerosixteen.stackconnect.core.common.AppActive
import one.zerosixteen.stackconnect.core.common.AppDispatchers
import one.zerosixteen.stackconnect.core.common.AppInfo
import one.zerosixteen.stackconnect.core.common.ApplicationScope
import one.zerosixteen.stackconnect.core.common.Connectivity
import one.zerosixteen.stackconnect.core.common.PrivateConfig
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.StackDatabase
import one.zerosixteen.stackconnect.core.database.createAndroidDatabase
import one.zerosixteen.stackconnect.core.files.SharedFiles
import one.zerosixteen.stackconnect.core.flags.DefaultFeatureFlags
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.flags.FlagOverrides
import one.zerosixteen.stackconnect.core.flags.NoFlagOverrides
import one.zerosixteen.stackconnect.core.flags.NoRemoteFlags
import one.zerosixteen.stackconnect.core.flags.RemoteFlagSource
import one.zerosixteen.stackconnect.core.flags.createFirebaseRemoteFlags
import one.zerosixteen.stackconnect.core.preferences.DataStorePreferenceStore
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.preferences.createPreferencesDataStore
import one.zerosixteen.stackconnect.core.providers.AuditedAnalyticsSender
import one.zerosixteen.stackconnect.core.secrets.AuthenticatorRepository
import one.zerosixteen.stackconnect.core.secrets.InMemorySecretStore
import one.zerosixteen.stackconnect.core.secrets.SecretAuthenticatorRepository
import one.zerosixteen.stackconnect.core.secrets.SecretStore
import one.zerosixteen.stackconnect.core.secrets.createAndroidSecretStore
import one.zerosixteen.stackconnect.core.sync.deletion.InterruptedDeletion
import one.zerosixteen.stackconnect.core.sync.deletion.ResetStep
import one.zerosixteen.stackconnect.feature.accounts.platform.SharedExports
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.core.qualifier.named
import org.koin.dsl.bind
import org.koin.dsl.binds
import org.koin.dsl.module

/** The parts of core with what only an Android app can give them. `buildTypeModules` replaces some of them. */
val appModule: Module = module {
    single { AppSession() }
    single {
        AppInfo(
            applicationId = BuildConfig.APPLICATION_ID,
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            isDebug = BuildConfig.DEBUG,
            osVersion = Build.VERSION.RELEASE,
            isFromStore = androidContext().isInstalledByGooglePlay(),
        )
    }
    single {
        PrivateConfig(
            pushRelayUrl = BuildConfig.PUSH_RELAY_URL.ifEmpty { null },
            googleOAuthClientId = BuildConfig.GOOGLE_OAUTH_CLIENT_ID.ifEmpty { null },
        )
    }

    single<Connectivity> { AndroidConnectivity(androidContext()) }
    single<DataStore<Preferences>> {
        val context = androidContext()
        val name = get<AppSession>().preferencesName
        createPreferencesDataStore(get(ApplicationScope)) { context.filesDir.resolve("datastore/$name").path }
    }
    single<PreferenceStore> { DataStorePreferenceStore(get()) }
    single<SecretStore> {
        if (get<AppSession>().keepsSecrets) {
            createAndroidSecretStore(androidContext(), get(ApplicationScope), get<AppDispatchers>().io)
        } else {
            InMemorySecretStore()
        }
    }
    single<AuthenticatorRepository> { SecretAuthenticatorRepository(get(), get()) }
    single<StackDatabase> { createAndroidDatabase(androidContext(), get<AppDispatchers>().io, get<AppSession>().databaseName) }
    single { CacheStore(get<StackDatabase>().cacheBlobDao(), get()) }

    single<RemoteFlagSource> {
        val isDebug = get<AppInfo>().isDebug
        val firebase = if (get<AppSession>().usesFirebase) createFirebaseRemoteFlags(androidContext(), isDebug) else null
        firebase ?: NoRemoteFlags
    }
    single<FlagOverrides> { NoFlagOverrides }
    single<FeatureFlags> {
        DefaultFeatureFlags(get<AppInfo>().isDebug, get(), get(), get(ApplicationScope), get<AppSession>().flagDefaults)
    }

    single(createdAtStart = true) { AppForeground().also(get<Application>()::registerActivityLifecycleCallbacks) }
    single<Flow<Boolean>>(AppActive) { get<AppForeground>().isActive }
    single<AnalyticsSender> {
        val flags = get<FeatureFlags>()
        createFirebaseAnalyticsSender(androidContext())
            ?.let { AuditedAnalyticsSender(it, get()) { flags.isEnabled(FeatureFlag.NETWORK_AUDIT) } }
            ?: NoOpAnalyticsSender
    }
    single {
        AnalyticsService(get(), get(), get(ApplicationScope), get(), get<AppForeground>().isActive)
    } binds arrayOf(AnalyticsTracker::class, UserPropertySetter::class, CrashReporter::class)

    // Files another app was given. Android does not say when it has read them.
    single(named("oldExports")) { StartupTask { get<SharedExports>().deleteOld() } } bind StartupTask::class
    single { SharedFiles(androidContext(), get(), get<AppDispatchers>().io) }
    single(named("oldSharedFiles")) { StartupTask { get<SharedFiles>().deleteOld() } } bind StartupTask::class
    single { DeviceReset(androidContext(), get<AppDispatchers>().io) } bind ResetStep::class
    single {
        // Created with the app, not with the first event: until it has read the user's choice, Firebase collects nothing.
        get<AnalyticsService>()
        AppStartup(
            get(ApplicationScope),
            get(),
            get(),
            get(),
            get(),
            getAll(),
            finishDeletion = { get<InterruptedDeletion>().finish() },
            data = { get<DataStartup>() },
        )
    }
}
