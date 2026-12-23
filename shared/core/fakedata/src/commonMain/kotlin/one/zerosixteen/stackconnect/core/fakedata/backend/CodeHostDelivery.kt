package one.zerosixteen.stackconnect.core.fakedata.backend

import io.github.r1b2ns.stackcore.CodeCommitStatus
import io.github.r1b2ns.stackcore.CodeDeploymentApprovalOutcome
import io.github.r1b2ns.stackcore.CodeDeploymentApprovalRequest
import io.github.r1b2ns.stackcore.CodeDeploymentApprovalStatus
import io.github.r1b2ns.stackcore.CodeDeploymentDecision
import io.github.r1b2ns.stackcore.CodeHostCapability
import io.github.r1b2ns.stackcore.CodeHostDeployments
import io.github.r1b2ns.stackcore.CodeHostException
import io.github.r1b2ns.stackcore.CodeHostKind
import io.github.r1b2ns.stackcore.CodeHostPipelines
import io.github.r1b2ns.stackcore.CodeHostReleases
import io.github.r1b2ns.stackcore.CodeHostRepository
import io.github.r1b2ns.stackcore.CodePendingDeployment
import io.github.r1b2ns.stackcore.CodePipelineJob
import io.github.r1b2ns.stackcore.CodePipelineJobHold
import io.github.r1b2ns.stackcore.CodePipelineRun
import io.github.r1b2ns.stackcore.CodePipelineRunPage
import io.github.r1b2ns.stackcore.CodePipelineStatus
import io.github.r1b2ns.stackcore.CodePipelineTrigger
import io.github.r1b2ns.stackcore.CodePullRequestState
import io.github.r1b2ns.stackcore.CodeRef
import io.github.r1b2ns.stackcore.CodeRelease
import io.github.r1b2ns.stackcore.CodeReleaseDraft
import io.github.r1b2ns.stackcore.CodeReleaseNotesRequest
import io.github.r1b2ns.stackcore.CodeReleasePage
import io.github.r1b2ns.stackcore.CodeRunFilter
import io.github.r1b2ns.stackcore.CodeRunStatusFilter
import io.github.r1b2ns.stackcore.CodeWorkflow
import io.github.r1b2ns.stackcore.CodeWorkflowInputValue
import io.github.r1b2ns.stackcore.NoHandle

internal class FakeCodePipelines(private val store: FakeStore<CodeHostState>, private val access: FakeTokenAccess) : CodeHostPipelines(NoHandle) {
    private fun <T> onRuns(repository: CodeHostRepository, block: CodeRepositoryState.(List<CodePipelineRun>) -> T): T =
        store.reading(access) { repository(repository).run { block(runsAt(store.now).sortedByDescending { it.startedAtMs }) } }

    override suspend fun latestRun(repository: CodeHostRepository, reference: CodeRef?): CodePipelineRun? = onRuns(repository) { runs ->
        val branch = reference?.name ?: defaultBranch
        runs.firstOrNull { it.branch == branch }
    }

    override suspend fun runs(repository: CodeHostRepository, filter: CodeRunFilter, cursor: String?): CodePipelineRunPage = onRuns(repository) { runs ->
        val found = runs.filter { run ->
            (filter.reference == null || run.branch == filter.reference?.name) &&
                (filter.commitSha == null || run.commitSha == filter.commitSha) &&
                (filter.requestedBy == null || run.author in listOf(filter.requestedBy?.login, filter.requestedBy?.displayName)) &&
                when (filter.status) {
                    null -> true
                    CodeRunStatusFilter.FAILED -> run.status == CodePipelineStatus.FAILED
                    CodeRunStatusFilter.IN_PROGRESS -> !run.status.isOver
                }
        }
        val (items, next) = found.page(CODE_PAGE, cursor)
        CodePipelineRunPage(items, next)
    }

    override suspend fun recentRuns(repository: CodeHostRepository, sinceMs: Long): List<CodePipelineRun> =
        onRuns(repository) { runs -> runs.filter { (it.startedAtMs ?: 0) >= sinceMs } }

    override suspend fun run(repository: CodeHostRepository, runId: String): CodePipelineRun? =
        onRuns(repository) { runs -> runs.firstOrNull { it.id == runId } ?: pullRequests.flatMap { it.runs }.firstOrNull { it.id == runId } }

    override suspend fun jobs(repository: CodeHostRepository, run: CodePipelineRun): List<CodePipelineJob> = onRuns(repository) { jobs[run.id].orEmpty() }

    override suspend fun failingLog(repository: CodeHostRepository, job: CodePipelineJob): String? = onRuns(repository) { logs[job.id] }

