package one.zerosixteen.stackconnect.core.analytics

import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.common.StackLog

/** Debug builds: events are only written to the log. */
class LogAnalyticsSender : AnalyticsSender {
    private val log = StackLog.tag("Analytics")

    override fun send(name: String, parameters: Map<String, AnalyticsValue>) = log.d {
        val text = parameters.entries.sortedBy { it.key }.joinToString { (key, value) -> "$key=${value.plain()}" }
        "$name $text"
    }

    override fun setUserProperty(name: String, value: String?) = log.d { "user property $name=$value" }

    override fun setCollectionEnabled(isEnabled: Boolean) = log.i { "Collection ${if (isEnabled) "on" else "off"}" }

    override fun recordNonFatal(errorType: String, stackTrace: Throwable, category: AnalyticsErrorCategory) =
        log.w { "non-fatal ${category.value}: $errorType" }

    private fun AnalyticsValue.plain(): Any = when (this) {
        is AnalyticsValue.Text -> value
        is AnalyticsValue.Integer -> value
        is AnalyticsValue.Decimal -> value
        is AnalyticsValue.Flag -> value
    }
}
