package one.zerosixteen.stackconnect.feature.settings.platform

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import one.zerosixteen.stackconnect.core.common.StackLog

@Composable
internal actual fun rememberSystemPages(): SystemPages {
    val context = LocalContext.current
    return remember(context) {
        SystemPages(
            // Before Android 13 an app has the language of the device.
            openLanguage = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                { context.open(Intent(Settings.ACTION_APP_LOCALE_SETTINGS, context.packageUri)) }
            } else {
                null
            },
            openNotifications = {
                context.open(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                )
            },
            openPermissions = { context.open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, context.packageUri)) },
        )
    }
}

private val Context.packageUri: Uri get() = Uri.fromParts("package", packageName, null)

/** Some makers leave a page out: the page about the app exists everywhere. */
private fun Context.open(intent: Intent) {
    try {
        startActivity(intent)
    } catch (error: ActivityNotFoundException) {
        StackLog.tag("Settings").w(error) { "The system does not have this page" }
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri))
    }
}