    override suspend fun commitStatuses(repository: CodeHostRepository, commitShas: List<String>, reference: CodeRef?): List<CodeCommitStatus> =
        onRuns(repository) { runs ->
            val known = runs.filter { it.commitSha in commitShas }.distinctBy { it.commitSha }.map { CodeCommitStatus(it.commitSha.orEmpty(), it.status) }
            // The older commits passed, all but one.
            val older = commitShas.filterNot { sha -> known.any { it.commitSha == sha } }.mapIndexed { index, sha ->
                CodeCommitStatus(sha, if (index == 3) CodePipelineStatus.FAILED else CodePipelineStatus.SUCCEEDED)
            }
            known + older
        }

    private fun <T> onRun(repository: CodeHostRepository, run: CodePipelineRun, isOver: Boolean, block: CodeRepositoryState.(Int) -> T): T =
        store.writing(access) {
            val state = repository(repository)
            val index = state.runsAt(store.now).indexOfFirst { it.id == run.id }
            if (index < 0) throw CodeHostException.NotFound()
            if (state.runs[index].status.isOver != isOver) throw CodeHostException.Rejected("The run is not in the right state.")
            state.block(index)
        }

    override suspend fun rerunFailedJobs(repository: CodeHostRepository, run: CodePipelineRun) = onRun(repository, run, isOver = true) { index ->
        restart(index) { it.status == CodePipelineStatus.FAILED || it.status == CodePipelineStatus.CANCELLED }
    }

    override suspend fun rerun(repository: CodeHostRepository, run: CodePipelineRun): CodePipelineRun? = onRun(repository, run, isOver = true) { index ->
        if (record.host == CodeHostKind.GIT_HUB) {
            restart(index) { true }
            null
        } else {
            val number = store.use { nextNumber() }
            start(runs[index].copy(id = "$number", runNumber = "$number"), jobs[run.id].orEmpty())
        }
    }

    private fun CodeRepositoryState.restart(index: Int, isAgain: (CodePipelineJob) -> Boolean) {
        val run = runs[index]
        runs[index] = run.running()
        started += run.id
        jobs[run.id] = jobs[run.id].orEmpty().map { if (isAgain(it)) it.running() else it }
    }

    private fun CodeRepositoryState.start(run: CodePipelineRun, like: List<CodePipelineJob>): CodePipelineRun {
        val live = run.running()
        runs.add(0, live)
        started += live.id
        jobs[live.id] = like.map { it.copy(id = "${it.name}-${live.id}", runId = live.id).running() }
        return live
    }

    private fun CodePipelineRun.running() =
        copy(status = CodePipelineStatus.RUNNING, rawStatus = "in_progress", startedAtMs = store.nowMs, finishedAtMs = null)

    private fun CodePipelineJob.running() = copy(
        status = CodePipelineStatus.RUNNING,
        rawStatus = "in_progress",
        startedAtMs = store.nowMs,
        finishedAtMs = null,
        hold = null,
        steps = steps.map { it.copy(status = CodePipelineStatus.QUEUED) },
    )

    override suspend fun cancel(repository: CodeHostRepository, run: CodePipelineRun) = onRun(repository, run, isOver = false) { index ->
        runs[index] = runs[index].copy(status = CodePipelineStatus.CANCELLED, rawStatus = "cancelled", finishedAtMs = store.nowMs)
        jobs[run.id] = jobs[run.id].orEmpty().map { it.ended(CodePipelineStatus.CANCELLED, store.nowMs) }
        pending -= run.id
    }

    override suspend fun workflows(repository: CodeHostRepository, reference: CodeRef): List<CodeWorkflow> =
        store.reading(access) { repository(repository).workflows.toList() }

    override suspend fun dispatch(
        repository: CodeHostRepository,
        workflow: CodeWorkflow,
        reference: CodeRef,
        inputs: List<CodeWorkflowInputValue>,
    ): CodePipelineRun? = store.writing(access) {
        val state = repository(repository)
        val given = inputs.filter { it.value.isNotBlank() }.map { it.name }
        val missing = workflow.inputs.firstOrNull { it.isRequired && it.defaultValue == null && it.name !in given }
        if (missing != null) throw CodeHostException.Rejected("Required input '${missing.name}' not provided")
        val number = nextNumber()
        val run = CodePipelineRun(
            id = "$number",
            name = workflow.name,
            branch = reference.name,
            commitSha = state.commitsOf(reference).firstOrNull()?.sha,
            status = CodePipelineStatus.RUNNING,
            rawStatus = "in_progress",
            startedAtMs = store.nowMs,
            finishedAtMs = null,
            webUrl = "${repository.webUrl}/actions/runs/$number",
            workflowId = workflow.id,
            title = workflow.name,
            author = user.login,
            runNumber = "$number",
            trigger = CodePipelineTrigger.MANUAL,
            pullRequestNumber = null,
            workflowPath = workflow.path,
        )
        state.start(
            run,
            state.jobs.values
                .firstOrNull()
                .orEmpty()
                .take(1),
        )
    }

