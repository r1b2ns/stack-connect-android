package one.zerosixteen.stackconnect.feature.code.runs

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.job
import one.zerosixteen.stackconnect.core.catalog.asElapsed
import one.zerosixteen.stackconnect.core.catalog.runState
import one.zerosixteen.stackconnect.core.catalog.text
import one.zerosixteen.stackconnect.core.catalog.triggerText
import one.zerosixteen.stackconnect.core.designsystem.adaptive.WidthClass
import one.zerosixteen.stackconnect.core.designsystem.adaptive.currentWidthClass
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackNothingSelected
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlaceholderRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackRunLabel
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.CodeDeploymentDecision
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodePipelineJob
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodePipelineStatus
import one.zerosixteen.stackconnect.core.model.CodeRunJobCount
import one.zerosixteen.stackconnect.core.model.CodeRunOverview
import one.zerosixteen.stackconnect.core.model.isLive
import one.zerosixteen.stackconnect.core.model.pipelineStatus
import one.zerosixteen.stackconnect.core.providers.codehosts.displayName
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_code_deploy_not_reviewer
import one.zerosixteen.stackconnect.core.resources.android_code_deploy_to
import one.zerosixteen.stackconnect.core.resources.approve
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.code_job_waiting_for_approval
import one.zerosixteen.stackconnect.core.resources.code_run_failed_jobs
import one.zerosixteen.stackconnect.core.resources.code_run_finished_jobs
import one.zerosixteen.stackconnect.core.resources.code_run_job_count
import one.zerosixteen.stackconnect.core.resources.code_run_stages_not_run
import one.zerosixteen.stackconnect.core.resources.code_stage_title
import one.zerosixteen.stackconnect.core.resources.code_write_cancel_run
import one.zerosixteen.stackconnect.core.resources.code_write_restart_all
import one.zerosixteen.stackconnect.core.resources.code_write_restart_failed
import one.zerosixteen.stackconnect.core.resources.code_write_run_pipeline
import one.zerosixteen.stackconnect.core.resources.copy
import one.zerosixteen.stackconnect.core.resources.open_on_9e23
import one.zerosixteen.stackconnect.core.resources.reject
import one.zerosixteen.stackconnect.core.resources.today_run_detail_branch
import one.zerosixteen.stackconnect.core.resources.today_run_detail_commit
import one.zerosixteen.stackconnect.core.resources.today_run_detail_duration
import one.zerosixteen.stackconnect.core.resources.today_run_detail_jobs
import one.zerosixteen.stackconnect.core.resources.today_run_detail_no_jobs
import one.zerosixteen.stackconnect.core.resources.today_run_detail_started
import one.zerosixteen.stackconnect.core.resources.today_run_detail_triggered_by
import one.zerosixteen.stackconnect.feature.code.common.PartContent
import one.zerosixteen.stackconnect.feature.code.common.ProblemRow
import one.zerosixteen.stackconnect.feature.code.common.ago
import one.zerosixteen.stackconnect.feature.code.common.shortSha
import one.zerosixteen.stackconnect.feature.code.history.summary
import one.zerosixteen.stackconnect.feature.code.list.host
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

@Immutable
internal class RunActions(
    /** `null` in a pane beside the list. */
    val onBack: (() -> Unit)?,
    val onAsk: (RunQuestion) -> Unit,
    val onConfirm: () -> Unit,
    val onDismiss: () -> Unit,
    val onToggleJob: (CodePipelineJob) -> Unit,
    val onCopyBranch: (String) -> Unit,
    val onCopySha: (String) -> Unit,
    val onOpenOnHost: (String) -> Unit,
    val onRefresh: () -> Unit,
    val onRetry: () -> Unit,
    val onUpdateToken: () -> Unit,
)

@Composable
internal fun RunScreen(state: RunState, isWriting: Boolean, actions: RunActions, snackbar: StackSnackbarState) {
    // The open job at the side when there is room; beside the list only on the widest windows.
    val showsJobBeside = currentWidthClass() >= if (actions.onBack == null) WidthClass.EXTRA_LARGE else WidthClass.EXPANDED
    StackScaffold(
        topBar = { scroll ->
            val openLabel = stringResource(Res.string.open_on_9e23, state.host.displayName)
            StackTopAppBar(
                state.run.value?.name ?: stringResource(Res.string.code_write_run_pipeline),
                onBack = actions.onBack,
                actions = listOfNotNull(state.webUrl?.let { StackAction(openLabel, StackIcons.OpenInNew) { actions.onOpenOnHost(it) } }),
                scrollBehavior = scroll,
            )
        },
        snackbar = snackbar,
        fillsWidth = showsJobBeside,
    ) { padding ->
        PartContent(state.run, actions.onRetry, actions.onUpdateToken, padding) { run ->
            val now = rememberNow(run.isLive)
            StackPullToRefresh(state.isRefreshing, actions.onRefresh) {
                Row {
                    LazyColumn(Modifier.weight(1f).fillMaxHeight(), contentPadding = padding.withExtra(bottom = Spacing.xl)) {
                        item(key = "header") { Header(run, state) }
                        state.run.problem?.let { problem ->
                            item(key = "problem") { ProblemRow(problem, Modifier.padding(horizontal = screenMargin()), actions.onRetry) }
                        }
                        item(key = "deployments") { Deployments(state, isWriting, actions.onAsk) }
                        item(key = "actions") { Actions(run, isWriting, actions.onAsk) }
                        item(key = "facts") { Facts(run, state.host, now, actions) }
                        jobs(state, now, isWriting, actions, showsJobBeside)
                    }
                    if (showsJobBeside) JobPane(state, isWriting, actions, padding, Modifier.weight(1f))
                }
            }
        }
    }
    state.question?.let { RunQuestionDialog(state, it, actions.onConfirm, actions.onDismiss) }
}

