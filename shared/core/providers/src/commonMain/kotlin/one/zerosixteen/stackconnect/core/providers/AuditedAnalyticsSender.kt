package one.zerosixteen.stackconnect.core.providers

import one.zerosixteen.stackconnect.core.analytics.AnalyticsSender
import one.zerosixteen.stackconnect.core.analytics.AnalyticsValue
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.networkaudit.AuditRecorder
import one.zerosixteen.stackconnect.core.networkaudit.AuditTelemetry
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_audit_analytics_purpose
import one.zerosixteen.stackconnect.core.resources.android_audit_crash_purpose
import org.jetbrains.compose.resources.StringResource

/** Writes in the audit what goes to Google Analytics and Crashlytics, exactly as they get it. */
class AuditedAnalyticsSender(
    private val sender: AnalyticsSender,
    private val recorder: AuditRecorder,
    private val isAuditOn: () -> Boolean,
) : AnalyticsSender {
    private var isCollecting = false

    override fun send(name: String, parameters: Map<String, AnalyticsValue>) {
        sender.send(name, parameters)
        record(ANALYTICS, name, parameters.mapValues { it.value.text }, Res.string.android_audit_analytics_purpose)
    }

    override fun setUserProperty(name: String, value: String?) {
        sender.setUserProperty(name, value)
        val values = mapOf(name to value.orEmpty())
        record(ANALYTICS, "user_property", values, Res.string.android_audit_analytics_purpose)
    }

    override fun setCollectionEnabled(isEnabled: Boolean) {
        isCollecting = isEnabled
        sender.setCollectionEnabled(isEnabled)
    }

    override fun recordNonFatal(errorType: String, stackTrace: Throwable, category: AnalyticsErrorCategory) {
        sender.recordNonFatal(errorType, stackTrace, category)
        val values = mapOf("error_category" to category.value, "stack_trace" to stackTrace.stackTraceToString())
        record(CRASHLYTICS, "non_fatal", values, Res.string.android_audit_crash_purpose)
    }

    private fun record(library: String, name: String, values: Map<String, String>, purpose: StringResource) {
        if (isCollecting && isAuditOn()) recorder.recordTelemetry(AuditTelemetry(library, name, values, purpose))
    }

    private val AnalyticsValue.text: String
        get() = when (this) {
            is AnalyticsValue.Text -> value
            is AnalyticsValue.Integer -> value.toString()
            is AnalyticsValue.Decimal -> value.toString()
            is AnalyticsValue.Flag -> value.toString()
        }

    private companion object {
        const val ANALYTICS = "Google Analytics"
        const val CRASHLYTICS = "Crashlytics"
    }
}
