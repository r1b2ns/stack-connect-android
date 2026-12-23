package one.zerosixteen.stackconnect.core.catalog

import one.zerosixteen.stackconnect.core.designsystem.component.RunState
import one.zerosixteen.stackconnect.core.model.CodePipelineStatus
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.canceled
import one.zerosixteen.stackconnect.core.resources.finished
import one.zerosixteen.stackconnect.core.resources.now_run_failed
import one.zerosixteen.stackconnect.core.resources.now_run_passed
import one.zerosixteen.stackconnect.core.resources.now_run_queued
import one.zerosixteen.stackconnect.core.resources.now_run_running
import one.zerosixteen.stackconnect.core.resources.now_run_skipped

/** The state of a run in words. */
val CodePipelineStatus.text: UiText
    get() = UiText.of(
        when (this) {
            CodePipelineStatus.QUEUED -> Res.string.now_run_queued
            CodePipelineStatus.RUNNING -> Res.string.now_run_running
            CodePipelineStatus.SUCCEEDED -> Res.string.now_run_passed
            CodePipelineStatus.FAILED -> Res.string.now_run_failed
            CodePipelineStatus.CANCELLED -> Res.string.canceled
            CodePipelineStatus.SKIPPED -> Res.string.now_run_skipped
            CodePipelineStatus.NEUTRAL -> Res.string.finished
        },
    )

/** How it is drawn. A run that ended neither well nor badly looks like a skipped one: gray, with a dash. */
val CodePipelineStatus.runState: RunState
    get() = when (this) {
        CodePipelineStatus.QUEUED -> RunState.QUEUED
        CodePipelineStatus.RUNNING -> RunState.RUNNING
        CodePipelineStatus.SUCCEEDED -> RunState.PASSED
        CodePipelineStatus.FAILED -> RunState.FAILED
        CodePipelineStatus.CANCELLED -> RunState.CANCELED
        CodePipelineStatus.SKIPPED, CodePipelineStatus.NEUTRAL -> RunState.SKIPPED
    }
