package one.zerosixteen.stackconnect.android

import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import android.view.KeyboardShortcutGroup
import android.view.KeyboardShortcutInfo
import android.view.Menu
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import kotlinx.coroutines.runBlocking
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
        forget()
        setContent { StackConnectApp() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        open(intent)
    }

    /**
     * The navigation library looks for a link, or for a list of screens, in the intent of the activity, and any app can
     * start this one. [LinkInbox] is the only way in: it waits for the lock and knows every link.
     */
    private fun forget() = setIntent(Intent(this, MainActivity::class.java))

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
        val incoming = IncomingIntent(this, intent)
        if (isTaskRoot || incoming.file == null || incoming.wasMoved) return false
        val moved = Intent(intent)
            .setClass(this, MainActivity::class.java)
            .putExtra(IncomingIntent.EXTRA_MOVED, true)
            .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        // First: on top of the other app, this one would get the intent itself.
        finish()
        startActivity(moved)
        return true
    }

    private fun open(intent: Intent) {
        val incoming = IncomingIntent(this, intent)
        val file = incoming.file
        val link = incoming.link
        if (file != null) {
            get<BackupInbox>().put(DocumentFile(applicationContext, file))
        } else if (link != null) {
            get<LinkInbox>().receive(link, incoming.linkSource)
        }
    }

    companion object {
        private var isFollowingProcess = false
    }
}
