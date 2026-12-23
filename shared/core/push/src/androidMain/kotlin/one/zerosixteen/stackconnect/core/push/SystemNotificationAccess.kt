package one.zerosixteen.stackconnect.core.push

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import one.zerosixteen.stackconnect.core.push.hooks.NotificationAccess

/** `false` without the permission of Android 13 and when the user turned the notifications of the app off. */
internal class SystemNotificationAccess(private val context: Context) : NotificationAccess {
    private val manager = NotificationManagerCompat.from(context)
    private val allowed = MutableStateFlow(manager.areNotificationsEnabled())

    override val isAllowed: StateFlow<Boolean> = allowed.asStateFlow()

    override fun refresh() {
        allowed.value = manager.areNotificationsEnabled()
    }

    override fun openSettings() = context.startActivity(
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}
