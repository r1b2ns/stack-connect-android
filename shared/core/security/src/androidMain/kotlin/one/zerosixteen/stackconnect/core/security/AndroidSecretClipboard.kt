package one.zerosixteen.stackconnect.core.security

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PersistableBundle
import android.os.SystemClock
import androidx.core.content.getSystemService
import kotlin.time.Duration

/**
 * An alarm empties the clipboard, because the user is in another app by then and the system stops the timers of an app
 * in the background.
 */
class AndroidSecretClipboard(private val context: Context) : SecretClipboard {
    override val confirmsCopies: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    override fun copy(text: String, clearAfter: Duration) {
        val clip = ClipData.newPlainText(LABEL, text)
        clip.description.extras = PersistableBundle().apply { putBoolean(EXTRA_IS_SENSITIVE, true) }
        context.getSystemService<ClipboardManager>()?.setPrimaryClip(clip)
        context.getSystemService<AlarmManager>()?.set(
            AlarmManager.ELAPSED_REALTIME,
            SystemClock.elapsedRealtime() + clearAfter.inWholeMilliseconds,
            // One for the whole app: a newer copy starts the time over.
            PendingIntent.getBroadcast(
                context,
                0,
                Intent(context, ClearClipboardReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            ),
        )
    }

    internal companion object {
        const val LABEL = "StackConnect"

        /** `ClipDescription.EXTRA_IS_SENSITIVE`, which older versions read too. */
        const val EXTRA_IS_SENSITIVE = "android.content.extra.IS_SENSITIVE"
    }
}

class ClearClipboardReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val clipboard = context.getSystemService<ClipboardManager>() ?: return
        // Readable only while the app is in front. Unknown counts as ours: better an empty clipboard than a secret in it.
        val description: ClipDescription? = clipboard.primaryClipDescription
        if (description != null && description.label != AndroidSecretClipboard.LABEL) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            clipboard.clearPrimaryClip()
        } else {
            clipboard.setPrimaryClip(ClipData.newPlainText("", ""))
        }
    }
}
