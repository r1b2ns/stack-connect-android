package one.zerosixteen.stackconnect.core.analytics

import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsUserProperty

/** Sends events. ViewModels get it by injection. */
interface AnalyticsTracker {
    fun track(event: AnalyticsEvent)
}

interface UserPropertySetter {
    fun setUserProperties(properties: Map<AnalyticsUserProperty, String>)
}

interface CrashReporter {
    /** Only the type of [error] leaves the device, and only for the categories `server` and `unknown`. */
    fun recordNonFatal(error: Throwable, category: AnalyticsErrorCategory)
}

/** Where events end up. An implementation gets values that already fit the limits of Firebase. */
interface AnalyticsSender {
    fun send(name: String, parameters: Map<String, AnalyticsValue>)

    fun setUserProperty(name: String, value: String?)

    fun setCollectionEnabled(isEnabled: Boolean)

    fun recordNonFatal(errorType: String, stackTrace: Throwable, category: AnalyticsErrorCategory)
}

/** Builds without Firebase, tests and desktop. */
object NoOpAnalyticsSender : AnalyticsSender {
    override fun send(name: String, parameters: Map<String, AnalyticsValue>) = Unit

    override fun setUserProperty(name: String, value: String?) = Unit

    override fun setCollectionEnabled(isEnabled: Boolean) = Unit

    override fun recordNonFatal(errorType: String, stackTrace: Throwable, category: AnalyticsErrorCategory) = Unit
}