    override fun close() = Unit
}

internal class FakeCodeDeployments(private val store: FakeStore<CodeHostState>, private val access: FakeTokenAccess) : CodeHostDeployments(NoHandle) {
    override suspend fun pending(repository: CodeHostRepository, runId: String): List<CodePendingDeployment> = store.reading(access) {
        require(CodeHostCapability.DEPLOYMENT_REVIEWS, CodeHostKind.GIT_HUB)
        repository(repository).pending[runId].orEmpty()
    }

    override suspend fun review(
        repository: CodeHostRepository,
        runId: String,
        environmentIds: List<Long>,
        decision: CodeDeploymentDecision,
        comment: String,
    ) = store.writing(access) {
        require(CodeHostCapability.DEPLOYMENT_REVIEWS, CodeHostKind.GIT_HUB)
        val state = repository(repository)
        val waiting = state.pending[runId].orEmpty()
        if (waiting.none { it.environmentId in environmentIds }) throw CodeHostException.Rejected("There are no pending deployments.")
        state.pending[runId] = waiting.filterNot { it.environmentId in environmentIds }
        if (decision == CodeDeploymentDecision.REJECTED) {
            val index = state.runs.indexOfFirst { it.id == runId }
            if (index >= 0) state.runs[index] = state.runs[index].copy(status = CodePipelineStatus.FAILED, rawStatus = "failure", finishedAtMs = store.nowMs)
            state.jobs[runId] = state.jobs[runId].orEmpty().map { it.ended(CodePipelineStatus.FAILED, store.nowMs) }
        }
    }

    // GitLab. The id of a deployment is the one of its job.

    private fun <T> onGitLab(repository: CodeHostRepository, isChange: Boolean, block: CodeRepositoryState.() -> T): T {
        val answer: CodeHostState.() -> T = {
            require(CodeHostCapability.DEPLOYMENT_APPROVALS, CodeHostKind.GIT_LAB)
            repository(repository).block()
        }
        return if (isChange) store.writing(access, answer) else store.reading(access, answer)
    }

    override suspend fun approvalStatus(repository: CodeHostRepository, deploymentId: String): CodeDeploymentApprovalStatus =
        onGitLab(repository, isChange = false) {
            val missing = missingApprovals[deploymentId] ?: 0u
            val isBlocked = missing > 0u || job(deploymentId)?.hold == CodePipelineJobHold.MANUAL_APPROVAL
            CodeDeploymentApprovalStatus(if (isBlocked) "blocked" else "running", missing, isBlocked, missing > 0u)
        }

    override suspend fun blockedDeployment(repository: CodeHostRepository, runId: String?, jobId: String?): String? =
        onGitLab(repository, isChange = false) {
            missingApprovals.keys.firstOrNull { id -> id == jobId || (jobId == null && jobs[runId].orEmpty().any { it.id == id }) }
        }

    override suspend fun decide(repository: CodeHostRepository, request: CodeDeploymentApprovalRequest): CodeDeploymentApprovalOutcome =
        onGitLab(repository, isChange = true) {
            val id = request.deploymentId ?: request.jobId ?: throw CodeHostException.InvalidArgument("Nothing names the deployment")
            when {
                id !in missingApprovals -> {
                    val isManual = job(id)?.hold == CodePipelineJobHold.MANUAL_APPROVAL
                    if (isManual) CodeDeploymentApprovalOutcome.MANUAL_JOB_ONLY else CodeDeploymentApprovalOutcome.ALREADY_DECIDED
                }

                request.decision == CodeDeploymentDecision.REJECTED -> {
                    missingApprovals -= id
                    changeJob(id) { it.ended(CodePipelineStatus.FAILED, store.nowMs).copy(hold = null) }
                    CodeDeploymentApprovalOutcome.DECIDED
                }

                else -> {
                    missingApprovals -= id
                    if (request.jobId != null) play(id)
                    CodeDeploymentApprovalOutcome.DECIDED
                }
            }
        }

    override suspend fun playJob(repository: CodeHostRepository, jobId: String) = onGitLab(repository, isChange = true) {
        if (job(jobId)?.hold != CodePipelineJobHold.MANUAL_APPROVAL) throw CodeHostException.Rejected("Unplayable Job")
        if (jobId in missingApprovals) throw CodeHostException.Rejected("The deployment is waiting for approvals.")
        play(jobId)
    }

