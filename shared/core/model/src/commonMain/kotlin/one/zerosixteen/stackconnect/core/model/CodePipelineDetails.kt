package one.zerosixteen.stackconnect.core.model

/** Where a run, a job or a step is: its state and, once finished, how it ended. */
enum class CodePipelineStatus {
    QUEUED,
    RUNNING,
    SUCCEEDED,
    FAILED,
    CANCELLED,
    SKIPPED,

    /**
     * Finished, neither green nor red: GitHub `neutral` and `action_required`, GitLab `manual`, Azure DevOps
     * `partiallySucceeded`.
     */
    NEUTRAL,
    ;

    companion object {
        /** From the two values the app stores. */
        fun of(state: CodePipelineState, conclusion: CodePipelineConclusion?): CodePipelineStatus = when (state) {
            CodePipelineState.QUEUED -> QUEUED

            CodePipelineState.RUNNING -> RUNNING

            CodePipelineState.COMPLETED -> when (conclusion) {
                CodePipelineConclusion.SUCCEEDED -> SUCCEEDED
                CodePipelineConclusion.FAILED -> FAILED
                CodePipelineConclusion.CANCELLED -> CANCELLED
                CodePipelineConclusion.SKIPPED -> SKIPPED
                CodePipelineConclusion.NEUTRAL, null -> NEUTRAL
            }
        }
    }
}

val CodePipelineRun.pipelineStatus: CodePipelineStatus get() = CodePipelineStatus.of(state, conclusion)

val CodePipelineJob.pipelineStatus: CodePipelineStatus get() = CodePipelineStatus.of(state, conclusion)

val CodePipelineStep.pipelineStatus: CodePipelineStatus get() = CodePipelineStatus.of(state, conclusion)

/** What the runs list is narrowed by; an empty one is every run. */
data class CodeRunFilter(
    val reference: CodeRef? = null,
    val status: CodeRunStatusFilter? = null,
    /** Only the runs this user started. */
    val requestedBy: CodeHostUser? = null,
    /** Only the runs of this commit (its full SHA). */
    val commitSha: String? = null,
)

enum class CodeRunStatusFilter {
    FAILED,

    /** Running or queued. */
    IN_PROGRESS,
}

/** A workflow (GitHub), the project's pipeline (GitLab) or a definition (Azure DevOps) that can be started by hand. */
data class CodeWorkflow(
    val id: String,
    val name: String,
    val path: String? = null,
    val inputs: List<CodeWorkflowInput> = emptyList(),
    val webUrl: String? = null,
    /** It takes free variables besides `inputs` (GitLab, Azure DevOps). */
    val acceptsVariables: Boolean = false,
)

data class CodeWorkflowInput(
    val name: String,
    val summary: String? = null,
    val kind: CodeWorkflowInputKind,
    val defaultValue: String? = null,
    /** The values of a choice; empty otherwise. */
    val options: List<String> = emptyList(),
    val isRequired: Boolean = false,
)

enum class CodeWorkflowInputKind {
    /** Free text, environments included. */
    TEXT,

    /** One of the options. */
    CHOICE,
    BOOLEAN,

    /** A number, typed as text. */
    NUMBER,
}

/** A deployment of a run waiting for a reviewer of its environment (GitHub). */
data class CodePendingDeployment(
    /** What the review is sent with. */
    val environmentId: Long,
    val environmentName: String,
    /** The viewer is one of the environment's reviewers. */
    val viewerCanApprove: Boolean = false,
)

enum class CodeDeploymentDecision { APPROVED, REJECTED }

/** Whether a deployment of GitLab waits for approvals. */
data class CodeDeploymentApprovalStatus(
    /** The host's own word (`blocked`, `running`). */
    val rawStatus: String,
    /** Approvals still missing. */
    val pendingApprovals: Int = 0,
    /** It waits: for approvals, or for its manual job. */
    val isBlocked: Boolean = false,
    /** It waits for approvals. Blocked without missing any, only its manual job has to be started. */
    val awaitsApproval: Boolean = false,
)

/** An answer to a deployment, named by its id, or by the job or the run it blocks. */
data class CodeDeploymentApprovalRequest(
    val decision: CodeDeploymentDecision,
    val deploymentId: String? = null,
    /** Also the job started once nothing is missing. */
    val jobId: String? = null,
    val runId: String? = null,
    val comment: String? = null,
)

enum class CodeDeploymentApprovalOutcome {
    DECIDED,

    /** It no longer waits, or someone decided first. Nothing changed. */
    ALREADY_DECIDED,

    /** It waits for its manual job, not for an approval: nothing was approved or started. */
    MANUAL_JOB_ONLY,

    /** Approved, and its job could not be started. */
    APPROVED_JOB_NOT_STARTED,
}

/** A job and what it is doing. */
data class CodeRunJob(val job: CodePipelineJob, val state: CodePipelineJobDisplayState)

/** The jobs of a stage, in the host's order. */
data class CodeRunStage(
    /** `null` for the jobs of a host without stages (GitHub). */
    val name: String? = null,
    val jobs: List<CodeRunJob> = emptyList(),
    /** One state for all of it: a failure first (an allowed one does not count), then what is live, then what waits. */
    val state: CodePipelineJobDisplayState,
)

/** The jobs a run's header counts. */
sealed interface CodeRunJobCount {
    /** The run failed. */
    data class Failed(val failed: Int, val total: Int) : CodeRunJobCount

    /** The run is live, or was cancelled. */
    data class Finished(val finished: Int, val total: Int) : CodeRunJobCount

    data class Total(val total: Int) : CodeRunJobCount
}

/** A run as its detail shows it. */
data class CodeRunOverview(
    /** In order of first appearance. */
    val stages: List<CodeRunStage> = emptyList(),
    /** `null` when the run has no job yet. */
    val jobCount: CodeRunJobCount? = null,
    /** The stages where nothing ran, once the run is over. */
    val notRunStages: List<String> = emptyList(),
)
