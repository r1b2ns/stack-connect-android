package one.zerosixteen.stackconnect.android

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

private const val GOOGLE_PLAY = "com.android.vending"

/** Also for the test tracks of Google Play. An update from Google Play over a file counts too. */
internal fun Context.isInstalledByGooglePlay(): Boolean = try {
    val installer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        packageManager.getInstallSourceInfo(packageName).installingPackageName
    } else {
        @Suppress("DEPRECATION")
        packageManager.getInstallerPackageName(packageName)
    }
    installer == GOOGLE_PLAY
} catch (_: PackageManager.NameNotFoundException) {
    // The app itself is always there, except in a test. Never a reason not to start.
    false
}