    private fun CodeRepositoryState.job(id: String) = jobs.values.flatten().firstOrNull { it.id == id }

    private fun CodeRepositoryState.changeJob(id: String, change: (CodePipelineJob) -> CodePipelineJob) {
        jobs.replaceAll { _, all -> all.map { if (it.id == id) change(it) else it } }
    }

    private fun CodeRepositoryState.play(id: String) {
        changeJob(id) { it.copy(status = CodePipelineStatus.RUNNING, rawStatus = "running", startedAtMs = store.nowMs, finishedAtMs = null, hold = null) }
        val run = job(id)?.runId ?: return
        val index = runs.indexOfFirst { it.id == run }
        if (index < 0) return
        runs[index] = runs[index].copy(status = CodePipelineStatus.RUNNING, rawStatus = "running", startedAtMs = store.nowMs, finishedAtMs = null)
        started += run
    }

    /** Azure DevOps. Only a notification names an approval, so any id is answered once. */
    override suspend fun decidePipelineApproval(projectId: String, approvalId: String, decision: CodeDeploymentDecision, comment: String) =
        store.writing(access) {
            require(CodeHostCapability.PIPELINE_APPROVALS, CodeHostKind.AZURE_DEV_OPS)
            if (!answeredApprovals.add(approvalId)) throw CodeHostException.Rejected("The approval was already answered.")
        }

    override fun close() = Unit
}

internal class FakeCodeReleases(private val store: FakeStore<CodeHostState>, private val access: FakeTokenAccess) : CodeHostReleases(NoHandle) {
    private fun <T> on(repository: CodeHostRepository, block: CodeRepositoryState.() -> T): T = store.reading(access) {
        require(CodeHostCapability.RELEASES, *gitHubAndGitLab)
        repository(repository).block()
    }

    override suspend fun list(repository: CodeHostRepository, cursor: String?): CodeReleasePage = on(repository) {
        val (items, next) = releases.page(CODE_PAGE, cursor)
        CodeReleasePage(items, next)
    }

    override suspend fun byTag(repository: CodeHostRepository, tag: String): CodeRelease? = on(repository) { releases.firstOrNull { it.tagName == tag } }

    override suspend fun byId(repository: CodeHostRepository, id: String): CodeRelease? = store.reading(access) {
        require(CodeHostCapability.RELEASE_LOOKUP_BY_ID, CodeHostKind.GIT_HUB)
        repository(repository).releases.firstOrNull { it.id == id }
    }

    override suspend fun create(repository: CodeHostRepository, draft: CodeReleaseDraft): CodeRelease = store.writing(access) {
        require(CodeHostCapability.RELEASE_CREATION, *gitHubAndGitLab)
        val state = repository(repository)
        if (state.releases.any { it.tagName == draft.tagName }) throw CodeHostException.AlreadyExists()
        val target = draft.newTagTarget
        val existing = state.tags.firstOrNull { it.name == draft.tagName }
        val sha = when {
            existing != null -> existing.commitSha
            target == null -> throw CodeHostException.NotFound()
            else -> state.commits[target]?.firstOrNull()?.sha ?: target
        }
        if (existing == null && !draft.isDraft) state.addTag(draft.tagName, sha.orEmpty(), draft.tagMessage)
        val isLatest = draft.makeLatest && !draft.isDraft && !draft.isPrerelease
        if (isLatest) state.releases.replaceAll { it.copy(isLatest = false) }
        val release = CodeRelease(
            id = if (host == CodeHostKind.GIT_HUB) "${nextNumber()}" else draft.tagName,
            tagName = draft.tagName,
            name = draft.name.ifBlank { null },
            body = draft.notes,
            author = user.login,
            publishedAtMs = store.nowMs,
            isPrerelease = draft.isPrerelease,
            isDraft = draft.isDraft,
            isLatest = isLatest,
            commitSha = sha,
            assets = emptyList(),
            webUrl = "${repository.webUrl}/releases/tag/${draft.tagName}",
        )
        state.releases.add(0, release)
        release
    }

    override suspend fun generateNotes(repository: CodeHostRepository, request: CodeReleaseNotesRequest): String = on(repository) {
        val merged = pullRequests.filter { it.detail.state == CodePullRequestState.MERGED }
        merged.joinToString("\n", prefix = "## What's changed\n\n") { "- ${it.detail.title} by @${it.detail.author} in #${it.detail.number}" }
    }

    override suspend fun milestones(repository: CodeHostRepository): List<String> =
        on(repository) { if (record.host == CodeHostKind.GIT_LAB) listOf("4.3", "4.4") else emptyList() }

    override fun close() = Unit
}
