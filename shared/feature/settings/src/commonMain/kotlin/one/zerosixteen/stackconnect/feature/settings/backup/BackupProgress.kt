package one.zerosixteen.stackconnect.feature.settings.backup

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.designsystem.component.BlockingStep
import one.zerosixteen.stackconnect.core.designsystem.component.StackBlockingTask
import one.zerosixteen.stackconnect.core.designsystem.component.StepState
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIconTile
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.files.KeepScreenOn
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.done
import one.zerosixteen.stackconnect.core.resources.failed_031a
import one.zerosixteen.stackconnect.core.resources.in_progress
import one.zerosixteen.stackconnect.core.resources.needs_attention
import one.zerosixteen.stackconnect.core.resources.stackconnect_is_locked_until_this
import one.zerosixteen.stackconnect.core.resources.step_of_b877
import one.zerosixteen.stackconnect.core.resources.text_ce12
import one.zerosixteen.stackconnect.core.resources.waiting
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import java.text.NumberFormat
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** How far an export or an import is. The steps are the ones of what was selected. */
@Immutable
internal data class RunProgress<S>(
    val steps: List<S>,
    val current: S? = null,
    val finished: Set<S> = emptySet(),
    /** Finished, but not all of it. */
    val warned: Set<S> = emptySet(),
    /** Of the step that runs, from 0 to 1. */
    val fraction: Float = 0f,
) {
    val progress: Float get() = if (steps.isEmpty()) 0f else ((finished.size + fraction) / steps.size).coerceAtMost(1f)

    /** From 1. */
    val number: Int get() = (current?.let(steps::indexOf) ?: (finished.size - 1)).coerceAtLeast(0) + 1

    fun started(step: S) = if (step in steps) copy(current = step, fraction = 0f) else this

    fun finished(step: S, hasWarning: Boolean = false) = if (step in steps) {
        copy(finished = finished + step, warned = if (hasWarning) warned + step else warned, fraction = 0f)
    } else {
        this
    }

    fun state(step: S): StepState = when (step) {
        in warned -> StepState.WARNING
        in finished -> StepState.DONE
        current -> StepState.ACTIVE
        else -> StepState.PENDING
    }
}

/**
 * Runs [work] and gives what it reports to [show], each end no sooner than [minimum] after what came before it: a step that
 * takes no time can still be read. Ends when everything was shown.
 */
internal suspend fun <E, T> paced(
    isEnd: (E) -> Boolean,
    show: (E) -> Unit,
    minimum: Duration = 350.milliseconds,
    work: suspend ((E) -> Unit) -> T,
): T = coroutineScope {
    val events = Channel<E>(Channel.UNLIMITED)
    val showing = launch {
        for (event in events) {
            if (isEnd(event)) delay(minimum)
            show(event)
        }
    }
    val result = try {
        work { events.trySend(it) }
    } finally {
        events.close()
    }
    showing.join()
    result
}

/** @param detail `null` when the title says it all */
internal class StepText(val title: String, val detail: String?)

/** Covers the app until the work ends: nobody should close it halfway. */
@Composable
internal fun <S> BackupRunning(
    title: StringResource,
    subtitle: String,
    icon: DrawableResource,
    color: Color,
    run: RunProgress<S>,
    text: @Composable (S) -> StepText,
    extra: (@Composable () -> Unit)? = null,
) {
    val percent = remember { NumberFormat.getPercentInstance() }
    KeepScreenOn()
    StackBlockingTask(
        stringResource(title),
        subtitle,
        run.progress,
        stringResource(
            Res.string.text_ce12,
            stringResource(Res.string.step_of_b877, run.number, run.steps.size),
            percent.format(run.progress),
        ),
        run.steps.mapIndexed { index, step ->
            val words = text(step)
            val state = run.state(step)
            BlockingStep(index.toString(), words.title, state, stringResource(state.label), words.detail)
        },
        stringResource(Res.string.stackconnect_is_locked_until_this),
        leading = { StackIconTile(icon, color, size = Sizes.iconHero) },
        extra = extra,
    )
}

internal val StepState.label: StringResource
    get() = when (this) {
        StepState.PENDING -> Res.string.waiting
        StepState.ACTIVE -> Res.string.in_progress
        StepState.DONE -> Res.string.done
        StepState.WARNING -> Res.string.needs_attention
        StepState.FAILED -> Res.string.failed_031a
    }
