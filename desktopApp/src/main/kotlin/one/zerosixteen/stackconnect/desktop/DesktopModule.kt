package one.zerosixteen.stackconnect.desktop

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import one.zerosixteen.stackconnect.core.analytics.AnalyticsService
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.NoOpAnalyticsSender
import one.zerosixteen.stackconnect.core.analytics.UserPropertySetter
import one.zerosixteen.stackconnect.core.backup.BackupHost
import one.zerosixteen.stackconnect.core.backup.backupModule
import one.zerosixteen.stackconnect.core.billing.billingModule
import one.zerosixteen.stackconnect.core.common.AppActive
import one.zerosixteen.stackconnect.core.common.AppDispatchers
import one.zerosixteen.stackconnect.core.common.AppInfo
import one.zerosixteen.stackconnect.core.common.ApplicationScope
import one.zerosixteen.stackconnect.core.common.Connectivity
import one.zerosixteen.stackconnect.core.common.PrivateConfig
import one.zerosixteen.stackconnect.core.common.commonModule
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.StackDatabase
import one.zerosixteen.stackconnect.core.database.createInMemoryDatabase
import one.zerosixteen.stackconnect.core.deliveries.deliveriesModule
import one.zerosixteen.stackconnect.core.flags.DefaultFeatureFlags
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.flags.NoFlagOverrides
import one.zerosixteen.stackconnect.core.flags.NoRemoteFlags
import one.zerosixteen.stackconnect.core.networkaudit.AuditAppIdentity
import one.zerosixteen.stackconnect.core.networkaudit.AuditStore
import one.zerosixteen.stackconnect.core.networkaudit.FileAuditStore
import one.zerosixteen.stackconnect.core.preferences.DataStorePreferenceStore
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.preferences.createPreferencesDataStore
import one.zerosixteen.stackconnect.core.providers.appstore.AppleAutoSignInHost
import one.zerosixteen.stackconnect.core.providers.providersModule
import one.zerosixteen.stackconnect.core.push.pushModule
import one.zerosixteen.stackconnect.core.secrets.AuthenticatorRepository
import one.zerosixteen.stackconnect.core.secrets.SecretAuthenticatorRepository
import one.zerosixteen.stackconnect.core.secrets.SecretStore
import one.zerosixteen.stackconnect.core.secrets.createDesktopSecretStore
import one.zerosixteen.stackconnect.core.sync.NoSyncScheduler
import one.zerosixteen.stackconnect.core.sync.SyncRequest
import one.zerosixteen.stackconnect.core.sync.SyncScheduler
import one.zerosixteen.stackconnect.core.sync.SyncService
import one.zerosixteen.stackconnect.core.sync.data.AnalyticsReportStore
import one.zerosixteen.stackconnect.core.sync.data.ProjectPhotoStore
import one.zerosixteen.stackconnect.core.sync.syncModule
import one.zerosixteen.stackconnect.feature.accounts.accountsModule
import one.zerosixteen.stackconnect.feature.appstore.appStoreModule
import one.zerosixteen.stackconnect.feature.appstoreteam.appStoreTeamModule
import one.zerosixteen.stackconnect.feature.authenticator.authenticatorModule
import one.zerosixteen.stackconnect.feature.billing.billingFeatureModule
import one.zerosixteen.stackconnect.feature.code.codeModule
import one.zerosixteen.stackconnect.feature.firebase.firebaseModule
import one.zerosixteen.stackconnect.feature.googleplay.googlePlayModule
import one.zerosixteen.stackconnect.feature.now.nowModule
import one.zerosixteen.stackconnect.feature.onboarding.onboardingModule
import one.zerosixteen.stackconnect.feature.projects.projectsModule
import one.zerosixteen.stackconnect.feature.push.pushFeatureModule
import one.zerosixteen.stackconnect.feature.settings.settingsModule
import one.zerosixteen.stackconnect.feature.shell.shellModule
import org.koin.core.module.Module
import org.koin.dsl.binds
import org.koin.dsl.module
import java.io.File
import java.nio.file.Files

val desktopModules: List<Module>
    get() = listOf(commonModule, providersModule, syncModule, deliveriesModule, backupModule, desktopModule, shellModule, pushModule) +
        listOf(billingModule, billingFeatureModule) +
        listOf(accountsModule, appStoreModule, appStoreTeamModule, authenticatorModule, codeModule, firebaseModule) +
        listOf(googlePlayModule, nowModule, onboardingModule, projectsModule, pushFeatureModule, settingsModule)

private val desktopModule: Module = module {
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
    single<Flow<Boolean>>(AppActive) { flowOf(true) }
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

    // Nothing is kept yet: the log and the photos go when the app closes.
    single<AuditStore> { FileAuditStore(temporaryFolder(), get<AppDispatchers>().io) }
    single { ProjectPhotoStore(temporaryFolder(), get<AppDispatchers>().io) }
    single { AnalyticsReportStore(temporaryFolder(), get<AppDispatchers>().io) }
    single { AuditAppIdentity(applicationIds = listOf(get<AppInfo>().applicationId)) }
    single { AppleAutoSignInHost(MutableStateFlow(true), onRenewed = { get<SyncService>().syncAgain(SyncRequest()) }) }
    single<SyncScheduler> { NoSyncScheduler }
    single<BackupHost> { DesktopBackupHost(get()) }
}

private fun temporaryFolder(): () -> File {
    val folder by lazy {
        Files.createTempDirectory("stackconnect").toFile().apply { Runtime.getRuntime().addShutdownHook(Thread { deleteRecursively() }) }
    }
    return { folder }
}

private class DesktopBackupHost(private val analytics: AnalyticsService) : BackupHost {
    /** There is no app lock here. */
    override suspend fun canLockApp(): Boolean = false

    override suspend fun setAnalyticsEnabled(isEnabled: Boolean) = analytics.setEnabled(isEnabled)

    override suspend fun onProfileRestored(profile: String) = Unit
}
