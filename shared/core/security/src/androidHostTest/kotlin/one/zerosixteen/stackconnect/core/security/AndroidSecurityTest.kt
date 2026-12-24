package one.zerosixteen.stackconnect.core.security

import android.app.Activity
import android.app.AlarmManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.view.WindowManager
import androidx.test.core.app.ApplicationProvider
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AndroidSecurityTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val clipboard = context.getSystemService(ClipboardManager::class.java)

    @Test
    fun aCopiedSecretIsMarkedAndGetsAnAlarm() {
        AndroidSecretClipboard(context).copy("123456", 60.seconds)

        val clip = assertNotNull(clipboard.primaryClip)
        assertEquals("123456", clip.getItemAt(0).text)
        assertTrue(assertNotNull(clip.description.extras).getBoolean(AndroidSecretClipboard.EXTRA_IS_SENSITIVE))
        assertEquals(1, shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms.size)
    }

    @Test
    fun theAlarmTakesTheSecretAndLeavesWhatWasCopiedAfterIt() {
        AndroidSecretClipboard(context).copy("123456", 60.seconds)
        ClearClipboardReceiver().onReceive(context, Intent())
        assertFalse(clipboard.hasPrimaryClip())

        clipboard.setPrimaryClip(ClipData.newPlainText("Notes", "bread"))
        ClearClipboardReceiver().onReceive(context, Intent())
        assertEquals("bread", clipboard.primaryClip?.getItemAt(0)?.text)
    }

    @Test
    fun aWindowIsSecureUntilTheLastScreenThatAsksLeaves() {
        val window = Robolectric
            .buildActivity(Activity::class.java)
            .create()
            .get()
            .window

        fun isSecure() = window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0

        SecureWindows.acquire(window)
        SecureWindows.acquire(window)
        SecureWindows.release(window)
        assertTrue(isSecure())
        SecureWindows.release(window)
        assertFalse(isSecure())
    }

    @Test
    fun aDebugBuildCanCaptureEveryWindow() {
        val window = Robolectric
            .buildActivity(Activity::class.java)
            .create()
            .get()
            .window
        assertTrue(SecureWindows.isEnabled, "Protected unless a debug build says otherwise")
        try {
            allowCapturesOfProtectedWindows()
            SecureWindows.acquire(window)
            assertEquals(0, window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE)
            SecureWindows.release(window)
        } finally {
            SecureWindows.isEnabled = true
        }
    }
}
