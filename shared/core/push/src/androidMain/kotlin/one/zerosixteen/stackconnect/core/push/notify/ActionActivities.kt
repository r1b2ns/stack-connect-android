package one.zerosixteen.stackconnect.core.push.notify

import android.app.Activity
import android.app.KeyguardManager
import android.content.Intent
import android.os.Bundle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.AppDispatchers
import one.zerosixteen.stackconnect.core.common.AppInfo
import one.zerosixteen.stackconnect.core.common.ApplicationScope
import one.zerosixteen.stackconnect.core.model.StackJson
import one.zerosixteen.stackconnect.core.push.approval.PermissionMessage
import one.zerosixteen.stackconnect.core.resources.resolve
import org.koin.core.component.KoinComponent
import org.koin.core.component.get

/** "Approve" before Android 12: nobody answers for the user on a locked phone. It shows nothing of its own. */
class UnlockActivity :
    Activity(),
    KoinComponent {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val keyguard = getSystemService(KeyguardManager::class.java)
        if (keyguard.isKeyguardLocked) unlock(keyguard) else decide()
    }

    private fun unlock(keyguard: KeyguardManager) = keyguard.requestDismissKeyguard(
        this,
        object : KeyguardManager.KeyguardDismissCallback() {
            override fun onDismissSucceeded() = decide()

            override fun onDismissCancelled() = finish()

            override fun onDismissError() = finish()
        },
    )

    private fun decide() {
        get<PushWork>().decide(intent)
        finish()
    }
}

/** "Ask an admin": the share sheet with the request, over whatever is on the screen. */
class PermissionShareActivity :
    Activity(),
    KoinComponent {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val message = intent.getStringExtra(NotificationIntents.EXTRA_REQUEST)
        if (message == null || savedInstanceState != null) return finish()
        val permission = StackJson.decodeFromString(PermissionMessage.serializer(), message)
        val store = "https://play.google.com/store/apps/details?id=" + get<AppInfo>().applicationId.removeSuffix(".debug")
        val _ = get<CoroutineScope>(ApplicationScope).launch {
            val send = Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, permission.text(store))
                .putExtra(Intent.EXTRA_SUBJECT, permission.subject.resolve())
            withContext(get<AppDispatchers>().main) {
                get<AnalyticsTracker>().track(AnalyticsEvent.buttonTap(AnalyticsButton.SHARE_PERMISSION_REQUEST, AnalyticsScreen.HOME))
                startActivity(Intent.createChooser(send, null))
                finish()
            }
        }
    }
}
