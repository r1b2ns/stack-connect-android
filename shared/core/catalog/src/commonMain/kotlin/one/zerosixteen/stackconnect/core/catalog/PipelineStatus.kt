package one.zerosixteen.stackconnect.core.catalog

import one.zerosixteen.stackconnect.core.designsystem.component.RunState
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodePipelineStatus
import one.zerosixteen.stackconnect.core.model.CodePipelineTrigger
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.canceled
import one.zerosixteen.stackconnect.core.resources.code_runs_trigger_by
import one.zerosixteen.stackconnect.core.resources.code_runs_trigger_by_author
import one.zerosixteen.stackconnect.core.resources.code_runs_trigger_manual
import one.zerosixteen.stackconnect.core.resources.code_runs_trigger_pull_request
import one.zerosixteen.stackconnect.core.resources.code_runs_trigger_pull_request_number
import one.zerosixteen.stackconnect.core.resources.code_runs_trigger_push
import one.zerosixteen.stackconnect.core.resources.code_runs_trigger_scheduled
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

/** "push by avery", "PR #121 by avery", "scheduled"; `null` when the host says neither what nor who. */
fun CodePipelineRun.triggerText(host: CodeHostKind): UiText? {
    val number = pullRequestNumber
    val what = when (trigger) {
        CodePipelineTrigger.PUSH -> UiText.of(Res.string.code_runs_trigger_push)

        CodePipelineTrigger.MANUAL -> UiText.of(Res.string.code_runs_trigger_manual)

        CodePipelineTrigger.SCHEDULE -> return UiText.of(Res.string.code_runs_trigger_scheduled)

        CodePipelineTrigger.PULL_REQUEST -> when {
            number == null -> UiText.of(Res.string.code_runs_trigger_pull_request)
            host == CodeHostKind.GITLAB -> UiText.Plain("!$number")
            else -> UiText.of(Res.string.code_runs_trigger_pull_request_number, number)
        }

        CodePipelineTrigger.OTHER, null -> null
    }
    val who = author
    return when {
        who == null -> what
        what == null -> UiText.of(Res.string.code_runs_trigger_by_author, who)
        else -> UiText.of(Res.string.code_runs_trigger_by, what, who)
    }
}
