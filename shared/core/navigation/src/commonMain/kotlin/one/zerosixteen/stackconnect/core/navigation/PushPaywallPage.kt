package one.zerosixteen.stackconnect.core.navigation

import androidx.compose.runtime.Composable

enum class PushPaywallResult {
    /** Bought or restored, and reported to the push service. */
    SUBSCRIBED,

    /** "Not now". */
    DECLINED,
}

/**
 * The step of the push flow that sells the subscription, after the permission. The billing feature binds one; without it
 * the flow ends there and says that push is not for sale in this build. The flow draws the top bar and the way back.
 */
interface PushPaywallPage {
    /**
     * @param source where the flow was opened from, as analytics names it; `null` in the onboarding
     * @param onEnd call it once
     */
    @Composable
    fun Content(source: String?, onEnd: (PushPaywallResult) -> Unit)
}
