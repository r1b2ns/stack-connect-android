package one.zerosixteen.stackconnect.feature.projects.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant

/** The time, again [every] so often while the screen is in front. `null` stands still. */
@Composable
internal fun rememberNow(clock: Clock, every: Duration?): State<Instant> {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    return produceState(clock.now(), clock, every) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            value = clock.now()
            while (every != null) {
                delay(every)
                value = clock.now()
            }
        }
    }
}
