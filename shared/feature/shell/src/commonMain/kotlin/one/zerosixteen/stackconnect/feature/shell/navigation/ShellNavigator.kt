package one.zerosixteen.stackconnect.feature.shell.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.navigation.LinkTarget
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.Route
import one.zerosixteen.stackconnect.core.navigation.TopLevelDestination

/** The first screen of a tab. */
@Serializable
internal data object TabRoot

/** Shown when no feature has the screen: a link can ask for one that is not built yet. */
@Serializable
internal data object MissingScreen

/**
 * The tab that shows and the screens of each one. Every tab has a controller of its own, so it keeps its screens while
 * another one shows, and a link can start one over without touching the rest.
 */
@Stable
internal class ShellNavigator(
    private val controllers: Map<TopLevelDestination, NavHostController>,
    selected: TopLevelDestination = TopLevelDestination.NOW,
) {
    var selected by mutableStateOf(selected)
        private set

    /** Links a tab still has to open: before a tab has shown once, its controller knows no screens. */
    val pending = mutableStateMapOf<TopLevelDestination, LinkTarget>()

    fun controller(tab: TopLevelDestination): NavHostController = controllers.getValue(tab)

    /** Shows a tab with the screens it had. */
    fun select(tab: TopLevelDestination) {
        selected = tab
    }

    /** Back to the first screen of the tab that shows. `false` when it is there already. */
    fun popToRoot(): Boolean = controller(selected).popBackStack(TabRoot, inclusive = false)

    fun open(target: LinkTarget) {
        pending[target.tab] = target
        select(target.tab)
    }

    /** Called by the tab once it shows. */
    fun openPending(tab: TopLevelDestination) {
        val target = pending.remove(tab) ?: return
        if (!target.keepsStack) controller(tab).popBackStack(TabRoot, inclusive = false)
        target.routes.forEach(navigator(tab)::open)
    }

    /** What the screens of a tab get. It stays in its tab, also when a slow answer comes after the user has left. */
    fun navigator(tab: TopLevelDestination): Navigator = object : Navigator {
        private val controller = controller(tab)

        override fun open(route: Route) {
            if (controller.graph.findNode(route) != null) {
                controller.navigate(route) { launchSingleTop = true }
            } else {
                StackLog.tag("Navigation").w { "No feature has ${route::class.simpleName}" }
                controller.navigate(MissingScreen) { launchSingleTop = true }
            }
        }

        override fun back() {
            if (controller.currentDestination?.hasRoute<TabRoot>() == false) controller.popBackStack()
        }

        override fun backToRoot() {
            controller.popBackStack(TabRoot, inclusive = false)
            // What is gone may be open in the other tabs too: they start over when they show.
            controllers.keys.filter { it != tab && it !in pending }.forEach { pending[it] = LinkTarget(it) }
        }

        override fun open(target: LinkTarget) = this@ShellNavigator.open(target)

        override val hasOpenScreens: Flow<Boolean> =
            controller.currentBackStackEntryFlow.map { !it.destination.hasRoute<TabRoot>() }.distinctUntilChanged()
    }
}

@Composable
internal fun rememberShellNavigator(): ShellNavigator {
    val controllers = TopLevelDestination.entries.associateWith { rememberNavController() }
    // Kept when the activity is made anew, not between launches.
    var saved by rememberSaveable { mutableStateOf(TopLevelDestination.NOW) }
    val navigator = remember { ShellNavigator(controllers, saved) }
    if (saved != navigator.selected) saved = navigator.selected
    return navigator
}
