package one.zerosixteen.stackconnect.feature.now.common

import androidx.compose.runtime.Immutable
import one.zerosixteen.stackconnect.core.catalog.runState
import one.zerosixteen.stackconnect.core.catalog.text
import one.zerosixteen.stackconnect.core.catalog.triggerText
import one.zerosixteen.stackconnect.core.designsystem.component.RunState
import one.zerosixteen.stackconnect.core.designsystem.component.Stage
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodePipelineJobDisplayState
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodePipelineRunProgress
import one.zerosixteen.stackconnect.core.model.CodePipelineRunSegment
import one.zerosixteen.stackconnect.core.model.CodePipelineStatus
import one.zerosixteen.stackconnect.core.model.pipelineStatus
import one.zerosixteen.stackconnect.core.now.NowCardContent
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.today_delivery_stage_progress
import one.zerosixteen.stackconnect.core.resources.today_run_job_progress
import one.zerosixteen.stackconnect.core.resources.today_run_state_awaiting_approval
import one.zerosixteen.stackconnect.core.resources.today_run_trigger_on_branch

/** What the card of a live run says, without its clock. */
@Immutable
internal data class RunLook(
    val state: RunState,
    val stateText: UiText,
    /** Empty while the jobs are not known. */
    val stages: List<Stage>,
    /** "Test, stage 2 of 3". */
    val progress: UiText?,
    /** "Test · Run UI tests". */
    val current: String?,
    /** "push by avery on main". */
    val trigger: UiText?,
)

internal fun NowCardContent.PipelineRun.runLook(): RunLook {
    val status = when {
        progress?.isRunning == true -> CodePipelineStatus.RUNNING
        else -> run.pipelineStatus
    }
    val awaitsApproval = progress?.awaitsApproval == true
    return RunLook(
        state = if (awaitsApproval) RunState.MANUAL else status.runState,
        stateText = if (awaitsApproval) UiText.of(Res.string.today_run_state_awaiting_approval) else status.text,
        stages = progress?.segments.orEmpty().map { Stage(it.title, it.state.runState) },
        progress = progress?.takeIf { it.segments.isNotEmpty() }?.position(),
        current = progress?.current?.words,
        trigger = run.trigger(repository.host),
    )
}

internal fun CodePipelineRun.trigger(host: CodeHostKind): UiText? {
    val what = triggerText(host)
    val branch = this.branch
    return when {
        what == null -> branch?.let(UiText::Plain)
        branch == null -> what
        else -> UiText.of(Res.string.today_run_trigger_on_branch, what, branch)
    }
}

/** The last one when everything ended. */
private fun CodePipelineRunProgress.position(): UiText {
    val segment = current ?: segments.last()
    val format = if (isStages) Res.string.today_delivery_stage_progress else Res.string.today_run_job_progress
    return UiText.of(format, segment.name ?: segment.job ?: segment.title, segments.indexOf(segment) + 1, segments.size)
}

private val CodePipelineRunSegment.words: String?
    get() = listOfNotNull(name, job).filter(String::isNotEmpty).joinToString(" · ").ifEmpty { null }

/** "+3" for the stages at the end that share a segment. */
private val CodePipelineRunSegment.title: String get() = name ?: "+${foldedCount ?: 0}"

internal val CodePipelineJobDisplayState.runState: RunState
    get() = when (this) {
        CodePipelineJobDisplayState.SUCCEEDED -> RunState.PASSED
        CodePipelineJobDisplayState.FAILED -> RunState.FAILED
        CodePipelineJobDisplayState.RUNNING -> RunState.RUNNING
        CodePipelineJobDisplayState.QUEUED -> RunState.QUEUED
        CodePipelineJobDisplayState.WAITING -> RunState.WAITING
        CodePipelineJobDisplayState.MANUAL -> RunState.MANUAL
        CodePipelineJobDisplayState.NOT_RUN -> RunState.NOT_RUN
        CodePipelineJobDisplayState.CANCELLED -> RunState.CANCELED
        CodePipelineJobDisplayState.SKIPPED, CodePipelineJobDisplayState.NEUTRAL -> RunState.SKIPPED
    }
