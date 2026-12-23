package one.zerosixteen.stackconnect.core.sync

import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.preferences.get

/** Reports once per install that the user got to see apps of their own. */
class FirstAppsLoaded(private val preferences: PreferenceStore, private val analytics: AnalyticsTracker) {
    suspend fun record(loaded: SyncChange.LoadedApps, screen: AnalyticsScreen) {
        if (loaded.count == 0 || preferences.get(PreferenceKeys.analyticsFirstAppsLoadedSent)) return
        preferences.set(PreferenceKeys.analyticsFirstAppsLoadedSent, true)
        val details = mapOf(
            AnalyticsParameterKey.COUNT to loaded.count.analytics,
            AnalyticsParameterKey.KIND to loaded.provider.raw.analytics,
        )
        analytics.track(AnalyticsEvent.action(AnalyticsAction.FIRST_APPS_LOADED, null, screen, details))
    }
}
