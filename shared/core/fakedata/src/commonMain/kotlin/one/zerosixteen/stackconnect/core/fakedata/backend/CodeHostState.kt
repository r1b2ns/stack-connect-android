package one.zerosixteen.stackconnect.core.fakedata.backend

import io.github.r1b2ns.stackcore.CodeActivityEvent
import io.github.r1b2ns.stackcore.CodeBranch
import io.github.r1b2ns.stackcore.CodeBranchRules
import io.github.r1b2ns.stackcore.CodeComment
import io.github.r1b2ns.stackcore.CodeCommit
import io.github.r1b2ns.stackcore.CodeContributor
import io.github.r1b2ns.stackcore.CodeDiff
import io.github.r1b2ns.stackcore.CodeDiffHunk
import io.github.r1b2ns.stackcore.CodeDiffLine
import io.github.r1b2ns.stackcore.CodeDiffLineKind
import io.github.r1b2ns.stackcore.CodeDiscoveredRepository
import io.github.r1b2ns.stackcore.CodeFeedEvent
import io.github.r1b2ns.stackcore.CodeFileChange
import io.github.r1b2ns.stackcore.CodeHostException
import io.github.r1b2ns.stackcore.CodeHostKind
import io.github.r1b2ns.stackcore.CodeHostRepository
import io.github.r1b2ns.stackcore.CodeHostUser
import io.github.r1b2ns.stackcore.CodeInboxItem
import io.github.r1b2ns.stackcore.CodeIssue
import io.github.r1b2ns.stackcore.CodeIssueComment
import io.github.r1b2ns.stackcore.CodeLabel
import io.github.r1b2ns.stackcore.CodePendingDeployment
import io.github.r1b2ns.stackcore.CodePipelineJob
import io.github.r1b2ns.stackcore.CodePipelineRun
import io.github.r1b2ns.stackcore.CodePipelineStatus
import io.github.r1b2ns.stackcore.CodePullRequest
import io.github.r1b2ns.stackcore.CodePullRequestDetail
import io.github.r1b2ns.stackcore.CodeRef
import io.github.r1b2ns.stackcore.CodeRelease
import io.github.r1b2ns.stackcore.CodeRepositoryExtras
import io.github.r1b2ns.stackcore.CodeRepositorySettings
import io.github.r1b2ns.stackcore.CodeReviewThread
import io.github.r1b2ns.stackcore.CodeReviewer
import io.github.r1b2ns.stackcore.CodeTag
import io.github.r1b2ns.stackcore.CodeWebhook
import io.github.r1b2ns.stackcore.CodeWorkflow
import kotlin.time.Instant

/** What one code host account of the demo has. */
internal class CodeHostState(val host: CodeHostKind, val user: CodeHostUser, val repositories: MutableList<CodeRepositoryState>) {
    /** Repositories of other people, to search, star and fork. */
    val community = mutableListOf<CodeDiscoveredRepository>()
    val inbox = mutableListOf<CodeInboxItem>()
    val feed = mutableListOf<CodeFeedEvent>()

    /** Azure DevOps. */
    val answeredApprovals = mutableSetOf<String>()

    /** Azure DevOps: by project. */
    val projectWebhooks = mutableMapOf<String, MutableList<CodeWebhook>>()

    private var lastNumber = FIRST_NUMBER

    /** Numbers and ids of what is created in the demo. */
    fun nextNumber(): Long = ++lastNumber

    /** Repositories of other people that were opened, by external id. */
    private val visited = mutableMapOf<String, CodeRepositoryState>()

    /** Makes what a repository of somebody else shows, when it is opened. */
    var visit: (CodeDiscoveredRepository) -> CodeRepositoryState = { CodeRepositoryState(it.repository) }

    fun repository(record: CodeHostRepository): CodeRepositoryState =
        repositories.firstOrNull { it.record.externalId == record.externalId }
            // Who knows only the path, as the webhooks, leaves the id out.
            ?: repositories.firstOrNull { record.externalId.isEmpty() && it.record.fullPath == record.fullPath }
            ?: visited[record.externalId]
            ?: community.firstOrNull { it.repository.externalId == record.externalId }?.let(visit)?.also { visited[record.externalId] = it }
            ?: throw CodeHostException.NotFound()

    /** Only the repositories of the account take changes. */
    fun ownRepository(record: CodeHostRepository): CodeRepositoryState {
        if (community.any { it.repository.externalId == record.externalId }) throw CodeHostException.MissingScope()
        return repository(record)
    }

    private companion object {
        const val FIRST_NUMBER = 900L
    }
}

internal class CodeRepositoryState(var record: CodeHostRepository) {
    var extras = CodeRepositoryExtras(null, null, null, null, null, null, null, null, null, null, null)
    val contributors = mutableListOf<CodeContributor>()
    val branches = mutableListOf<CodeBranch>()
    val tags = mutableListOf<CodeTag>()

    /** By branch, newest first. */
    val commits = mutableMapOf<String, List<CodeCommit>>()

    /** By path. */
    val files = sortedMapOf<String, ByteArray>()
    val runs = mutableListOf<CodePipelineRun>()

    /** By run id. */
    val jobs = mutableMapOf<String, List<CodePipelineJob>>()

