package one.zerosixteen.stackconnect.feature.push.flow

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import one.zerosixteen.stackconnect.core.designsystem.component.RunState
import one.zerosixteen.stackconnect.core.designsystem.component.StackCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackLiveRun
import one.zerosixteen.stackconnect.core.designsystem.component.StackStepHeader
import one.zerosixteen.stackconnect.core.designsystem.component.Stage
import one.zerosixteen.stackconnect.core.designsystem.theme.LocalReducedMotion
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_push_example_alert
import one.zerosixteen.stackconnect.core.resources.android_push_example_live_review
import one.zerosixteen.stackconnect.core.resources.android_push_example_live_run
import one.zerosixteen.stackconnect.core.resources.push_onb_eyebrow
import one.zerosixteen.stackconnect.core.resources.push_onb_live_ci_all_passed
import one.zerosixteen.stackconnect.core.resources.push_onb_live_ci_running
import one.zerosixteen.stackconnect.core.resources.push_onb_live_ci_started
import one.zerosixteen.stackconnect.core.resources.push_onb_live_ci_step
import one.zerosixteen.stackconnect.core.resources.push_onb_live_ci_step_archive
import one.zerosixteen.stackconnect.core.resources.push_onb_live_ci_step_checkout
import one.zerosixteen.stackconnect.core.resources.push_onb_live_ci_step_dependencies
import one.zerosixteen.stackconnect.core.resources.push_onb_live_ci_step_ui_tests
import one.zerosixteen.stackconnect.core.resources.push_onb_live_ci_step_unit_tests
import one.zerosixteen.stackconnect.core.resources.push_onb_live_ci_subtitle
import one.zerosixteen.stackconnect.core.resources.push_onb_live_ci_succeeded
import one.zerosixteen.stackconnect.core.resources.push_onb_live_review_approved
import one.zerosixteen.stackconnect.core.resources.push_onb_live_review_in_review
import one.zerosixteen.stackconnect.core.resources.push_onb_live_review_in_review_for
import one.zerosixteen.stackconnect.core.resources.push_onb_live_review_ready
import one.zerosixteen.stackconnect.core.resources.push_onb_live_review_submitted
import one.zerosixteen.stackconnect.core.resources.push_onb_live_review_subtitle
import one.zerosixteen.stackconnect.core.resources.push_onb_live_review_title
import one.zerosixteen.stackconnect.core.resources.push_onb_live_review_waiting
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** What the app does for the reader, on a drawn screen that loops. */
@Composable
internal fun LivePage(audience: FlowAudience) = FlowPage {
    val intro = audience.intro
    StackStepHeader(
        stringResource(intro.title),
        eyebrow = stringResource(Res.string.push_onb_eyebrow, 1),
        message = stringResource(intro.body),
    )
    Drawing(intro)
    Footnote(intro.foot)
}

/** For TalkBack it is one picture. */
@Composable
private fun Drawing(intro: FlowIntro) {
    val live = intro.live
    val frames = live?.frames.orEmpty()
    val last = frames.size + ALERT_FRAMES
    val label = stringResource(
        when (live) {
            LiveExample.RUN -> Res.string.android_push_example_live_run
            LiveExample.REVIEW -> Res.string.android_push_example_live_review
            null -> Res.string.android_push_example_alert
        },
    )
    val frame = rememberFrame(last)
    Surface(
        Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = label },
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.padding(Spacing.l).animateContentSize(), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
            if (live != null) StackCard { LiveFrame(live, frames[frame.coerceAtMost(frames.size - 1)]) }
            AnimatedVisibility(frame >= frames.size, enter = fadeIn(), exit = fadeOut()) { ExampleNotification(intro.alert) }
        }
    }
}

/** Without animations the last frame, which shows everything. */
@Composable
private fun rememberFrame(last: Int): Int {
    val isStill = LocalReducedMotion.current || LocalInspectionMode.current
    var frame by remember(last) { mutableIntStateOf(if (isStill) last else 0) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(last, isStill, lifecycle) {
        if (isStill) {
            frame = last
            return@LaunchedEffect
        }
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                delay(FRAME_MILLIS)
                frame = if (frame == last) 0 else frame + 1
            }
        }
    }
    return frame
}

/** @param done how many of the stages are over */
private class LiveFrameState(val done: Int, val text: StringResource, val detail: StringResource, val elapsed: String? = null)

private val runSteps = listOf(
    Res.string.push_onb_live_ci_step_checkout,
    Res.string.push_onb_live_ci_step_dependencies,
    Res.string.push_onb_live_ci_step_unit_tests,
    Res.string.push_onb_live_ci_step_ui_tests,
    Res.string.push_onb_live_ci_step_archive,
)

private val LiveExample.frames: List<LiveFrameState>
    get() = when (this) {
        LiveExample.RUN -> listOf("0:08", "0:35", "1:22", "2:08", "2:50").mapIndexed { index, elapsed ->
            val text = if (index == 0) Res.string.push_onb_live_ci_started else Res.string.push_onb_live_ci_running
            LiveFrameState(index, text, runSteps[index], elapsed)
        } + LiveFrameState(runSteps.size, Res.string.push_onb_live_ci_succeeded, Res.string.push_onb_live_ci_all_passed, "3:02")

        LiveExample.REVIEW -> listOf(
            LiveFrameState(0, Res.string.push_onb_live_review_waiting, Res.string.push_onb_live_review_submitted),
            LiveFrameState(1, Res.string.push_onb_live_review_in_review, Res.string.push_onb_live_review_in_review_for),
            LiveFrameState(REVIEW_STAGES, Res.string.push_onb_live_review_approved, Res.string.push_onb_live_review_ready),
        )
    }

@Composable
private fun LiveFrame(example: LiveExample, frame: LiveFrameState) {
    val count = if (example == LiveExample.RUN) runSteps.size else REVIEW_STAGES
    val isDone = frame.done == count
    val detail = stringResource(frame.detail)
    StackLiveRun(
        title = if (example == LiveExample.RUN) RUN_TITLE else stringResource(Res.string.push_onb_live_review_title),
        state = if (isDone) RunState.PASSED else RunState.RUNNING,
        stateText = stringResource(frame.text),
        stages = List(count) { index ->
            Stage(
                index.toString(),
                when {
                    index < frame.done -> RunState.PASSED
                    index == frame.done -> RunState.RUNNING
                    else -> RunState.NOT_RUN
                },
            )
        },
        progressLabel = detail,
        // The label of the stages says the rest already.
        current = if (example == LiveExample.RUN && !isDone) {
            stringResource(Res.string.push_onb_live_ci_step, frame.done + 1, detail)
        } else {
            null
        },
        elapsed = frame.elapsed,
        origin = stringResource(
            if (example == LiveExample.RUN) Res.string.push_onb_live_ci_subtitle else Res.string.push_onb_live_review_subtitle,
        ),
    )
}

/** Names of things, the same in every language. */
private const val RUN_TITLE = "checkout-ios · Build & Test"
private const val REVIEW_STAGES = 3
private const val FRAME_MILLIS = 1_100L

/** How long the alert stays. */
private const val ALERT_FRAMES = 4
