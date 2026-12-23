package one.zerosixteen.stackconnect.core.designsystem.analytics

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.delay
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.AnalyticsValue
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.countBucket
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorPresentation
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen

/** Set by the app. Without one, as in previews, nothing is sent. */
val LocalAnalyticsTracker = staticCompositionLocalOf<AnalyticsTracker?> { null }

/** The screen the components below belong to. [TrackedScreen] sets it. */
val LocalAnalyticsScreen = compositionLocalOf<AnalyticsScreen?> { null }

/**
 * Counts a screen each time it comes to the front, and tells the components in [content] where they are. Turning the
 * device, or a new version of the content, is not another visit.
 */
@Composable
fun TrackedScreen(screen: AnalyticsScreen, details: Map<String, AnalyticsValue> = emptyMap(), content: @Composable () -> Unit) {
    val tracker = LocalAnalyticsTracker.current
    val changesConfiguration = rememberIsChangingConfiguration()
    // Another screen or tab over this one ends the visit: only a new configuration keeps it.
    val keptWhileTurning = Saver<MutableState<Boolean>, Boolean>(
        save = { it.value && changesConfiguration() },
        restore = { mutableStateOf(it) },
    )
    var isCounted by rememberSaveable(screen, saver = keptWhileTurning) { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (!isCounted) {
            isCounted = true
            tracker?.track(AnalyticsEvent.screenView(screen, details))
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { if (!changesConfiguration()) isCounted = false }
    CompositionLocalProvider(LocalAnalyticsScreen provides screen, content = content)
}

/** Whether the screen stops only to start again at once, turned or resized. */
@Composable
internal expect fun rememberIsChangingConfiguration(): () -> Boolean

/** Counts an error the user sees, once for as long as it is the same one. The message itself is never sent. */
@Composable
fun TrackErrorShown(message: String?, presentation: AnalyticsErrorPresentation, category: AnalyticsErrorCategory) {
    val tracker = LocalAnalyticsTracker.current
    val screen = LocalAnalyticsScreen.current ?: return
    LaunchedEffect(message) {
        if (message != null) tracker?.track(AnalyticsEvent.errorShown(presentation, category, screen))
    }
}

/**
 * Counts a search once, after the user stops typing, with how many results it had. It starts over when the field is
 * empty again. The text is never sent.
 */
@Composable
fun TrackSearch(query: String, resultCount: Int) {
    val tracker = LocalAnalyticsTracker.current
    val screen = LocalAnalyticsScreen.current ?: return
    val count by rememberUpdatedState(resultCount)
    var isCounted by remember { mutableStateOf(false) }
    LaunchedEffect(query) {
        if (query.isBlank()) {
            isCounted = false
        } else if (!isCounted) {
            delay(SETTLE_MILLIS)
            isCounted = true
            val details = mapOf(AnalyticsParameterKey.RESULT_COUNT_BUCKET to countBucket(count).value.analytics)
            tracker?.track(AnalyticsEvent.action(AnalyticsAction.SEARCH, null, screen, details))
        }
    }
}

private const val SETTLE_MILLIS = 1_500L
