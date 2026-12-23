package one.zerosixteen.stackconnect.feature.push.common

import androidx.compose.runtime.Composable
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsResult
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.UserPropertySetter
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsUserProperty
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.preferences.get
import one.zerosixteen.stackconnect.core.push.hooks.NotificationAccess

/** The question of the system. */
interface NotificationQuestion {
    /** `false` where notifications are on without asking, as before Android 13. */
    val isNeeded: Boolean

    /** The system answers for the user after two refusals. */
    fun ask()
}

@Composable
expect fun rememberNotificationQuestion(onAnswer: (Boolean) -> Unit): NotificationQuestion

/** Whether notifications are allowed, and whether the user was asked. */
class NotificationPermission(
    private val access: NotificationAccess,
    private val preferences: PreferenceStore,
    private val tracker: AnalyticsTracker,
    private val userProperties: UserPropertySetter,
) {
    val isAllowed = access.isAllowed

    fun refresh() = access.refresh()

    fun openSettings() = access.openSettings()

    /** A screen asks on its own only once. */
    suspend fun wasAsked(): Boolean = preferences.get(PreferenceKeys.notificationPermissionAsked)

    suspend fun onAnswer(isAllowed: Boolean, screen: AnalyticsScreen) {
        preferences.set(PreferenceKeys.notificationPermissionAsked, true)
        access.refresh()
        val result = if (isAllowed) AnalyticsResult.SUCCESS else AnalyticsResult.CANCELLED
        tracker.track(
            AnalyticsEvent.action(
                AnalyticsAction.REQUEST_NOTIFICATION_PERMISSION,
                result,
                screen,
                mapOf(AnalyticsParameterKey.ENABLED to isAllowed.analytics),
            ),
        )
        report(isAllowed)
    }

    /** When the app comes to the front: the settings of the system may have changed. */
    fun reportSetting() {
        access.refresh()
        report(access.isAllowed.value)
    }

    private fun report(isAllowed: Boolean) =
        userProperties.setUserProperties(mapOf(AnalyticsUserProperty.NOTIFICATIONS_ENABLED to isAllowed.toString()))
}
