package one.zerosixteen.stackconnect.feature.code.runs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.job
import one.zerosixteen.stackconnect.core.catalog.asElapsed
import one.zerosixteen.stackconnect.core.catalog.runState
import one.zerosixteen.stackconnect.core.catalog.text
import one.zerosixteen.stackconnect.core.designsystem.code.StackCodeBlock
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoticeRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlaceholderRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackRunIcon
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodePipelineJob
import one.zerosixteen.stackconnect.core.model.CodePipelineJobDisplayState
import one.zerosixteen.stackconnect.core.model.CodePipelineJobHold
import one.zerosixteen.stackconnect.core.model.CodePipelineStatus
import one.zerosixteen.stackconnect.core.model.CodeRunJob
import one.zerosixteen.stackconnect.core.model.pipelineStatus
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_code_deploy_azure
import one.zerosixteen.stackconnect.core.resources.android_code_job_run
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.code_job_awaits_approval
import one.zerosixteen.stackconnect.core.resources.code_job_did_not_run
import one.zerosixteen.stackconnect.core.resources.code_job_not_started
import one.zerosixteen.stackconnect.core.resources.code_job_runs_after
import one.zerosixteen.stackconnect.core.resources.collapsed
import one.zerosixteen.stackconnect.core.resources.expanded
import one.zerosixteen.stackconnect.core.resources.today_run_detail_failing_step
import one.zerosixteen.stackconnect.core.resources.today_run_detail_last_lines
import one.zerosixteen.stackconnect.core.resources.today_run_detail_no_log
import one.zerosixteen.stackconnect.feature.code.common.Part
import one.zerosixteen.stackconnect.feature.code.common.ProblemRow
import one.zerosixteen.stackconnect.feature.code.list.host
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Instant

@Composable
internal fun JobRow(
    job: CodeRunJob,
    host: CodeHostKind,
    isOpen: Boolean,
    now: Instant,
    position: RowPosition,
    /** It opens in the pane at the side, not under the row. */
    isBeside: Boolean,
    onToggle: () -> Unit,
) {
    val hasRun = job.job.startedAt != null
    val time = job.job.startedAt?.let { start -> ((job.job.finishedAt ?: now) - start).asElapsed() }
    val spoken = stringResource(if (isOpen) Res.string.expanded else Res.string.collapsed)
    StackRow(
        if (isBeside) Modifier else Modifier.semantics { stateDescription = spoken },
        RowAction.Click(isOpen.takeIf { isBeside }, onToggle),
        position,
        leading = { StackRunIcon(job.state.drawn, label = null) },
        trailing = if (isBeside) {
            null
        } else {
            { StackIcon(if (isOpen) StackIcons.ExpandLess else StackIcons.ExpandMore, contentDescription = null) }
        },
        supporting = { Text(listOfNotNull(job.state.words(host), time).joinToString(" · ")) },
    ) {
        Text(
            job.job.name,
            // Opening the job shows the whole name too.
            maxLines = if (isOpen) Int.MAX_VALUE else 2,
            overflow = TextOverflow.Ellipsis,
            color = if (hasRun) LocalContentColor.current else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Its steps, then why it did not run or how it failed. */
@Composable
internal fun OpenJob(job: CodeRunJob, state: RunState, isWriting: Boolean, actions: RunActions) = Column(
    Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s),
    verticalArrangement = Arrangement.spacedBy(Spacing.s),
) {
    job.job.steps.forEach { step ->
        val status = step.pipelineStatus
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.m), verticalAlignment = Alignment.CenterVertically) {
            StackRunIcon(status.runState, status.text.asString(), size = Sizes.iconSmall)
            Text(step.name, style = MaterialTheme.typography.bodyMedium)
        }
    }
    Note(job)?.let { (icon, text) -> StackNoticeRow(text, icon = icon) }
    if (job.job.hold == CodePipelineJobHold.MANUAL_APPROVAL) Gate(job.job, state, isWriting, actions)
    if (job.job.pipelineStatus == CodePipelineStatus.FAILED) Log(job.job, state.logs[job.job.id])
}

@Composable
private fun Note(job: CodeRunJob): Pair<DrawableResource, String>? = when (job.state) {
    CodePipelineJobDisplayState.WAITING -> {
        val before = job.job.waitsFor.orEmpty()
        StackIcons.HourglassEmpty to if (before.isEmpty()) {
            stringResource(Res.string.code_job_not_started)
        } else {
            stringResource(Res.string.code_job_runs_after, before.joinToString())
        }
    }

    CodePipelineJobDisplayState.MANUAL -> {
        StackIcons.PlayCircle to stringResource(Res.string.code_job_awaits_approval)
    }

    CodePipelineJobDisplayState.QUEUED -> {
        StackIcons.Schedule to stringResource(Res.string.code_job_not_started)
    }

    CodePipelineJobDisplayState.NOT_RUN -> {
        StackIcons.Info to stringResource(Res.string.code_job_did_not_run)
    }

    else -> {
        null
    }
}

/** GitLab lets the app answer. For Azure DevOps an approval is only known from its notification. */
@Composable
private fun Gate(job: CodePipelineJob, state: RunState, isWriting: Boolean, actions: RunActions) {
    if (state.host == CodeHostKind.AZURE_DEV_OPS) {
        StackSectionFooter(stringResource(Res.string.android_code_deploy_azure))
        return
    }
    when (state.gates[job.id]) {
        JobGate.APPROVAL -> DeploymentAnswers(job.name, job, isWriting, actions.onAsk)

        JobGate.START -> StackButton(
            stringResource(Res.string.android_code_job_run),
            { actions.onAsk(RunQuestion.Play(job)) },
            emphasis = ButtonEmphasis.TONAL,
            icon = StackIcons.PlayArrowFilled,
            enabled = !isWriting,
        )

        null -> Unit
    }
}

@Composable
private fun Log(job: CodePipelineJob, log: Part<LogExcerpt>?) {
    val excerpt = log?.value
    when {
        log?.problem != null -> {
            ProblemRow(log.problem)
        }

        excerpt == null -> {
            StackLoading(Modifier.fillMaxWidth().padding(Spacing.l))
        }

        excerpt.text == null -> {
            StackPlaceholderRow(stringResource(Res.string.today_run_detail_no_log))
        }

        else -> {
            val step = job.steps.firstOrNull { it.pipelineStatus == CodePipelineStatus.FAILED }
            Text(
                if (step == null) {
                    stringResource(Res.string.today_run_detail_last_lines)
                } else {
                    stringResource(Res.string.today_run_detail_failing_step, step.name)
                },
                style = MaterialTheme.typography.labelLarge,
            )
            StackCodeBlock(excerpt.text)
        }
    }
}
