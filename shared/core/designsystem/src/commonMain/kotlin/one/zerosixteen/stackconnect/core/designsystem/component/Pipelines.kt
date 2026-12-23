package one.zerosixteen.stackconnect.core.designsystem.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.scaledWithText
import one.zerosixteen.stackconnect.core.designsystem.theme.LocalReducedMotion
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.colors
import one.zerosixteen.stackconnect.core.designsystem.theme.isLargeText
import one.zerosixteen.stackconnect.core.designsystem.theme.tabularNumbers
import org.jetbrains.compose.resources.DrawableResource

/** The state of a CI run, a job or a step, whatever the host calls it. */
enum class RunState { PASSED, FAILED, RUNNING, QUEUED, WAITING, MANUAL, NOT_RUN, CANCELED, SKIPPED }

internal val RunState.tone: StatusTone
    get() = when (this) {
        RunState.PASSED -> StatusTone.SUCCESS
        RunState.FAILED -> StatusTone.ERROR
        RunState.RUNNING -> StatusTone.INFO
        RunState.MANUAL -> StatusTone.WARNING
        RunState.WAITING, RunState.QUEUED, RunState.NOT_RUN, RunState.CANCELED, RunState.SKIPPED -> StatusTone.NEUTRAL
    }

internal val RunState.icon: DrawableResource
    get() = when (this) {
        RunState.PASSED -> StackIcons.CheckCircle
        RunState.FAILED -> StackIcons.Cancel
        RunState.RUNNING -> StackIcons.Sync
        RunState.QUEUED -> StackIcons.Schedule
        RunState.WAITING -> StackIcons.HourglassEmpty
        RunState.MANUAL -> StackIcons.PlayCircle
        RunState.NOT_RUN -> StackIcons.RadioButtonUnchecked
        RunState.CANCELED -> StackIcons.Block
        RunState.SKIPPED -> StackIcons.DoNotDisturbOn
    }

/** [text] is the state in the words of the screen. */
@Composable
fun StackRunLabel(state: RunState, text: String, modifier: Modifier = Modifier) {
    StackStatusLabel(text, state.tone, modifier, state.icon)
}

/** The state as an icon, for dense rows. It turns while the run is running. @param label the state in words. */
@Composable
fun StackRunIcon(state: RunState, label: String?, modifier: Modifier = Modifier, size: Dp = Sizes.icon) {
    val angle = if (state == RunState.RUNNING && !LocalReducedMotion.current) runningAngle() else 0f
    StackIcon(state.icon, label, modifier.rotate(angle), size.scaledWithText(), state.tone.colors.color)
}

@Composable
private fun runningAngle(): Float {
    val angle by rememberInfiniteTransition(label = "running").animateFloat(
        initialValue = 0f,
        targetValue = -360f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 1600, easing = LinearEasing)),
        label = "angle",
    )
    return angle
}

/** One stage of a run or of a release. */
@Immutable
data class Stage(val name: String, val state: RunState)

/**
 * The stages side by side, the current one taller. With large text or many stages only [progressLabel] shows, for example
 * "Test, stage 2 of 3": it is also what TalkBack reads.
 */
