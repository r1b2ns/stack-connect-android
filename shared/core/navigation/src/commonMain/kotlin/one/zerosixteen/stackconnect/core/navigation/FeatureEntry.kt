package one.zerosixteen.stackconnect.core.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavGraphBuilder

/**
 * What a feature adds to the app. Bind it in the Koin module of the feature: the shell finds every entry.
 *
 * ```
 * single { ReviewsEntry() } bind FeatureEntry::class
 * ```
 */
interface FeatureEntry {
    /** The first screen of a tab, for the feature that owns the tab. */
    val roots: Map<TopLevelDestination, @Composable (Navigator) -> Unit> get() = emptyMap()

    /** Adds the screens with `composable<SomeRoute> { }`. Called once per tab: every screen opens in every tab. */
    fun NavGraphBuilder.screens(navigator: Navigator)
}
