package one.zerosixteen.stackconnect.core.analytics

import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsDeepLinkDestination
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorPresentation
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.analytics.generated.DeepLinkSource

/**
 * An event of the closed catalogue. Only fixed values, buckets, counts and flags: never names, ids, e-mails,
 * URLs, search text or error messages. The types below are the only way to build one.
 */
class AnalyticsEvent internal constructor(val name: String, val parameters: Map<String, AnalyticsValue>) {
    override fun equals(other: Any?): Boolean =
        other is AnalyticsEvent && other.name == name && other.parameters == parameters

    override fun hashCode(): Int = 31 * name.hashCode() + parameters.hashCode()

    override fun toString(): String = "$name $parameters"

    companion object {
        fun screenView(screen: AnalyticsScreen, details: Map<String, AnalyticsValue> = emptyMap()) =
            AnalyticsEvent(SCREEN_VIEW, details + (AnalyticsParameterKey.SCREEN_NAME to screen.value.analytics))

        fun buttonTap(button: AnalyticsButton, screen: AnalyticsScreen, details: Map<String, AnalyticsValue> = emptyMap()) =
            AnalyticsEvent(
                "button_tap",
                details + mapOf(
                    AnalyticsParameterKey.BUTTON_NAME to button.value.analytics,
                    AnalyticsParameterKey.SCREEN_NAME to screen.value.analytics,
                ),
            )

        /** Sent when the work ends. [screen] is `null` for work without one, like the background sync. */
        fun action(
            action: AnalyticsAction,
            result: AnalyticsResult?,
            screen: AnalyticsScreen?,
            details: Map<String, AnalyticsValue> = emptyMap(),
        ) = AnalyticsEvent(
            "action",
            details + buildMap {
                put(AnalyticsParameterKey.ACTION_NAME, action.value.analytics)
                result?.let { put(AnalyticsParameterKey.RESULT, it.value.analytics) }
                screen?.let { put(AnalyticsParameterKey.SCREEN_NAME, it.value.analytics) }
            },
        )

        fun errorShown(
            presentation: AnalyticsErrorPresentation,
            category: AnalyticsErrorCategory,
            screen: AnalyticsScreen,
            details: Map<String, AnalyticsValue> = emptyMap(),
        ) =
            AnalyticsEvent(
                "error_shown",
                details + mapOf(
                    AnalyticsParameterKey.PRESENTATION to presentation.value.analytics,
                    AnalyticsParameterKey.ERROR_CATEGORY to category.value.analytics,
                    AnalyticsParameterKey.SCREEN_NAME to screen.value.analytics,
                ),
            )

        fun openedFrom(source: DeepLinkSource, destination: AnalyticsDeepLinkDestination) = AnalyticsEvent(
            "app_opened_from",
            mapOf(
                AnalyticsParameterKey.SOURCE to source.value.analytics,
                AnalyticsParameterKey.DESTINATION to destination.value.analytics,
            ),
        )

        val analyticsEnabled = AnalyticsEvent("analytics_enabled", emptyMap())
        val analyticsDisabled = AnalyticsEvent("analytics_disabled", emptyMap())

        internal const val SCREEN_VIEW = "screen_view"
    }
}

sealed interface AnalyticsValue {
    data class Text(val value: String) : AnalyticsValue

    data class Integer(val value: Long) : AnalyticsValue

    data class Decimal(val value: Double) : AnalyticsValue

    data class Flag(val value: Boolean) : AnalyticsValue
}

val String.analytics: AnalyticsValue get() = AnalyticsValue.Text(this)
val Int.analytics: AnalyticsValue get() = AnalyticsValue.Integer(toLong())
val Double.analytics: AnalyticsValue get() = AnalyticsValue.Decimal(this)
val Boolean.analytics: AnalyticsValue get() = AnalyticsValue.Flag(this)

enum class AnalyticsResult(val value: String) {
    SUCCESS("success"),
    FAILURE("failure"),
    CANCELLED("cancelled"),
    PENDING("pending"),
}
