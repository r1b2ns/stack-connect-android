package one.zerosixteen.stackconnect.android

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import one.zerosixteen.stackconnect.core.analytics.generated.DeepLinkSource
import one.zerosixteen.stackconnect.core.navigation.EXTRA_LINK_SOURCE
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertNull

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class IncomingIntentTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val file = Uri.parse("content://com.example.files/1")

    private fun view(address: String) = IncomingIntent(context, Intent(Intent.ACTION_VIEW, Uri.parse(address)))

    @Test
    fun aFileIsOpenedOrShared() {
        assertEquals(file, view(file.toString()).file)
        assertNull(view(file.toString()).link)
        assertEquals(file, IncomingIntent(context, Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, file)).file)
    }

    @Test
    fun aLinkSaysWhoSentIt() {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("stackconnect://reviews")).putExtra(EXTRA_LINK_SOURCE, "widget")
        assertEquals("stackconnect://reviews", IncomingIntent(context, intent).link)
        assertEquals(DeepLinkSource.WIDGET, IncomingIntent(context, intent).linkSource)
        assertNull(IncomingIntent(context, intent.putExtra(EXTRA_LINK_SOURCE, "made up")).linkSource)
    }

    @Test
    fun noOtherAppMakesThisOneReadItsOwnFiles() {
        listOf(
            "content://${context.packageName}.shared.files/shared/a",
            "content://0@${context.packageName}.accounts.exports/a",
            "file:///data/a",
        ).forEach { assertNull(view(it).file, it) }
    }

    @Test
    fun extrasThatAreNotWhatTheySayAreNothing() {
        val intent = Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, "text").putExtra(EXTRA_LINK_SOURCE, 1)
        assertNull(IncomingIntent(context, intent).file)
        assertNull(IncomingIntent(context, intent).linkSource)
    }

    @Test
    fun nothingGoesWithoutEncryption() = assertEquals(0, context.applicationInfo.flags and ApplicationInfo.FLAG_USES_CLEARTEXT_TRAFFIC)
}