/** The steps and the log of the open job, beside the jobs. */
@Composable
private fun JobPane(state: RunState, isWriting: Boolean, actions: RunActions, padding: PaddingValues, modifier: Modifier) {
    val job = state.jobs.value
        ?.stages
        ?.flatMap { it.jobs }
        ?.find { it.job.id == state.openJobId }
    if (job == null) {
        // Nothing to choose from while the jobs load or when there are none.
        if (state.jobs.value
                ?.stages
                ?.isEmpty() == false
        ) {
            StackNothingSelected(modifier.padding(padding))
        } else {
            Spacer(modifier)
        }
        return
    }
    Column(modifier.fillMaxHeight().verticalScroll(rememberScrollState()).padding(padding)) {
        StackSectionHeader(job.job.name)
        OpenJob(job, state, isWriting, actions)
    }
}

/** The time, every second while something is running. */
@Composable
private fun rememberNow(isLive: Boolean): Instant {
    val now by produceState(Clock.System.now(), isLive) {
        value = Clock.System.now()
        while (isLive) {
            delay(1.seconds)
            value = Clock.System.now()
        }
    }
    return now
}

private fun elapsed(from: Instant?, to: Instant?, now: Instant): String? = from?.let { ((to ?: now) - it).asElapsed() }

@Composable
private fun Header(run: CodePipelineRun, state: RunState) = Column(
    Modifier.padding(horizontal = screenMargin(), vertical = Spacing.m),
    verticalArrangement = Arrangement.spacedBy(Spacing.s),
) {
    val variant = MaterialTheme.colorScheme.onSurfaceVariant
    Text(state.path, style = MaterialTheme.typography.bodySmall, color = variant)
    Text(run.label(), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
    val status = run.pipelineStatus
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s), itemVerticalAlignment = Alignment.CenterVertically) {
        StackRunLabel(status.runState, status.text.asString())
        state.jobs.value?.let { Text(it.summary(), style = MaterialTheme.typography.bodySmall, color = variant) }
    }
    run.title?.takeIf { it != run.name }?.let {
        Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
    }
}

/** "Failed jobs: 2 of 7 · Deploy not run". */
@Composable
private fun CodeRunOverview.summary(): String {
    val count = when (val count = jobCount) {
        is CodeRunJobCount.Failed -> stringResource(Res.string.code_run_failed_jobs, count.failed, count.total)
        is CodeRunJobCount.Finished -> stringResource(Res.string.code_run_finished_jobs, count.finished, count.total)
        is CodeRunJobCount.Total -> pluralStringResource(Res.plurals.code_run_job_count, count.total, count.total)
        null -> null
    }
    val notRun = notRunStages.takeIf { it.isNotEmpty() }?.let { stringResource(Res.string.code_run_stages_not_run, it.joinToString()) }
    return listOfNotNull(count, notRun).joinToString(" · ")
}

/** GitHub names what a run waits for. The jobs of GitLab say it themselves. */
@Composable
private fun Deployments(state: RunState, isWriting: Boolean, onAsk: (RunQuestion) -> Unit) {
    if (state.deployments.isEmpty()) return
    val mine = state.deployments.filter { it.viewerCanApprove }
    val environments = state.deployments.joinToString { it.environmentName }
    StackMessageCard(
        stringResource(if (mine.isEmpty()) Res.string.android_code_deploy_not_reviewer else Res.string.code_job_waiting_for_approval),
        Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s),
        title = stringResource(Res.string.android_code_deploy_to, environments),
        tone = StatusTone.WARNING,
        icon = StackIcons.PlayCircle,
        actions = if (mine.isEmpty()) {
            null
        } else {
            { DeploymentAnswers(mine.joinToString { it.environmentName }, null, isWriting, onAsk) }
        },
    )
}

