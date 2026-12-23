package one.zerosixteen.stackconnect.feature.push.flow

import androidx.compose.runtime.Immutable
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.navigation.OnboardingPushResult
import one.zerosixteen.stackconnect.core.push.entitlement.PushEntitlement
import one.zerosixteen.stackconnect.feature.push.common.hostProviders
import one.zerosixteen.stackconnect.feature.push.common.storeProviders

/** What the pages were opened from. [value] goes to analytics; the onboarding sends none. */
enum class FlowSource(
    val value: String?,
) {
    ONBOARDING(null),
    PUSH_SETTINGS("push_settings"),
    UPDATE("update"),
    SUPPORT_SHEET("support_sheet"),
}

/** The steps in their order. The offer comes after the permission: the device has to be on the push service to link a purchase. */
enum class FlowStep(val screen: AnalyticsScreen, val page: Int? = null) {
    LIVE(AnalyticsScreen.ONBOARDING_PUSH, page = 1),
    ALERTS(AnalyticsScreen.ONBOARDING_PUSH, page = 2),
    PRIVACY(AnalyticsScreen.ONBOARDING_PUSH, page = 3),
    PERMISSION(AnalyticsScreen.ONBOARDING_PUSH_PERMISSION),
    OFFER(AnalyticsScreen.ONBOARDING_PUSH_PAYWALL),
    CONFIGURE(AnalyticsScreen.ONBOARDING_PUSH_CONFIGURE),
    ;

    /** The filled part of the progress; `null` for a step after it. */
    val progress: Int?
        get() = when (this) {
            LIVE, ALERTS, PRIVACY -> page
            PERMISSION, OFFER -> PROGRESS_STEPS
            CONFIGURE -> null
        }

    val previous: FlowStep?
        get() = when (this) {
            LIVE, CONFIGURE -> null
            ALERTS -> LIVE
            PRIVACY -> ALERTS
            PERMISSION, OFFER -> PRIVACY
        }

    companion object {
        const val PROGRESS_STEPS = 4
    }
}

/** Whom the examples speak to: the profile chosen in the onboarding, or what is connected. */
enum class FlowAudience {
    DEVELOPER,
    SUPPORT,
    MARKETING,
    MANAGER,
    ADMIN,
    CODE,
    STORES_AND_CODE,
    STORES,
    ;

    companion object {
        /** @param profile as the onboarding stores it */
        fun of(profile: String, providers: Set<ProviderType>): FlowAudience = when (profile) {
            "developer" -> DEVELOPER
            "support" -> SUPPORT
            "marketing" -> MARKETING
            "manager" -> MANAGER
            "admin" -> ADMIN
            else -> ofProviders(providers)
        }

        private fun ofProviders(providers: Set<ProviderType>): FlowAudience {
            val hasCode = providers.any { it in hostProviders }
            val hasStores = providers.any { it in storeProviders }
            return when {
                hasCode && hasStores -> STORES_AND_CODE
                hasCode -> CODE
                else -> STORES
            }
        }
    }
}

@Immutable
data class FlowState(
    val step: FlowStep = FlowStep.LIVE,
    val source: FlowSource = FlowSource.PUSH_SETTINGS,
    val audience: FlowAudience = FlowAudience.STORES,
    val profile: String = "",
    val entitlement: PushEntitlement = PushEntitlement.Loading,
    /** Notifications are off, and only the settings of the system can change it. */
    val isDenied: Boolean = false,
    val isAsking: Boolean = false,
    val end: OnboardingPushResult? = null,
    /**
     * Whether there was a subscription when the offer opened; `null` until known. One bought there does not change it: the
     * offer ends itself.
     */
    val wasSubscribed: Boolean? = null,
) {
    val isSubscribed: Boolean get() = entitlement.hasAccess

    /** Inside the onboarding the way out is the last button. */
    val canClose: Boolean get() = source != FlowSource.ONBOARDING && step != FlowStep.CONFIGURE
}
