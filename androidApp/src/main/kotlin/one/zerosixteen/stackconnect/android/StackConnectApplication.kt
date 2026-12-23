package one.zerosixteen.stackconnect.android

import android.app.Application
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.common.commonModule
import one.zerosixteen.stackconnect.feature.shell.shellModule
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class StackConnectApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        StackLog.configure(BuildConfig.DEBUG)
        // Nothing is created here: a debug launch still has to say which data it wants (see AppStartup).
        startKoin {
            androidContext(this@StackConnectApplication)
            modules(listOf(commonModule, appModule, shellModule) + buildTypeModules)
        }
    }
}