@Composable
fun StackStageStrip(stages: List<Stage>, progressLabel: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = progressLabel },
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
            stages.forEach { stage ->
                val isPending = stage.state.tone == StatusTone.NEUTRAL
                Box(
                    Modifier
                        .weight(1f)
                        .height(if (stage.state == RunState.RUNNING) 8.dp else 4.dp)
                        .background(if (isPending) scheme.outlineVariant else stage.state.tone.colors.color, CircleShape),
                )
            }
        }
        if (isLargeText || stages.size > MAX_NAMED_STAGES) {
            Text(progressLabel, style = MaterialTheme.typography.labelMedium)
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                stages.forEach { stage ->
                    val isCurrent = stage.state == RunState.RUNNING
                    Text(
                        stage.name,
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.run { if (isCurrent) labelSmallEmphasized else labelSmall },
                        color = if (isCurrent) scheme.onSurface else scheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        overflow = TextOverflow.Ellipsis,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

private const val MAX_NAMED_STAGES = 4

/**
 * How the last runs ended, the oldest first. A failed one is taller, so the color is not alone. [label] says it in words.
 */
@Composable
fun StackRunStrip(runs: List<RunState>, label: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier.height(RUN_STRIP_HEIGHT).clearAndSetSemantics { contentDescription = label },
        horizontalArrangement = Arrangement.spacedBy(Spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        runs.forEach { run ->
            val isNeutral = run.tone == StatusTone.NEUTRAL
            Box(
                Modifier
                    .size(width = 6.dp, height = if (run == RunState.FAILED) RUN_STRIP_HEIGHT else RUN_STRIP_HEIGHT / 2)
                    .background(if (isNeutral) scheme.outlineVariant else run.tone.colors.color, CircleShape),
            )
        }
    }
}

private val RUN_STRIP_HEIGHT = 16.dp

/** A run that is going on. [elapsed] ticks: the caller gives the text of each second. */
@Composable
fun StackLiveRun(
    title: String,
    state: RunState,
    stateText: String,
    stages: List<Stage>,
    progressLabel: String,
    modifier: Modifier = Modifier,
    current: String? = null,
    elapsed: String? = null,
    origin: String? = null,
) {
    val variant = MaterialTheme.colorScheme.onSurfaceVariant
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            StackRunLabel(state, stateText)
        }
        if (stages.isNotEmpty()) StackStageStrip(stages, progressLabel)
        if (current != null || elapsed != null) {
            Text(
                listOfNotNull(current, elapsed).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium.tabularNumbers(),
            )
        }
        if (origin != null) Text(origin, style = MaterialTheme.typography.bodySmall, color = variant)
    }
}

/** Where one step of a long operation is. */
enum class StepState { PENDING, ACTIVE, DONE, WARNING, FAILED }

/** @param stateLabel the state in words. */
@Composable
fun StackProgressStepRow(title: String, state: StepState, stateLabel: String, modifier: Modifier = Modifier, detail: String? = null) {
    Row(
        modifier.fillMaxWidth().padding(vertical = Spacing.s).semantics(mergeDescendants = true) { stateDescription = stateLabel },
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        val (icon, tone) = when (state) {
            StepState.PENDING -> StackIcons.RadioButtonUnchecked to StatusTone.NEUTRAL
            StepState.ACTIVE -> null to StatusTone.INFO
            StepState.DONE -> StackIcons.CheckCircleFilled to StatusTone.SUCCESS
            StepState.WARNING -> StackIcons.WarningFilled to StatusTone.WARNING
            StepState.FAILED -> StackIcons.CancelFilled to StatusTone.ERROR
        }
        if (icon == null) {
            CircularProgressIndicator(Modifier.size(Sizes.icon.scaledWithText()).clearAndSetSemantics { }, strokeWidth = 3.dp)
        } else {
            StackIcon(icon, contentDescription = null, size = Sizes.icon.scaledWithText(), tint = tone.colors.color)
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (detail != null) {
                Text(
                    detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (state == StepState.WARNING) tone.colors.color else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@StackPreview
@Composable
private fun PipelinesPreview() = PreviewTheme {
    Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.l)) {
        StackLiveRun(
            title = "ios-release #20261209.3",
            state = RunState.RUNNING,
            stateText = "Running",
            stages = listOf(Stage("Build", RunState.PASSED), Stage("Test", RunState.RUNNING), Stage("Deploy", RunState.QUEUED)),
            progressLabel = "Test, stage 2 of 3",
            current = "Test · Run UI tests",
            elapsed = "10:55",
            origin = "push by Alex Morgan on release/3.0",
        )
        Row { RunState.entries.forEach { StackRunIcon(it, it.name) } }
        StackProgressStepRow("Removing webhooks", StepState.ACTIVE, "In progress", detail = "3 of 4")
        StackProgressStepRow("Removing keys", StepState.PENDING, "Not started")
    }
}
