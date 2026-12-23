package one.zerosixteen.stackconnect.core.navigation

import androidx.compose.runtime.Composable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * What a feature shows over the whole app, whatever screen is open: a dialog, a sheet or a cover, never something in
 * the layout. Bind it in the Koin module of the feature, as a `FeatureEntry`. The app lock stays above it.
 */
interface AppOverlay {
    /** @param navigator of the tab that shows. */
    @Composable
    fun Content(navigator: Navigator)
}

/** Starts the screens over, as after "Delete All Accounts": no tab keeps what it showed. */
class AppRestart {
    private val restarts = MutableStateFlow(0)

    /** Another number after each restart. */
    val count: StateFlow<Int> = restarts.asStateFlow()

    fun restart() = restarts.update { it + 1 }
}
