package one.zerosixteen.stackconnect.android.inspector

import io.github.r1b2ns.stackaudit.StackAudit
import one.zerosixteen.stackconnect.core.analytics.AnalyticsSender
import one.zerosixteen.stackconnect.core.analytics.AnalyticsValue

/**
 * Copies each event to StackAudit as Firebase gets it. A sender like the one of Firebase, so it is behind the same gate:
 * `AnalyticsService` calls none while the user does not share analytics.
 */
class InspectorAnalyticsSender(private val next: AnalyticsSender) : AnalyticsSender by next {
    override fun send(name: String, parameters: Map<String, AnalyticsValue>) {
        // Records nothing while StackAudit does not run.
        StackAudit.analytics.record(PROVIDER, name, parameters.mapValues { it.value.plain() })
        next.send(name, parameters)
    }

    private fun AnalyticsValue.plain(): Any = when (this) {
        is AnalyticsValue.Text -> value
        is AnalyticsValue.Integer -> value
        is AnalyticsValue.Decimal -> value
        is AnalyticsValue.Flag -> value.toString()
    }

    companion object {
        const val PROVIDER = "firebase"
    }
}
