package one.zerosixteen.stackconnect.android

import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import kotlinx.coroutines.runBlocking
import one.zerosixteen.stackconnect.core.sync.deletion.ResetStep
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import org.koin.core.context.stopKoin
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@OptIn(DelicateCoilApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DeviceResetTest {
    @After
    fun stop() {
        // It belongs to this application: the next test has another one.
        SingletonImageLoader.reset()
        stopKoin()
    }

    @Test
    fun deletingAllAccountsLeavesNoFileForOtherAppsAndNoNotification() {
        val context = RuntimeEnvironment.getApplication()
        readLaunchOptions(Intent().putExtra("StackFakeData", "YES"), GlobalContext.get())
        val files = listOf("shared/a.scbackup", "exports/b.scaccount", "appstore-exports/c.csv", "project-photos/1.jpg")
            .map(context.cacheDir::resolve)
        files.forEach {
            it.parentFile?.mkdirs()
            it.writeText("fake")
        }
        val notifications = context.getSystemService(NotificationManager::class.java)
        notifications.notify(1, Notification())

        val step = GlobalContext
            .get()
            .getAll<ResetStep>()
            .filterIsInstance<DeviceReset>()
            .single()
        runBlocking { step.run() }

        assertEquals(emptyList(), files.filter { it.exists() })
        assertEquals(0, notifications.activeNotifications.size)
    }
}
