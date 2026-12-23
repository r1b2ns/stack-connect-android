package one.zerosixteen.stackconnect.android

import androidx.work.WorkManager
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import one.zerosixteen.stackconnect.core.analytics.AnalyticsService
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsUserProperty
import one.zerosixteen.stackconnect.core.backup.BackupHost
import one.zerosixteen.stackconnect.core.billing.BillingStartup
import one.zerosixteen.stackconnect.core.billing.StoreSheetWatcher
import one.zerosixteen.stackconnect.core.common.AppDispatchers
import one.zerosixteen.stackconnect.core.common.AppInfo
import one.zerosixteen.stackconnect.core.common.ApplicationScope
import one.zerosixteen.stackconnect.core.common.PrivateConfig
import one.zerosixteen.stackconnect.core.flags.RemoteFlagSource
import one.zerosixteen.stackconnect.core.networkaudit.AuditAppIdentity
import one.zerosixteen.stackconnect.core.networkaudit.AuditRecorder
import one.zerosixteen.stackconnect.core.networkaudit.AuditStore
import one.zerosixteen.stackconnect.core.networkaudit.FileAuditStore
import one.zerosixteen.stackconnect.core.providers.appstore.AppleAutoSignIn
import one.zerosixteen.stackconnect.core.providers.appstore.AppleAutoSignInHost
import one.zerosixteen.stackconnect.core.providers.google.GoogleAuthorizer
import one.zerosixteen.stackconnect.core.providers.google.GoogleConsentPage
import one.zerosixteen.stackconnect.core.providers.google.PlayServicesAuthorizer
import one.zerosixteen.stackconnect.core.push.entitlement.RelayPushEntitlements
import one.zerosixteen.stackconnect.core.push.hooks.PushDevice
import one.zerosixteen.stackconnect.core.security.AppLock
import one.zerosixteen.stackconnect.core.security.OwnerAuthenticator
import one.zerosixteen.stackconnect.core.sync.SyncRequest
import one.zerosixteen.stackconnect.core.sync.SyncScheduler
import one.zerosixteen.stackconnect.core.sync.SyncService
import one.zerosixteen.stackconnect.core.sync.WorkSyncScheduler
import one.zerosixteen.stackconnect.core.sync.data.AnalyticsReportStore
import one.zerosixteen.stackconnect.core.sync.data.ProjectPhotoStore
import one.zerosixteen.stackconnect.feature.now.homescreen.HomeScreenKeeper
import one.zerosixteen.stackconnect.feature.push.common.NotificationPermission
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.core.scope.Scope
import org.koin.dsl.bind
import org.koin.dsl.module
import java.io.File

/** What the services, the sync and the backup need from an Android app. */
val dataModule: Module = module {
    single<AuditStore> { FileAuditStore(folder("NetworkAudit"), get<AppDispatchers>().io) }
    single { ProjectPhotoStore(folder("ProjectIcons"), get<AppDispatchers>().io) }
    single { AnalyticsReportStore(folder("AnalyticsReports"), get<AppDispatchers>().io) }
    single {
        AuditAppIdentity(
            applicationIds = listOf(get<AppInfo>().applicationId),
            oauthClientIds = listOfNotNull(get<PrivateConfig>().googleOAuthClientId),
        )
    }
    single {
        val isActive = get<AppForeground>().isActive.stateIn(get(ApplicationScope), SharingStarted.Eagerly, false)
        AppleAutoSignInHost(isActive, onRenewed = { get<SyncService>().syncAgain(SyncRequest()) })
    }
    single {
        val lock = get<AppLock>()
        // Choosing a Google account is not leaving the app.
        GoogleConsentPage(onOpen = lock::onSystemScreenOpened, onClose = lock::onSystemScreenClosed)
    }
    single {
        PlayServicesAuthorizer(androidContext(), get<PrivateConfig>().googleOAuthClientId, get<AppDispatchers>().main, get())
    } bind GoogleAuthorizer::class
    single<SyncScheduler> {
        val context = androidContext()
        WorkSyncScheduler { WorkManager.getInstance(context) }
    }
    single<StoreSheetWatcher> {
        val lock = get<AppLock>()
        // Paying is not leaving the app either.
        object : StoreSheetWatcher {
            override fun onOpened() = lock.onSystemScreenOpened()

            override fun onClosed() = lock.onSystemScreenClosed()
        }
    }
    single<BackupHost> { AndroidBackupHost(get(), get()) }
    single { DataStartup(get(ApplicationScope), get<AppForeground>().isActive, AppDataWork(this)) }
}

// Not in the backups of Android: these files are of this device.
private fun Scope.folder(name: String): () -> File {
    val context = androidContext()
    val path = get<AppSession>().filesFolder + name
    return { context.noBackupFilesDir.resolve(path) }
}

private class AppDataWork(koin: Scope) : DataStartup.Work {
    private val sync = koin.get<SyncService>()
    private val scheduler = koin.get<SyncScheduler>()
    private val autoSignIn = koin.get<AppleAutoSignIn>()
    private val audit = koin.get<AuditRecorder>()
    private val remoteFlags = koin.get<RemoteFlagSource>()
    private val pushDevice = koin.get<PushDevice>()
    private val notifications = koin.get<NotificationPermission>()
    private val pushEntitlements = koin.get<RelayPushEntitlements>()
    private val billing = koin.get<BillingStartup>()
    private val homeScreen = koin.get<HomeScreenKeeper>()
    private val isAppActive = koin.get<AppForeground>().isActive

    override fun onStart() {
        autoSignIn.start()
        scheduler.schedulePeriodic()
        pushEntitlements.start()
        pushDevice.start(isAppActive)
        billing.start(isAppActive)
        homeScreen.start(isAppActive)
    }

    override fun onForeground() {
        remoteFlags.refresh()
        notifications.reportSetting()
        val _ = sync.syncOnForeground()
    }

    override suspend fun daily() {
        val _ = audit.purgeExpired()
    }
}

private class AndroidBackupHost(private val analytics: AnalyticsService, private val owner: OwnerAuthenticator) : BackupHost {
    override suspend fun canLockApp(): Boolean = owner.isAvailable

    override suspend fun setAnalyticsEnabled(isEnabled: Boolean) = analytics.setEnabled(isEnabled)

    override suspend fun onProfileRestored(profile: String) =
        analytics.setUserProperties(mapOf(AnalyticsUserProperty.USER_PROFILE to profile))
}
