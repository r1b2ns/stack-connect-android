package one.zerosixteen.stackconnect.feature.now.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** The time the screen was last built with. Of the day and of the minutes, not of what ticks. */
internal val LocalNow = compositionLocalOf { Instant.DISTANT_PAST }

/** One second after the other while the screen is visible. Only what is running reads it. */
internal val LocalSeconds = staticCompositionLocalOf<State<Instant>> { mutableStateOf(Instant.DISTANT_PAST) }

/** @param ticks something on screen counts seconds: without it nothing wakes up */
@Composable
internal fun ProvideTime(now: Instant, ticks: Boolean, content: @Composable () -> Unit) {
    val seconds = remember { mutableStateOf(now) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner, ticks, now) {
        seconds.value = now
        if (!ticks) return@LaunchedEffect
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                seconds.value = Clock.System.now()
                delay(1.seconds)
            }
        }
    }
    CompositionLocalProvider(LocalNow provides now, LocalSeconds provides seconds, content = content)
}
