package one.zerosixteen.stackconnect.android

import android.app.Application
import android.os.Build
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Android 11 has another way to ask. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28, 36], application = Application::class)
class InstallSourceTest {
    private val app: Application = RuntimeEnvironment.getApplication()

    private fun installBy(installer: String?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            shadowOf(app.packageManager).setInstallSourceInfo(app.packageName, installer, installer)
        } else {
            app.packageManager.setInstallerPackageName(app.packageName, installer)
        }
    }

    @Test
    fun googlePlayIsTheStore() {
        installBy("com.android.vending")
        assertTrue(app.isInstalledByGooglePlay())
    }

    @Test
    fun aFileIsNot() {
        listOf("com.google.android.packageinstaller", null).forEach {
            installBy(it)
            assertFalse(app.isInstalledByGooglePlay())
        }
    }
}
