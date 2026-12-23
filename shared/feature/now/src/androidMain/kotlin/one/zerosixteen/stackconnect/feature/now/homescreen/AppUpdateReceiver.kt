package one.zerosixteen.stackconnect.feature.now.homescreen

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.common.ApplicationScope
import org.koin.core.component.KoinComponent
import org.koin.core.component.get

/** Without it the widget picker has wrong icons from an update of the app until the user opens it. */
class AppUpdateReceiver :
    BroadcastReceiver(),
    KoinComponent {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val pending = goAsync()
        val _ = get<CoroutineScope>(ApplicationScope).launch {
            try {
                get<HomeScreen>().publishPreviews()
            } finally {
                pending.finish()
            }
        }
    }
}