@Composable
internal fun DeploymentAnswers(environment: String, job: CodePipelineJob?, isWriting: Boolean, onAsk: (RunQuestion) -> Unit) = FlowRow(
    horizontalArrangement = Arrangement.spacedBy(Spacing.s),
) {
    StackButton(
        stringResource(Res.string.approve),
        { onAsk(RunQuestion.Decide(CodeDeploymentDecision.APPROVED, environment, job)) },
        enabled = !isWriting,
    )
    StackButton(
        stringResource(Res.string.reject),
        { onAsk(RunQuestion.Decide(CodeDeploymentDecision.REJECTED, environment, job)) },
        emphasis = ButtonEmphasis.OUTLINED,
        enabled = !isWriting,
        isDestructive = true,
    )
}

@Composable
private fun Actions(run: CodePipelineRun, isWriting: Boolean, onAsk: (RunQuestion) -> Unit) = FlowRow(
    Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s),
    horizontalArrangement = Arrangement.spacedBy(Spacing.s),
) {
    if (run.isLive) {
        StackButton(
            stringResource(Res.string.code_write_cancel_run),
            { onAsk(RunQuestion.Cancel) },
            emphasis = ButtonEmphasis.OUTLINED,
            enabled = !isWriting,
            isDestructive = true,
        )
        return@FlowRow
    }
    if (run.pipelineStatus == CodePipelineStatus.FAILED) {
        StackButton(stringResource(Res.string.code_write_restart_failed), { onAsk(RunQuestion.RestartFailed) }, enabled = !isWriting)
    }
    StackButton(
        stringResource(Res.string.code_write_restart_all),
        { onAsk(RunQuestion.RestartAll) },
        emphasis = ButtonEmphasis.TONAL,
        enabled = !isWriting,
    )
}

@Composable
private fun Facts(run: CodePipelineRun, host: CodeHostKind, now: Instant, actions: RunActions) {
    val copy: @Composable () -> Unit = { StackIcon(StackIcons.ContentCopy, stringResource(Res.string.copy)) }
    val rows = listOfNotNull(
        run.branch?.let { Triple(Res.string.today_run_detail_branch, it) { actions.onCopyBranch(it) } },
        run.commitSha?.let { Triple(Res.string.today_run_detail_commit, it.shortSha) { actions.onCopySha(it) } },
        run.triggerText(host)?.asString()?.let { Triple(Res.string.today_run_detail_triggered_by, it, null) },
        elapsed(run.startedAt, run.finishedAt, now)?.let { Triple(Res.string.today_run_detail_duration, it, null) },
        run.startedAt?.ago(now)?.let { Triple(Res.string.today_run_detail_started, it, null) },
    )
    Column(Modifier.padding(vertical = Spacing.s)) {
        rows.forEachIndexed { index, (label, value, onCopy) ->
            StackListRow(
                value,
                overline = stringResource(label),
                trailing = copy.takeIf { onCopy != null },
                onClick = onCopy,
                position = RowPosition(index, rows.size),
            )
        }
    }
}

private fun LazyListScope.jobs(state: RunState, now: Instant, isWriting: Boolean, actions: RunActions, isJobBeside: Boolean) {
    val overview = state.jobs.value
    val margin = @Composable { Modifier.padding(horizontal = screenMargin()) }
    if (overview == null || overview.stages.isEmpty()) {
        item(key = "jobs title") { StackSectionHeader(stringResource(Res.string.today_run_detail_jobs)) }
    }
    state.jobs.problem?.let { problem -> item(key = "jobs problem") { ProblemRow(problem, margin(), actions.onRetry) } }
    if (overview == null) {
        if (state.jobs.isLoading) item(key = "jobs loading") { StackLoading(Modifier.fillMaxWidth().padding(Spacing.l)) }
        return
    }
    if (overview.stages.isEmpty()) {
        item(key = "no jobs") { StackPlaceholderRow(stringResource(Res.string.today_run_detail_no_jobs)) }
    }
    overview.stages.forEachIndexed { index, stage ->
        item(key = "stage $index") {
            val name = stage.name
            StackSectionHeader(
                if (name == null) stringResource(Res.string.today_run_detail_jobs) else stringResource(Res.string.code_stage_title, name),
                action = if (name == null) null else ({ StackRunLabel(stage.state.drawn, stage.state.words(state.host, isStage = true)) }),
            )
        }
        stackGroup(stage.jobs, key = { "job ${it.job.id}" }) { job, position ->
            Column {
                val isOpen = state.openJobId == job.job.id
                JobRow(job, state.host, isOpen, now, position, isJobBeside) { actions.onToggleJob(job.job) }
                AnimatedVisibility(isOpen && !isJobBeside) { OpenJob(job, state, isWriting, actions) }
            }
        }
    }
}