    /** By job id. */
    val logs = mutableMapOf<String, String>()
    val workflows = mutableListOf<CodeWorkflow>()

    /** By run id. */
    val pending = mutableMapOf<String, List<CodePendingDeployment>>()

    /** GitLab: by the id of the job a protected environment holds. */
    val missingApprovals = mutableMapOf<String, UInt>()
    val pullRequests = mutableListOf<CodePullState>()
    val comments = mutableListOf<CodeComment>()
    val events = mutableListOf<CodeActivityEvent>()
    val issues = mutableListOf<CodeIssue>()
    val issueComments = mutableMapOf<Long, List<CodeIssueComment>>()
    val labels = mutableListOf<CodeLabel>()
    val releases = mutableListOf<CodeRelease>()
    var settings: CodeRepositorySettings? = null

    /** Archived, or disabled on Azure DevOps. */
    val isArchived: Boolean get() = settings?.isArchived ?: false

    /** By branch, or by pattern on GitLab. */
    val rules = mutableMapOf<String, CodeBranchRules>()
    val webhooks = mutableListOf<CodeWebhook>()

    /** Whether somebody asked if this fork is ready. */
    var wasAsked = false

    val defaultBranch: String get() = record.defaultBranch ?: "main"

    fun commitsOf(reference: CodeRef?): List<CodeCommit> {
        if (reference == null) return commits[defaultBranch].orEmpty()
        commits[reference.name]?.let { return it }
        val sha = tags.firstOrNull { it.name == reference.name }?.commitSha ?: throw CodeHostException.NotFound()
        return commits[defaultBranch].orEmpty().dropWhile { it.sha != sha }
    }

    fun pullRequest(number: Long): CodePullState = pullRequests.firstOrNull { it.detail.number == number } ?: throw CodeHostException.NotFound()

    /** A run started in the demo ends well after a while, so that the screens have something to follow. */
    fun runsAt(now: Instant): List<CodePipelineRun> {
        val end = now.toEpochMilliseconds()
        for ((index, run) in runs.withIndex()) {
            val isOver = run.id in started && run.status == CodePipelineStatus.RUNNING && end - (run.startedAtMs ?: end) >= RUN_LENGTH_MS
            if (!isOver) continue
            runs[index] = run.copy(status = CodePipelineStatus.SUCCEEDED, rawStatus = "success", finishedAtMs = end)
            jobs[run.id] = jobs[run.id].orEmpty().map { it.ended(CodePipelineStatus.SUCCEEDED, end) }
        }
        return runs
    }

    val started = mutableSetOf<String>()

    private companion object {
        const val RUN_LENGTH_MS = 45_000L
    }
}

/** A pull request and everything around it. */
internal class CodePullState(var summary: CodePullRequest, var detail: CodePullRequestDetail) {
    val files = mutableListOf<CodeFileChange>()
    val reviewers = mutableListOf<CodeReviewer>()
    val threads = mutableListOf<CodeReviewThread>()
    val runs = mutableListOf<CodePipelineRun>()

    /** What is left of a merge the host took and has not finished; the next look at the pull request finishes it. */
    var pendingMerge: (() -> Unit)? = null
}

internal val CodePipelineStatus.isOver: Boolean get() = this != CodePipelineStatus.QUEUED && this != CodePipelineStatus.RUNNING

internal fun CodePipelineJob.ended(status: CodePipelineStatus, at: Long): CodePipelineJob = if (this.status.isOver) {
    this
} else {
    copy(
        status = status,
        rawStatus = status.name.lowercase(),
        finishedAtMs = at,
        steps = steps.map { if (it.status.isOver) it else it.copy(status = status) },
    )
}

/** A unified diff as the core cuts it. */
internal fun fakeDiff(file: CodeFileChange): CodeDiff {
    val hunks = file.patch
        .orEmpty()
        .split("\n@@")
        .filter { it.isNotBlank() }
        .mapNotNull { hunk(it.removePrefix("@@")) }
    val lines = hunks.flatMap { it.lines }
    return CodeDiff(
        hunks = hunks,
        isBinary = file.isBinary,
        isTooLarge = file.isTooLarge,
        additions = lines.count { it.kind == CodeDiffLineKind.ADDED }.toUInt(),
        deletions = lines.count { it.kind == CodeDiffLineKind.REMOVED }.toUInt(),
    )
}

private val hunkHeader = Regex("""^ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@(.*)$""")

private fun hunk(text: String): CodeDiffHunk? {
    val header = hunkHeader.find(text.lineSequence().first())?.groupValues ?: return null

    // A count of one is left out.
    fun number(group: Int) = header[group].toUIntOrNull() ?: 1u
    var old = number(1)
    var new = number(3)
    val lines = text.lines().drop(1).map { line ->
        when (line.firstOrNull()) {
            '+' -> CodeDiffLine(CodeDiffLineKind.ADDED, null, new++, line.drop(1))
            '-' -> CodeDiffLine(CodeDiffLineKind.REMOVED, old++, null, line.drop(1))
            else -> CodeDiffLine(CodeDiffLineKind.CONTEXT, old++, new++, line.drop(1))
        }
    }

    return CodeDiffHunk(number(1), number(2), number(3), number(4), header[5].trim().ifEmpty { null }, lines)
}
