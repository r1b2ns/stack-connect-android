package one.zerosixteen.stackconnect.android

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.IntentCompat
import one.zerosixteen.stackconnect.core.analytics.generated.DeepLinkSource
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.navigation.EXTRA_LINK_SOURCE

/** What an intent asks for. Any app can send one with anything in it. */
internal class IncomingIntent(private val context: Context, private val intent: Intent) {
    /** A backup that another app opens with this one, or shares with it. */
    val file: Uri? = when (intent.action) {
        Intent.ACTION_VIEW -> intent.data
        Intent.ACTION_SEND -> extra { IntentCompat.getParcelableExtra(this, Intent.EXTRA_STREAM, Uri::class.java) }
        else -> null
    }?.takeIf { it.scheme == ContentResolver.SCHEME_CONTENT && !it.isOurs() }

    val link: String? get() = intent.dataString?.takeIf { intent.data?.scheme != ContentResolver.SCHEME_CONTENT }

    val linkSource: DeepLinkSource?
        get() = extra { getStringExtra(EXTRA_LINK_SOURCE) }?.let { name -> DeepLinkSource.entries.firstOrNull { it.value == name } }

    val wasMoved: Boolean get() = extra { hasExtra(EXTRA_MOVED) } == true

    /** Whoever sends the address of a file of this app cannot read it, but would make the app do so. */
    private fun Uri.isOurs() = authority?.substringAfterLast('@')?.startsWith(context.packageName) == true

    /** `null` also for extras of a class that only the other app has: older versions of Android throw for any of them then. */
    @Suppress("TooGenericExceptionCaught")
    private fun <T> extra(read: Intent.() -> T): T? = try {
        intent.read()
    } catch (error: RuntimeException) {
        StackLog.tag("Links").w { "The extras of an intent could not be read: ${error::class.simpleName}" }
        null
    }

    companion object {
        const val EXTRA_MOVED = "one.zerosixteen.stackconnect.MOVED"
    }
}
