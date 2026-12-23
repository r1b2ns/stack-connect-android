package one.zerosixteen.stackconnect.feature.code.runs

import androidx.compose.runtime.Composable
import kotlinx.coroutines.job
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.model.CodeDeploymentDecision
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodePipelineJobDisplayState
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodeRunJobCount
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_code_deploy_approve_text
import one.zerosixteen.stackconnect.core.resources.android_code_deploy_approve_title
import one.zerosixteen.stackconnect.core.resources.android_code_deploy_reject_text
import one.zerosixteen.stackconnect.core.resources.android_code_deploy_reject_title
import one.zerosixteen.stackconnect.core.resources.android_code_job_run
import one.zerosixteen.stackconnect.core.resources.android_code_job_run_text
import one.zerosixteen.stackconnect.core.resources.android_code_job_run_title
import one.zerosixteen.stackconnect.core.resources.approve
import one.zerosixteen.stackconnect.core.resources.code_write_cancel_run
import one.zerosixteen.stackconnect.core.resources.code_write_confirm_cancel_message
import one.zerosixteen.stackconnect.core.resources.code_write_confirm_cancel_title
import one.zerosixteen.stackconnect.core.resources.code_write_confirm_every_job
import one.zerosixteen.stackconnect.core.resources.code_write_confirm_failed_jobs
import one.zerosixteen.stackconnect.core.resources.code_write_confirm_failed_jobs_of
import one.zerosixteen.stackconnect.core.resources.code_write_confirm_failed_stages
import one.zerosixteen.stackconnect.core.resources.code_write_confirm_failed_stages_of
import one.zerosixteen.stackconnect.core.resources.code_write_confirm_new_run
import one.zerosixteen.stackconnect.core.resources.code_write_confirm_passed_jobs_stay
import one.zerosixteen.stackconnect.core.resources.code_write_confirm_passed_stages_stay
import one.zerosixteen.stackconnect.core.resources.code_write_confirm_restart_all_button
import one.zerosixteen.stackconnect.core.resources.code_write_confirm_restart_all_title
import one.zerosixteen.stackconnect.core.resources.code_write_confirm_restart_failed_jobs_button
import one.zerosixteen.stackconnect.core.resources.code_write_confirm_restart_failed_stages_button
import one.zerosixteen.stackconnect.core.resources.code_write_confirm_restart_failed_stages_title
import one.zerosixteen.stackconnect.core.resources.code_write_confirm_restart_failed_title
import one.zerosixteen.stackconnect.core.resources.code_write_confirm_restart_jobs
import one.zerosixteen.stackconnect.core.resources.code_write_confirm_restart_stages
import one.zerosixteen.stackconnect.core.resources.code_write_confirm_then_stages
import one.zerosixteen.stackconnect.core.resources.code_write_keep_running
import one.zerosixteen.stackconnect.core.resources.code_write_run_pipeline
import one.zerosixteen.stackconnect.core.resources.reject
import one.zerosixteen.stackconnect.feature.code.list.host
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private class QuestionWords(
    val title: String,
    val text: String,
    val confirm: String,
    val isDestructive: Boolean = false,
    val dismiss: String? = null,
)

/** Says exactly what will run, before it does. */
@Composable
internal fun RunQuestionDialog(state: RunState, question: RunQuestion, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val run = state.run.value ?: return
    val words = when (question) {
        RunQuestion.RestartFailed -> restartFailedWords(state, run)

        RunQuestion.RestartAll -> restartAllWords(state, run)

        RunQuestion.Cancel -> QuestionWords(
            stringResource(Res.string.code_write_confirm_cancel_title),
            stringResource(Res.string.code_write_confirm_cancel_message, run.label()),
            stringResource(Res.string.code_write_cancel_run),
            isDestructive = true,
            dismiss = stringResource(Res.string.code_write_keep_running),
        )

        is RunQuestion.Decide -> decideWords(question, run)

        is RunQuestion.Play -> QuestionWords(
            stringResource(Res.string.android_code_job_run_title),
            stringResource(Res.string.android_code_job_run_text, question.job.name),
            stringResource(Res.string.android_code_job_run),
        )
    }
    if (words.dismiss == null) {
        StackConfirmDialog(words.title, words.text, words.confirm, onConfirm, onDismiss, isDestructive = words.isDestructive)
    } else {
        StackConfirmDialog(
            words.title,
            words.text,
            words.confirm,
            onConfirm,
            onDismiss,
            isDestructive = words.isDestructive,
            dismissText = words.dismiss,
        )
    }
}

