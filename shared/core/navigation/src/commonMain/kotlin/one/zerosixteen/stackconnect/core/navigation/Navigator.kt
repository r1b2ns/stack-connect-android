package one.zerosixteen.stackconnect.core.navigation

import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** How a screen opens another one, also of a feature it does not know. Screens get it as callbacks from their entry. */
interface Navigator {
    /** Opens [route] over the current screen, in the same tab. */
    fun open(route: Route)

    /** Leaves the current screen. At the first screen of a tab it does nothing. */
    fun back()

    /** Leaves every screen over the first one, in all the tabs. For when what they show is gone. */
    fun backToRoot() = back()

    /** Goes to a tab as if the user had walked to [LinkTarget.routes] by hand. */
    fun open(target: LinkTarget)

    /** Whether a screen lies over the first one of the tab. For a cover that opens a screen and waits for its end. */
    val hasOpenScreens: Flow<Boolean> get() = flowOf(false)
}

/**
 * Where a link leads.
 *
 * @param keepsStack puts the screens over what the tab shows, instead of starting from its first screen.
 */
data class LinkTarget(val tab: TopLevelDestination, val routes: List<Route> = emptyList(), val keepsStack: Boolean = false)

val LocalNavigator = staticCompositionLocalOf<Navigator> { error("No navigator outside the app shell") }
