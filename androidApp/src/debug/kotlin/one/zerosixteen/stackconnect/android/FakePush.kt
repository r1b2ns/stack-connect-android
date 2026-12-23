package one.zerosixteen.stackconnect.android

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.common.ApplicationScope
import one.zerosixteen.stackconnect.core.fakedata.push.FAKE_PUSH_ADDRESS
import one.zerosixteen.stackconnect.core.fakedata.push.FakePushMessages
import one.zerosixteen.stackconnect.core.fakedata.push.FakePushPlan
import one.zerosixteen.stackconnect.core.fakedata.push.FakePushService
import one.zerosixteen.stackconnect.core.push.OfThisDevice
import one.zerosixteen.stackconnect.core.push.PushTokens
import one.zerosixteen.stackconnect.core.push.RelayAccess
import one.zerosixteen.stackconnect.core.push.entitlement.PushStore
import one.zerosixteen.stackconnect.core.push.hooks.PushHookStore
import one.zerosixteen.stackconnect.core.push.messages.PushInbox
import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import org.koin.core.module.Module
import org.koin.core.scope.Scope
import org.koin.dsl.module
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds

/** What the launch asked of the push service of the demo: `--es StackFakePushSubscription monthly`. */
class FakePushOptions {
    var plan = FakePushPlan.YEARLY
}

/** In the demo push talks to a service in memory. Outside of it everything is as in a release. */
val fakePushModule: Module = module {
    single { FakePushOptions() }
    single { FakePushService(get<FakePushOptions>().plan, get()) }
    single { FakePushMessages(get<Clock>()) { get<PushHookStore>().hooks.first() } }
    single {
        if (isDemo) RelayAccess(get<FakePushService>().takeIf { it.isAvailable }, FAKE_PUSH_ADDRESS) else get(OfThisDevice)
    }
    single<PushTokens> { if (isDemo) get<FakePushService>() else get(OfThisDevice) }
    single<PushStore> { if (isDemo) get<FakePushService>() else get(OfThisDevice) }
}

private val Scope.isDemo: Boolean get() = get<LaunchOptions>().fakeData.isEnabled

/**
 * Lets a message "arrive" in the demo, or each message of a run or a review with a pause between them:
 * `adb shell am broadcast -a one.zerosixteen.stackconnect.FAKE_PUSH --es message ci_run <application id>`.
 */
class FakePushReceiver :
    BroadcastReceiver(),
    KoinComponent {
    override fun onReceive(context: Context, intent: Intent) {
        val name = intent.getStringExtra("message") ?: return
        if (!get<LaunchOptions>().fakeData.isEnabled) return
        val pause = intent.getStringExtra("pause")?.toIntOrNull() ?: DEFAULT_PAUSE
        val _ = get<CoroutineScope>(ApplicationScope).launch {
            get<FakePushMessages>().of(name).forEachIndexed { index, message ->
                if (index > 0) delay(pause.seconds)
                get<PushInbox>().receive(message)
            }
        }
    }

    private companion object {
        const val DEFAULT_PAUSE = 4
    }
}
