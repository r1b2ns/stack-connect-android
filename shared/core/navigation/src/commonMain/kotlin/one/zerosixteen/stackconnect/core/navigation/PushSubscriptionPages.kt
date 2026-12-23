package one.zerosixteen.stackconnect.core.navigation

import androidx.compose.runtime.Composable

/**
 * The pages that explain and sell StackConnect Push, as a cover over whatever shows. The push feature binds them; the support
 * sheet opens them.
 */
interface PushSubscriptionPages {
    /** @param onEnd call it once */
    @Composable
    fun Content(navigator: Navigator, onEnd: (OnboardingPushResult) -> Unit)
}
