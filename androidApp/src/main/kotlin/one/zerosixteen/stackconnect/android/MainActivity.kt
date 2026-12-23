package one.zerosixteen.stackconnect.android

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import android.view.KeyboardShortcutGroup
import android.view.KeyboardShortcutInfo
import android.view.Menu
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.content.IntentCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import kotlinx.coroutines.runBlocking
import one.zerosixteen.stackconnect.core.analytics.generated.DeepLinkSource
import one.zerosixteen.stackconnect.core.files.DocumentFile
import one.zerosixteen.stackconnect.core.providers.google.GoogleConsentPage
import one.zerosixteen.stackconnect.core.resources.resolve
import one.zerosixteen.stackconnect.core.security.AndroidOwnerAuthenticator
import one.zerosixteen.stackconnect.core.security.AppLock
import one.zerosixteen.stackconnect.core.security.followProcess
import one.zerosixteen.stackconnect.core.security.hideRecentsOf
import one.zerosixteen.stackconnect.feature.settings.backup.BackupInbox
import one.zerosixteen.stackconnect.feature.shell.StackConnectApp
import one.zerosixteen.stackconnect.feature.shell.link.LinkInbox
import one.zerosixteen.stackconnect.feature.shell.shellShortcuts
import org.koin.android.ext.android.get
import org.koin.android.ext.android.getKoin

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null && moveToOwnTask()) return
        // Before anything reads data.
        readLaunchOptions(intent, getKoin())
        get<AppStartup>().start()
        get<AndroidOwnerAuthenticator>().attach(this)
        get<GoogleConsentPage>().attach(this)
        get<AppLock>().run {
            hideRecentsOf(this@MainActivity)
            // Follows the process, not this activity: a new one is not a new start.
            if (!isFollowingProcess) followProcess()
            isFollowingProcess = true
        }
        // A link opens once, not again when the activity is made anew.
        if (savedInstanceState == null) open(intent)
        setContent { StackConnectApp() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        open(intent)
    }

    /** The list that the keyboard shows for Meta and slash. */
    override fun onProvideKeyboardShortcuts(data: MutableList<KeyboardShortcutGroup>, menu: Menu?, deviceId: Int) {
        super.onProvideKeyboardShortcuts(data, menu, deviceId)
        // Texts that are in memory after the first screen.
        val shortcuts = runBlocking { shellShortcuts.map { KeyboardShortcutInfo(it.title.resolve(), it.key, KeyEvent.META_CTRL_ON) } }
        data += KeyboardShortcutGroup(getString(R.string.app_name), shortcuts)
    }

    /**
     * An app that opens a file with this one starts a second screen of it among its own. The file has to reach the screen
     * the user left, which may be waiting for it.
     */
    private fun moveToOwnTask(): Boolean {
        if (isTaskRoot || fileOf(intent) == null || intent.hasExtra(EXTRA_MOVED)) return false
        val moved = Intent(intent)
            .setClass(this, MainActivity::class.java)
            .putExtra(EXTRA_MOVED, true)
            .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        // First: on top of the other app, this one would get the intent itself.
        finish()
        startActivity(moved)
        return true
    }

    private fun open(intent: Intent) {
        val file = fileOf(intent)
        if (file == null) {
            openLink(intent)
        } else {
            get<BackupInbox>().put(DocumentFile(applicationContext, file))
            intent.data = null
            intent.removeExtra(Intent.EXTRA_STREAM)
        }
    }

    /** A backup that another app opens with this one, or shares with it. */
    private fun fileOf(intent: Intent): Uri? = when (intent.action) {
        Intent.ACTION_VIEW -> intent.data
        Intent.ACTION_SEND -> IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
        else -> null
    }?.takeIf { it.scheme == ContentResolver.SCHEME_CONTENT }

    private fun openLink(intent: Intent) {
        val url = intent.dataString ?: return
        val source = intent.getStringExtra(EXTRA_LINK_SOURCE)?.let { name -> DeepLinkSource.entries.firstOrNull { it.value == name } }
        get<LinkInbox>().receive(url, source)
        intent.data = null
    }

    companion object {
        private var isFollowingProcess = false
        private const val EXTRA_MOVED = "one.zerosixteen.stackconnect.MOVED"

        /** A [DeepLinkSource] value: who sent the link, for the notifications, widgets and shortcuts of the app. */
        const val EXTRA_LINK_SOURCE = "one.zerosixteen.stackconnect.LINK_SOURCE"
    }
}
