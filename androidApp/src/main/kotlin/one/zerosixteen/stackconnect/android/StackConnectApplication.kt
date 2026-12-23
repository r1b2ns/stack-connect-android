package one.zerosixteen.stackconnect.android

import android.app.Application
import androidx.work.Configuration
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import one.zerosixteen.stackconnect.core.analytics.scrubCrashes
import one.zerosixteen.stackconnect.core.backup.backupModule
import one.zerosixteen.stackconnect.core.billing.billingModule
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.common.commonModule
import one.zerosixteen.stackconnect.core.deliveries.deliveriesModule
import one.zerosixteen.stackconnect.core.network.imageLoader
import one.zerosixteen.stackconnect.core.providers.providersModule
import one.zerosixteen.stackconnect.core.push.pushModule
import one.zerosixteen.stackconnect.core.sync.SyncService
import one.zerosixteen.stackconnect.core.sync.SyncWorkerFactory
import one.zerosixteen.stackconnect.core.sync.syncModule
import one.zerosixteen.stackconnect.feature.accounts.accountsModule
import one.zerosixteen.stackconnect.feature.appstore.appStoreModule
import one.zerosixteen.stackconnect.feature.appstoreteam.appStoreTeamModule
import one.zerosixteen.stackconnect.feature.authenticator.authenticatorModule
import one.zerosixteen.stackconnect.feature.billing.billingFeatureModule
import one.zerosixteen.stackconnect.feature.code.codeModule
import one.zerosixteen.stackconnect.feature.firebase.firebaseModule
import one.zerosixteen.stackconnect.feature.googleplay.googlePlayModule
import one.zerosixteen.stackconnect.feature.now.homescreen.homeScreenModule
import one.zerosixteen.stackconnect.feature.now.nowModule
import one.zerosixteen.stackconnect.feature.onboarding.onboardingModule
import one.zerosixteen.stackconnect.feature.projects.projectsModule
import one.zerosixteen.stackconnect.feature.push.pushFeatureModule
import one.zerosixteen.stackconnect.feature.settings.settingsModule
import one.zerosixteen.stackconnect.feature.shell.shellModule
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

/** One for each feature. The shell finds their screens on its own. */
private val featureModules = listOf(
    accountsModule,
    appStoreModule,
    appStoreTeamModule,
    authenticatorModule,
    billingFeatureModule,
    codeModule,
    firebaseModule,
    googlePlayModule,
    nowModule,
    onboardingModule,
    projectsModule,
    pushFeatureModule,
    settingsModule,
)

class StackConnectApplication : Application(), Configuration.Provider, SingletonImageLoader.Factory {
    /** Set here and not by androidx.startup: the workers need the parts of the app. */
    override val workManagerConfiguration: Configuration
        get() = Configuration
            .Builder()
            .setWorkerFactory(
                SyncWorkerFactory(
                    service = {
                        // A worker can be the first thing the process does.
                        get<AppStartup>().start()
                        get<SyncService>()
                    },
                    isAppVisible = { get<AppForeground>().isActiveNow },
                ),
            ).build()

    override fun newImageLoader(context: PlatformContext): ImageLoader = imageLoader(context, get())

    override fun onCreate() {
        super.onCreate()
        // Firebase has started before this, with the handler of Crashlytics.
        scrubCrashes()
        StackLog.configure(BuildConfig.DEBUG)
        // Nothing is created here: a debug launch still has to say which data it wants (see AppStartup).
        startKoin {
            androidContext(this@StackConnectApplication)
            modules(
                listOf(commonModule, providersModule, syncModule, deliveriesModule, backupModule, dataModule, appModule, shellModule) +
                    listOf(pushModule, billingModule, pushAppModule, homeScreenModule) + featureModules + buildTypeModules,
            )
        }
    }
}
