package one.zerosixteen.stackconnect.core.navigation

import androidx.compose.runtime.Composable

/** How the user left the pages. [value] goes to analytics. */
enum class OnboardingPushResult(val value: String) { SUBSCRIBED("subscribed"), DECLINED("declined"), SKIPPED("skipped") }

/**
 * The pages about the push alerts in the onboarding, after the projects. The push feature binds them; without it the
 * onboarding goes on. They have their own top bar and count their own screens.
 */
interface OnboardingPushPages {
    suspend fun isOffered(): Boolean

    /** @param onEnd call it once */
    @Composable
    fun Content(navigator: Navigator, onEnd: (OnboardingPushResult) -> Unit)
}