/** Azure DevOps restarts whole stages. */
@Composable
private fun restartFailedWords(state: RunState, run: CodePipelineRun): QuestionWords {
    val byStage = state.host == CodeHostKind.AZURE_DEV_OPS
    val overview = state.jobs.value
    val failed = when {
        overview == null -> 0
        byStage -> overview.stages.count { it.state == CodePipelineJobDisplayState.FAILED }
        else -> (overview.jobCount as? CodeRunJobCount.Failed)?.failed ?: 0
    }
    val title = stringResource(
        if (byStage) Res.string.code_write_confirm_restart_failed_stages_title else Res.string.code_write_confirm_restart_failed_title,
    )
    if (failed == 0) {
        return QuestionWords(
            title,
            stringResource(
                if (byStage) Res.string.code_write_confirm_failed_stages_of else Res.string.code_write_confirm_failed_jobs_of,
                run.label(),
            ),
            stringResource(
                if (byStage) {
                    Res.string.code_write_confirm_restart_failed_stages_button
                } else {
                    Res.string.code_write_confirm_restart_failed_jobs_button
                },
            ),
        )
    }
    val what = if (byStage) Res.plurals.code_write_confirm_failed_stages else Res.plurals.code_write_confirm_failed_jobs
    val then = overview
        ?.notRunStages
        .orEmpty()
        .takeIf { it.isNotEmpty() && !byStage }
        ?.joinToString()
    val text = listOfNotNull(
        pluralStringResource(what, failed, failed),
        then?.let { stringResource(Res.string.code_write_confirm_then_stages, it) },
        stringResource(
            if (byStage) Res.string.code_write_confirm_passed_stages_stay else Res.string.code_write_confirm_passed_jobs_stay,
        ),
    ).joinToString(" ")
    val button = if (byStage) Res.plurals.code_write_confirm_restart_stages else Res.plurals.code_write_confirm_restart_jobs
    return QuestionWords(title, text, pluralStringResource(button, failed, failed))
}

@Composable
private fun restartAllWords(state: RunState, run: CodePipelineRun): QuestionWords {
    val branch = run.branch.orEmpty()
    return QuestionWords(
        stringResource(Res.string.code_write_confirm_restart_all_title),
        if (state.host == CodeHostKind.GITHUB) {
            stringResource(Res.string.code_write_confirm_every_job, run.label(), branch)
        } else {
            stringResource(
                Res.string.code_write_confirm_new_run,
                run.name?.ifBlank { null } ?: stringResource(Res.string.code_write_run_pipeline),
                branch,
            )
        },
        stringResource(Res.string.code_write_confirm_restart_all_button),
    )
}

@Composable
private fun decideWords(question: RunQuestion.Decide, run: CodePipelineRun): QuestionWords {
    val approves = question.decision == CodeDeploymentDecision.APPROVED
    return QuestionWords(
        stringResource(if (approves) Res.string.android_code_deploy_approve_title else Res.string.android_code_deploy_reject_title),
        stringResource(
            if (approves) Res.string.android_code_deploy_approve_text else Res.string.android_code_deploy_reject_text,
            run.label(),
            question.environment,
        ),
        stringResource(if (approves) Res.string.approve else Res.string.reject),
        isDestructive = !approves,
    )
}
