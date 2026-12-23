package one.zerosixteen.stackconnect.feature.push.common

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.put
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsResult
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.model.PushAlertCategory
import one.zerosixteen.stackconnect.core.push.hooks.AlertPreferences
import one.zerosixteen.stackconnect.core.push.hooks.HookKeeper
import one.zerosixteen.stackconnect.core.push.hooks.PushFailure
import one.zerosixteen.stackconnect.core.resources.UiText

/** @param isAvailable this device is on the push service, which keeps them */
@Immutable
data class AlertSwitchesState(
    val isAvailable: Boolean = false,
    val values: Map<PushAlertCategory, Boolean> = emptyMap(),
    val saving: Set<PushAlertCategory> = emptySet(),
    val problem: UiText? = null,
) {
    fun isOn(category: PushAlertCategory): Boolean = values[category] ?: category.isOnByDefault
}

/** The kinds of alerts, for all the accounts at once. A switch moves at once and goes back when the push service refuses. */
class AlertSwitches(
    private val keeper: HookKeeper,
    preferences: AlertPreferences,
    access: PushAccess,
    private val tracker: AnalyticsTracker,
) {
    private data class Own(
        val wanted: Map<PushAlertCategory, Boolean> = emptyMap(),
        val problem: UiText? = null,
    )

    private val own = MutableStateFlow(Own())

    val state: Flow<AlertSwitchesState> = combine(access.isRegistered, preferences.current, own) { isRegistered, saved, own ->
        AlertSwitchesState(isRegistered, saved + own.wanted, own.wanted.keys, own.problem)
    }

    /** Another device of the user can have changed them. What this one knew stays when it cannot be read. */
    suspend fun load() {
        try {
            val _ = keeper.loadPreferences()
        } catch (_: PushFailure) {
            return
        }
    }

    fun set(scope: CoroutineScope, screen: AnalyticsScreen, category: PushAlertCategory, isOn: Boolean) {
        if (category in own.value.wanted) return
        own.update { Own(it.wanted + (category to isOn)) }
        val _ = scope.launch {
            val failure = try {
                val _ = keeper.setPreferences(mapOf(category to isOn))
                null
            } catch (failure: PushFailure) {
                failure
            }
            own.update { Own(it.wanted - category, failure?.text) }
            track(screen, category, isOn, failure)
        }
    }

    private fun track(screen: AnalyticsScreen, category: PushAlertCategory, isOn: Boolean, failure: PushFailure?) = tracker.track(
        AnalyticsEvent.action(
            AnalyticsAction.TOGGLE_ALERT_CATEGORY,
            if (failure == null) AnalyticsResult.SUCCESS else AnalyticsResult.FAILURE,
            screen,
            buildMap {
                put(AnalyticsParameterKey.KIND, category.raw.analytics)
                put(AnalyticsParameterKey.ENABLED, isOn.analytics)
                failure?.let { put(AnalyticsParameterKey.ERROR_CATEGORY, it.category.value.analytics) }
            },
        ),
    )
}
