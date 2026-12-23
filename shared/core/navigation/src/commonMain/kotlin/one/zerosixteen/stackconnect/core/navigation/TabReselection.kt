package one.zerosixteen.stackconnect.core.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/** Set by the shell: a value each time the user taps the tab that is already open, at its first screen. */
val LocalTabReselections = staticCompositionLocalOf<Flow<Unit>> { emptyFlow() }

/** For the first screen of a tab: scroll to the top here. */
@Composable
fun OnTabReselected(action: suspend () -> Unit) {
    val reselections = LocalTabReselections.current
    val current by rememberUpdatedState(action)
    LaunchedEffect(reselections) { reselections.collect { current() } }
}
