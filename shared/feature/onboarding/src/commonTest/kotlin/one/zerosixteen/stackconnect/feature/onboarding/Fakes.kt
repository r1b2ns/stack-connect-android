package one.zerosixteen.stackconnect.feature.onboarding

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.UserPropertySetter
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsUserProperty
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.flags.FlagSnapshot
import one.zerosixteen.stackconnect.core.flags.FlagSource
import one.zerosixteen.stackconnect.core.flags.ResolvedFlag

/** What the release has, until a test changes it. */
internal class SwitchedFlags : FeatureFlags {
    private val values = MutableStateFlow(FeatureFlag.entries.associateWith { it.releaseDefault })
    override val changes = MutableStateFlow(snapshot())

    fun set(flag: FeatureFlag, isOn: Boolean) {
        values.update { it + (flag to isOn) }
        changes.value = snapshot()
    }

    private fun snapshot() = FlagSnapshot(values.value.mapValues { ResolvedFlag(it.value, FlagSource.DEFAULT) })
}

internal class RecordingAnalytics : AnalyticsTracker, UserPropertySetter {
    val events = mutableListOf<AnalyticsEvent>()
    val properties = mutableMapOf<AnalyticsUserProperty, String>()

    override fun track(event: AnalyticsEvent) {
        events += event
    }

    override fun setUserProperties(properties: Map<AnalyticsUserProperty, String>) {
        this.properties += properties
    }
}
