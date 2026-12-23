package one.zerosixteen.stackconnect.android

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import one.zerosixteen.stackconnect.core.analytics.generated.DeepLinkSource
import one.zerosixteen.stackconnect.core.security.AndroidOwnerAuthenticator
import one.zerosixteen.stackconnect.core.security.AppLock
import one.zerosixteen.stackconnect.core.security.followProcess
import one.zerosixteen.stackconnect.core.security.hideRecentsOf
import one.zerosixteen.stackconnect.feature.shell.StackConnectApp
import one.zerosixteen.stackconnect.feature.shell.link.LinkInbox
import org.koin.android.ext.android.get
import org.koin.android.ext.android.getKoin

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Before anything reads data.
        readLaunchOptions(intent, getKoin())
        get<AppStartup>().start()
        get<AndroidOwnerAuthenticator>().attach(this)
        get<AppLock>().run {
            hideRecentsOf(this@MainActivity)
            // Follows the process, not this activity: a new one is not a new start.
            if (!isFollowingProcess) followProcess()
            isFollowingProcess = true
        }
        // A link opens once, not again when the activity is made anew.
        if (savedInstanceState == null) openLink(intent)
        setContent { StackConnectApp() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openLink(intent)
    }

    private fun openLink(intent: Intent) {
        val url = intent.dataString ?: return
        val source = intent.getStringExtra(EXTRA_LINK_SOURCE)?.let { name -> DeepLinkSource.entries.firstOrNull { it.value == name } }
        get<LinkInbox>().receive(url, source)
        intent.data = null
    }

    companion object {
        private var isFollowingProcess = false

        /** A [DeepLinkSource] value: who sent the link, for the notifications, widgets and shortcuts of the app. */
        const val EXTRA_LINK_SOURCE = "one.zerosixteen.stackconnect.LINK_SOURCE"
    }
}
