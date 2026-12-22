package one.zerosixteen.stackconnect.core.analytics

import android.content.Context
import android.os.Bundle
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory

/** Firebase, only in builds that have a `google-services.json`. */
internal class FirebaseAnalyticsSender(
    private val analytics: FirebaseAnalytics,
    private val crashlytics: FirebaseCrashlytics,
) : AnalyticsSender {
    override fun send(name: String, parameters: Map<String, AnalyticsValue>) {
        val bundle = Bundle()
        parameters.forEach { (key, value) ->
            when (value) {
                is AnalyticsValue.Text -> bundle.putString(key, value.value)
                is AnalyticsValue.Integer -> bundle.putLong(key, value.value)
                is AnalyticsValue.Decimal -> bundle.putDouble(key, value.value)
                is AnalyticsValue.Flag -> bundle.putString(key, value.value.toString())
            }
        }
        analytics.logEvent(name, bundle)
    }

    override fun setUserProperty(name: String, value: String?) = analytics.setUserProperty(name, value)

    override fun setCollectionEnabled(isEnabled: Boolean) {
        analytics.setAnalyticsCollectionEnabled(isEnabled)
        crashlytics.isCrashlyticsCollectionEnabled = isEnabled
    }

    override fun recordNonFatal(errorType: String, stackTrace: Throwable, category: AnalyticsErrorCategory) {
        crashlytics.setCustomKey("error_category", category.value)
        crashlytics.recordException(stackTrace)
    }
}

/** `null` when this build has no Firebase configuration. */
fun createFirebaseAnalyticsSender(context: Context): AnalyticsSender? {
    if (FirebaseApp.getApps(context).isEmpty()) return null
    return FirebaseAnalyticsSender(FirebaseAnalytics.getInstance(context), FirebaseCrashlytics.getInstance())
}
