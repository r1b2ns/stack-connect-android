package one.zerosixteen.stackconnect.feature.code.runs

import androidx.compose.runtime.Composable
import one.zerosixteen.stackconnect.core.designsystem.component.RunState
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodePipelineJobDisplayState
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.canceled
import one.zerosixteen.stackconnect.core.resources.code_job_not_run
import one.zerosixteen.stackconnect.core.resources.code_job_waiting_for_approval
import one.zerosixteen.stackconnect.core.resources.code_job_waiting_for_jobs
import one.zerosixteen.stackconnect.core.resources.code_job_waiting_for_stage
import one.zerosixteen.stackconnect.core.resources.code_runs_title_pipelines
import one.zerosixteen.stackconnect.core.resources.code_runs_title_runs
import one.zerosixteen.stackconnect.core.resources.code_stage_awaiting_approval
import one.zerosixteen.stackconnect.core.resources.code_stage_waiting
import one.zerosixteen.stackconnect.core.resources.code_write_run_pipeline
import one.zerosixteen.stackconnect.core.resources.finished
import one.zerosixteen.stackconnect.core.resources.now_run_failed
import one.zerosixteen.stackconnect.core.resources.now_run_passed
import one.zerosixteen.stackconnect.core.resources.now_run_queued
import one.zerosixteen.stackconnect.core.resources.now_run_running
import one.zerosixteen.stackconnect.core.resources.now_run_skipped
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

internal val CodeHostKind.runsTitle: StringResource
    get() = if (this == CodeHostKind.GITHUB) Res.string.code_runs_title_runs else Res.string.code_runs_title_pipelines

/** "UI Tests #811". */
@Composable
internal fun CodePipelineRun.label(): String =
    listOfNotNull(name?.ifBlank { null } ?: stringResource(Res.string.code_write_run_pipeline), runNumber?.let { "#$it" }).joinToString(" ")

/** The same where there is no composition; the name of the workflow is the only word that changes with the language. */
internal val CodePipelineRun.labelText: UiText
    get() {
        val number = runNumber?.let { " #$it" }.orEmpty()
        return name?.ifBlank { null }?.let { UiText.Plain(it + number) } ?: UiText.Plain("#${runNumber ?: id}")
    }

internal val CodePipelineJobDisplayState.drawn: RunState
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

/** @param isStage a stage is shorter about why it waits. */
@Composable
internal fun CodePipelineJobDisplayState.words(host: CodeHostKind, isStage: Boolean = false): String = stringResource(
    when (this) {
        CodePipelineJobDisplayState.SUCCEEDED -> {
            Res.string.now_run_passed
        }

        CodePipelineJobDisplayState.FAILED -> {
            Res.string.now_run_failed
        }

        CodePipelineJobDisplayState.RUNNING -> {
            Res.string.now_run_running
        }

        CodePipelineJobDisplayState.QUEUED -> {
            Res.string.now_run_queued
        }

        CodePipelineJobDisplayState.WAITING -> {
            when {
                isStage -> Res.string.code_stage_waiting
                host == CodeHostKind.GITHUB -> Res.string.code_job_waiting_for_jobs
                else -> Res.string.code_job_waiting_for_stage
            }
        }

        CodePipelineJobDisplayState.MANUAL -> {
            if (isStage) Res.string.code_stage_awaiting_approval else Res.string.code_job_waiting_for_approval
        }

        CodePipelineJobDisplayState.NOT_RUN -> {
            Res.string.code_job_not_run
        }

        CodePipelineJobDisplayState.CANCELLED -> {
            Res.string.canceled
        }

        CodePipelineJobDisplayState.SKIPPED -> {
            Res.string.now_run_skipped
        }

        CodePipelineJobDisplayState.NEUTRAL -> {
            Res.string.finished
        }
    },
)
