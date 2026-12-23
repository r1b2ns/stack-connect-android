package one.zerosixteen.stackconnect.core.billing

import android.app.Activity
import android.app.Application
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.core.net.toUri
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.PendingPurchasesParams
import one.zerosixteen.stackconnect.core.common.AppInfo
import one.zerosixteen.stackconnect.core.common.StackLog
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.dsl.module
import java.lang.ref.WeakReference

/** What the app does while the sheet of Google Play is over it. Bind one to change that. */
interface StoreSheetWatcher {
    fun onOpened()

    fun onClosed()
}

internal actual val platformBillingModule: Module = module {
    single(createdAtStart = true) { FrontActivity().also { (androidContext() as Application).registerActivityLifecycleCallbacks(it) } }
    single<Store>(StoreOfThisDevice) {
        val context = androidContext()
        PlayStore(AndroidPlayScreen(context, get(), getOrNull()), get<AppInfo>().applicationId, get()) { listener ->
            BillingClient
                .newBuilder(context)
                .setListener(listener)
                .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
                .enableAutoServiceReconnection()
                .build()
        }
    }
}

private class AndroidPlayScreen(
    private val context: Context,
    private val front: FrontActivity,
    private val watcher: StoreSheetWatcher?,
) : PlayScreen {
    override val activity: Activity? get() = front.current

    override fun onSheetOpened() = watcher?.onOpened() ?: Unit

    override fun onSheetClosed() = watcher?.onClosed() ?: Unit

    override fun open(url: String) = try {
        (activity ?: context).startActivity(
            Intent(Intent.ACTION_VIEW, url.toUri()).apply { if (activity == null) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) },
        )
    } catch (error: ActivityNotFoundException) {
        StackLog.tag("PlayStore").w(error) { "Nothing opens the page of Google Play" }
    }
}

/** The activity the user looks at. */
internal class FrontActivity : Application.ActivityLifecycleCallbacks {
    private var resumed = WeakReference<Activity>(null)

    val current: Activity? get() = resumed.get()?.takeUnless { it.isFinishing || it.isDestroyed }

    override fun onActivityResumed(activity: Activity) {
        resumed = WeakReference(activity)
    }

    override fun onActivityDestroyed(activity: Activity) {
        if (resumed.get() === activity) resumed.clear()
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit

    override fun onActivityStarted(activity: Activity) = Unit

    override fun onActivityPaused(activity: Activity) = Unit

    override fun onActivityStopped(activity: Activity) = Unit

    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
}
