package one.zerosixteen.stackconnect.feature.code.runs

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.map
import one.zerosixteen.stackconnect.core.model.CodeDeploymentApprovalOutcome
import one.zerosixteen.stackconnect.core.model.CodeDeploymentApprovalRequest
import one.zerosixteen.stackconnect.core.model.CodeDeploymentDecision
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodePendingDeployment
import one.zerosixteen.stackconnect.core.model.CodePipelineJob
import one.zerosixteen.stackconnect.core.model.CodePipelineJobDisplayState
import one.zerosixteen.stackconnect.core.model.CodePipelineJobHold
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodePipelineStatus
import one.zerosixteen.stackconnect.core.model.CodeRef
import one.zerosixteen.stackconnect.core.model.CodeRefKind
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeRunOverview
import one.zerosixteen.stackconnect.core.model.isLive
import one.zerosixteen.stackconnect.core.model.pipelineStatus
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostConnection
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostErrors.Operation
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostRules
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostWrite
import one.zerosixteen.stackconnect.core.providers.codehosts.displayName
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_code_deploy_rejected
import one.zerosixteen.stackconnect.core.resources.android_code_job_started
import one.zerosixteen.stackconnect.core.resources.android_code_run_gone
import one.zerosixteen.stackconnect.core.resources.code_write_toast_cancelling
import one.zerosixteen.stackconnect.core.resources.code_write_toast_queued
import one.zerosixteen.stackconnect.core.resources.code_write_toast_restarting
import one.zerosixteen.stackconnect.core.resources.code_write_toast_restarting_failed
import one.zerosixteen.stackconnect.core.resources.deployment_approved
import one.zerosixteen.stackconnect.core.resources.the_deployment_was_approved_but_its_job
import one.zerosixteen.stackconnect.core.resources.this_deployment_is_waiting_for_someone
import one.zerosixteen.stackconnect.core.resources.this_deployment_was_already_reviewed_or
import one.zerosixteen.stackconnect.core.sync.code.RunJobsListener
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.Part
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.RepositoryViewModel
import one.zerosixteen.stackconnect.feature.code.common.outcome
import one.zerosixteen.stackconnect.feature.code.common.toProblem
import one.zerosixteen.stackconnect.feature.code.pulls.review
import org.jetbrains.compose.resources.StringResource
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/** What the user is asked before it is done. */
sealed interface RunQuestion {
    data object RestartFailed : RunQuestion

    data object RestartAll : RunQuestion

    data object Cancel : RunQuestion

    /** @param job the one it holds, on GitLab. */
    data class Decide(val decision: CodeDeploymentDecision, val environment: String, val job: CodePipelineJob? = null) : RunQuestion

    data class Play(val job: CodePipelineJob) : RunQuestion
}

/** What a job of GitLab that somebody has to let go waits for. */
enum class JobGate { APPROVAL, START }

@Immutable
data class RunState(
    val host: CodeHostKind,
    val path: String,
    val runId: String,
    val run: Part<CodePipelineRun> = Part(),
    val jobs: Part<CodeRunOverview> = Part(),
    val openJobId: String? = null,
    /** The last lines of the jobs that failed, by job. A `null` text: there is no log. */
    val logs: Map<String, Part<LogExcerpt>> = emptyMap(),
    /** GitHub: what the run waits for. */
    val deployments: List<CodePendingDeployment> = emptyList(),
    val gates: Map<String, JobGate> = emptyMap(),
    val question: RunQuestion? = null,
    val isRefreshing: Boolean = false,
    val repositoryUrl: String? = null,
) {
    val webUrl: String? get() = run.value?.webUrl ?: repositoryUrl
}

@Immutable
data class LogExcerpt(val text: String?)

