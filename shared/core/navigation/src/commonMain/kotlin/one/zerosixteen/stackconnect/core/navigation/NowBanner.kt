package one.zerosixteen.stackconnect.core.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import kotlinx.coroutines.flow.Flow

/**
 * A card another feature puts above the widgets of Now: the tip, an offer of push notifications. Bind one in the Koin module
 * of the feature. Without any, nothing shows.
 *
 * ```
 * single { TipBanner(get()) } bind NowBanner::class
 * ```
 */
interface NowBanner {
    val id: String

    /** The feature decides, with its own rules, and remembers that the user closed it. */
    val isShown: Flow<Boolean>

    /** A `StackMessageCard`, without a margin of its own. */
    @Composable
    fun Content(navigator: Navigator, modifier: Modifier)
}