/** One run with its jobs. A live one is read again every 30 seconds, only while its screen shows. */
class RunViewModel(
    target: RepositoryRef,
    runId: String,
    jobId: String?,
    hosts: CodeHosts,
    private val store: RunStore,
    private val rules: CodeHostRules,
    tracker: AnalyticsTracker,
    /** What follows runs outside of the app hears of the jobs. */
    private val listener: RunJobsListener? = null,
) : RepositoryViewModel(hosts, tracker, AnalyticsScreen.PIPELINE_RUN_DETAIL, target) {
    private val current = MutableStateFlow(
        RunState(host, target.path, runId, Part(store.runs.value[RunKey(target, runId)]), openJobId = jobId),
    )
    val state: StateFlow<RunState> = current.asStateFlow()

    /** The first job to show was chosen: from then on it is the user who opens and closes them. */
    private var isJobChosen = jobId != null
    private var readAt: TimeMark? = null
    private var gateReading: Job? = null

    init {
        viewModelScope.launch { load() }
        viewModelScope.launch {
            val url = hosts.repository(target).getOrNull()?.webUrl
            current.update { it.copy(repositoryUrl = url) }
        }
    }

    /** @param isSilent a run read again by itself: what is on screen stays when it fails. */
    private suspend fun load(isSilent: Boolean = false) {
        val id = current.value.runId
        if (!isSilent) current.update { it.copy(run = it.run.loading(), jobs = it.jobs.loading()) }
        val run = ask { pipelines.run(it, id) }
        readAt = TimeSource.Monotonic.markNow()
        val found = run.getOrNull()
        if (current.value.runId != id) return
        if (found == null) {
            if (!isSilent) current.update { it.failed(run.errorOrNull()) }
            return
        }
        store.changed(target, found)
        current.update { it.copy(run = Part(found, isLoading = false)) }
        readJobs(found, isSilent)
    }

    private fun RunState.failed(error: AppError?): RunState {
        val problem = error?.toProblem(host)
            ?: AppError.NotFound().toProblem(host).copy(text = UiText.of(Res.string.android_code_run_gone, host.displayName))
        return copy(run = run.copy(isLoading = false, problem = problem), jobs = jobs.copy(isLoading = false))
    }

    private suspend fun readJobs(run: CodePipelineRun, isSilent: Boolean) = coroutineScope {
        launch {
            val overview = ask { repository ->
                pipelines.jobs(repository, run).also { read ->
                    read.getOrNull()?.let { listener?.onJobsRead(target.accountId, repository, run, it) }
                }
            }.map { rules.runOverview(run, it) }
            if (current.value.runId != run.id || (isSilent && overview is Outcome.Failure)) return@launch
            current.update { it.copy(jobs = it.jobs.with(overview, host)) }
            overview.getOrNull()?.let { openFirst(it) }
        }
        if (host == CodeHostKind.GITHUB) {
            launch {
                val deployments = if (run.isLive) ask { deployments.pending(it, run.id) }.getOrNull() else emptyList()
                if (deployments != null && current.value.runId == run.id) current.update { it.copy(deployments = deployments) }
            }
        }
    }

    /** The first job that failed; before it, one whose failure matters. */
    private fun openFirst(overview: CodeRunOverview) {
        val jobs = overview.stages.flatMap { it.jobs }
        if (!isJobChosen) {
            val failed = jobs.filter {
                it.state == CodePipelineJobDisplayState.FAILED || it.job.pipelineStatus == CodePipelineStatus.FAILED
            }
            val first = failed.firstOrNull { !it.job.allowsFailure } ?: failed.firstOrNull() ?: return
            isJobChosen = true
            current.update { it.copy(openJobId = first.job.id) }
        }
        jobs.firstOrNull { it.job.id == current.value.openJobId }?.let { look(it.job) }
    }

    fun toggleJob(job: CodePipelineJob) {
        tap(AnalyticsButton.PIPELINE_JOB)
        isJobChosen = true
        val opens = current.value.openJobId != job.id
        current.update { it.copy(openJobId = job.id.takeIf { opens }) }
        if (opens) look(job)
    }

    /** What an open job needs beside itself: its last lines, or what it waits for. */
    private fun look(job: CodePipelineJob) {
        if (job.pipelineStatus == CodePipelineStatus.FAILED) readLog(job)
        if (host == CodeHostKind.GITLAB && job.hold == CodePipelineJobHold.MANUAL_APPROVAL) readGate(job)
    }

    private fun readLog(job: CodePipelineJob) {
        val known = current.value.logs[job.id]
        if (known != null && known.problem == null) return
        current.update { it.copy(logs = it.logs + (job.id to Part())) }
        viewModelScope.launch {
            val log = ask { pipelines.failingLog(it, job) }.map { LogExcerpt(it?.trim()?.ifEmpty { null }) }
            current.update { it.copy(logs = it.logs + (job.id to Part<LogExcerpt>().with(log, host))) }
        }
    }

    private fun readGate(job: CodePipelineJob) {
        gateReading?.cancel()
        gateReading = viewModelScope.launch {
            val blocked = ask { deployments.blockedDeployment(it, job.runId, job.id) }
            if (blocked !is Outcome.Success) return@launch
            val status = blocked.value?.let { id -> ask { deployments.approvalStatus(it, id) }.getOrNull() }
            val gate = if (status?.awaitsApproval == true) JobGate.APPROVAL else JobGate.START
            current.update { it.copy(gates = it.gates + (job.id to gate)) }
        }
    }

    /** An answer that is still on its way would open it again. */
    private fun closeGate(job: CodePipelineJob) {
        gateReading?.cancel()
        current.update { it.copy(gates = it.gates - job.id) }
    }

    /** Reads a live run again while this is running: the screen runs it only while it shows. */
    suspend fun follow() = current.map { it.run.value?.isLive == true }.distinctUntilChanged().collectLatest { isLive ->
        while (isLive) {
            // Back on the screen after a while, it is late already.
            delay((PERIOD - (readAt?.elapsedNow() ?: Duration.ZERO)).coerceAtLeast(Duration.ZERO))
            // Apart: the end of the run ends this loop, not the reading of its last jobs.
            viewModelScope.launch { load(isSilent = true) }.join()
        }
    }

    fun refresh() {
        if (current.value.isRefreshing) return
        current.update { it.copy(isRefreshing = true, logs = emptyMap()) }
        viewModelScope.launch {
            load()
            val problem = current.value.run.problem ?: current.value.jobs.problem
            current.update { it.copy(isRefreshing = false) }
            track(AnalyticsAction.REFRESH, problem.outcome())
        }
    }

    fun retry() {
        tap(AnalyticsButton.TRY_AGAIN)
        viewModelScope.launch { load() }
    }

    /** Asks first; without the permission it says so instead. */
    fun ask(question: RunQuestion) {
        question.button?.let { tap(it) }
        val write = if (question is RunQuestion.Decide ||
            question is RunQuestion.Play
        ) {
            CodeHostWrite.DEPLOYMENTS
        } else {
            CodeHostWrite.PIPELINES
        }
        ifAllowed(write) { current.update { it.copy(question = question) } }
    }

    fun dismiss() = current.update { it.copy(question = null) }

    fun confirm() {
        val question = current.value.question ?: return
        val run = current.value.run.value ?: return
        dismiss()
        when (question) {
            RunQuestion.RestartFailed -> restartFailed(run)

            RunQuestion.RestartAll -> restartAll(run)

            RunQuestion.Cancel -> cancel(run)

            is RunQuestion.Decide -> if (question.job ==
                null
            ) {
                review(run, question.decision)
            } else {
                decide(run, question.job, question.decision)
            }

            is RunQuestion.Play -> play(question.job)
        }
    }

    private val kind = mapOf(AnalyticsParameterKey.KIND to host.raw.analytics)

    private suspend fun CodeHostConnection.reread(repository: CodeRepository, id: String) = pipelines.run(repository, id).getOrNull()

    private fun restartFailed(run: CodePipelineRun) = write(
        CodeHostWrite.PIPELINES,
        AnalyticsAction.RESTART_FAILED_JOBS,
        Operation.CHANGE_RUN,
        kind,
        recover = { ask { Outcome.Success(reread(it, run.id)?.isLive) }.getOrNull()?.takeIf { it }?.let { Outcome.Success(Unit) } },
        change = { pipelines.rerunFailedJobs(it, run) },
    ) {
        tell(UiText.of(Res.string.code_write_toast_restarting_failed, run.labelText))
        reload { it.isLive }
    }

    /** GitHub runs the same one again; the others start a new one, and the screen goes on with it. */
    private fun restartAll(run: CodePipelineRun) {
        val since = Clock.System.now()
        val known = store.idsOf(target)
        write<CodePipelineRun?>(
            CodeHostWrite.PIPELINES,
            AnalyticsAction.RESTART_ALL_JOBS,
            Operation.CHANGE_RUN,
            kind,
            recover = { restarted(run, known, since) },
            change = { pipelines.rerun(it, run) },
        ) { new ->
            if (new == null) {
                tell(UiText.of(Res.string.code_write_toast_restarting, run.labelText))
                reload { it.isLive }
            } else {
                tell(UiText.of(Res.string.code_write_toast_queued, new.labelText))
                goTo(new)
            }
        }
    }

    private suspend fun restarted(run: CodePipelineRun, known: Set<String>, since: Instant): Outcome<CodePipelineRun?>? {
        if (host == CodeHostKind.GITHUB) {
            val isLive = ask { Outcome.Success(reread(it, run.id)?.isLive) }.getOrNull() == true
            return if (isLive) Outcome.Success(null) else null
        }
        val reference = run.branch?.let { CodeRef(it, CodeRefKind.BRANCH) }
        return ask { Outcome.Success(startedRun(it, reference, run.workflowId, known, since)) }.getOrNull()?.let { Outcome.Success(it) }
    }

    private suspend fun goTo(run: CodePipelineRun) {
        isJobChosen = false
        store.changed(target, run)
        current.update { RunState(host, target.path, run.id, Part(run), repositoryUrl = it.repositoryUrl) }
        load()
    }

    private fun cancel(run: CodePipelineRun) = write(
        CodeHostWrite.PIPELINES,
        AnalyticsAction.CANCEL_RUN,
        Operation.CHANGE_RUN,
        kind,
        recover = { ask { Outcome.Success(reread(it, run.id)?.isLive) }.getOrNull()?.takeIf { !it }?.let { Outcome.Success(Unit) } },
        change = { pipelines.cancel(it, run) },
    ) {
        tell(UiText.of(Res.string.code_write_toast_cancelling, run.labelText))
        reload { !it.isLive }
    }

    private fun review(run: CodePipelineRun, decision: CodeDeploymentDecision) {
        val ids = current.value.deployments
            .filter { it.viewerCanApprove }
            .map { it.environmentId }
        write(
            CodeHostWrite.DEPLOYMENTS,
            AnalyticsAction.REVIEW_DEPLOYMENT,
            Operation.APPROVE,
            kind,
            recover = {
                val waiting = ask { deployments.pending(it, run.id) }.getOrNull()
                if (waiting != null && waiting.none { it.environmentId in ids }) Outcome.Success(Unit) else null
            },
            change = { deployments.review(it, run.id, ids, decision, "") },
        ) {
            current.update { it.copy(deployments = emptyList()) }
            tell(decision.done)
            reload { true }
        }
    }

    private fun decide(run: CodePipelineRun, job: CodePipelineJob, decision: CodeDeploymentDecision) = write(
        CodeHostWrite.DEPLOYMENTS,
        AnalyticsAction.REVIEW_DEPLOYMENT,
        Operation.APPROVE,
        kind,
        // Asked again it changes nothing: the host answers that it was decided.
        recover = null,
        change = { deployments.decide(it, CodeDeploymentApprovalRequest(decision, jobId = job.id, runId = run.id)) },
    ) { outcome ->
        when (outcome) {
            CodeDeploymentApprovalOutcome.DECIDED -> tell(decision.done)
            CodeDeploymentApprovalOutcome.ALREADY_DECIDED -> tell(Res.string.this_deployment_was_already_reviewed_or)
            CodeDeploymentApprovalOutcome.MANUAL_JOB_ONLY -> tell(Res.string.this_deployment_is_waiting_for_someone)
            CodeDeploymentApprovalOutcome.APPROVED_JOB_NOT_STARTED -> tell(Res.string.the_deployment_was_approved_but_its_job)
        }
        closeGate(job)
        reload { true }
    }

    private fun play(job: CodePipelineJob) = write(
        CodeHostWrite.DEPLOYMENTS,
        AnalyticsAction.REVIEW_DEPLOYMENT,
        Operation.CHANGE_RUN,
        kind,
        change = { deployments.playJob(it, job.id) },
    ) {
        tell(UiText.of(Res.string.android_code_job_started, job.name))
        closeGate(job)
        reload { true }
    }

    private val CodeDeploymentDecision.done: StringResource
        get() = if (this == CodeDeploymentDecision.APPROVED) Res.string.deployment_approved else Res.string.android_code_deploy_rejected

    /** A host may need a moment until the run shows what was asked of it. */
    private suspend fun reload(isThere: (CodePipelineRun) -> Boolean) {
        current.update { it.copy(logs = emptyMap()) }
        repeat(TRIES) { attempt ->
            if (attempt > 0) delay(PAUSE)
            load(isSilent = true)
            if (current.value.run.value
                    ?.let(isThere) == true
            ) {
                return
            }
        }
    }

    private companion object {
        val PERIOD = 30.seconds
        val PAUSE = 2.seconds
        const val TRIES = 3
    }
}

internal val RunQuestion.button: AnalyticsButton?
    get() = when (this) {
        RunQuestion.RestartFailed -> AnalyticsButton.RESTART_FAILED_JOBS
        RunQuestion.RestartAll -> AnalyticsButton.RESTART_ALL_JOBS
        RunQuestion.Cancel -> AnalyticsButton.CANCEL_RUN
        is RunQuestion.Decide, is RunQuestion.Play -> null
    }
