package one.zerosixteen.stackconnect.core.providers.codehosts

import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.model.CodeActivityEvent
import one.zerosixteen.stackconnect.core.model.CodeBranch
import one.zerosixteen.stackconnect.core.model.CodeBranchRules
import one.zerosixteen.stackconnect.core.model.CodeComment
import one.zerosixteen.stackconnect.core.model.CodeCommit
import one.zerosixteen.stackconnect.core.model.CodeCommitDetail
import one.zerosixteen.stackconnect.core.model.CodeContributor
import one.zerosixteen.stackconnect.core.model.CodeDeploymentApprovalOutcome
import one.zerosixteen.stackconnect.core.model.CodeDeploymentApprovalRequest
import one.zerosixteen.stackconnect.core.model.CodeDeploymentApprovalStatus
import one.zerosixteen.stackconnect.core.model.CodeDeploymentDecision
import one.zerosixteen.stackconnect.core.model.CodeDiff
import one.zerosixteen.stackconnect.core.model.CodeDiscoveredRepository
import one.zerosixteen.stackconnect.core.model.CodeFeedEvent
import one.zerosixteen.stackconnect.core.model.CodeFileChange
import one.zerosixteen.stackconnect.core.model.CodeFileContent
import one.zerosixteen.stackconnect.core.model.CodeForkDestination
import one.zerosixteen.stackconnect.core.model.CodeForkReadiness
import one.zerosixteen.stackconnect.core.model.CodeForkRequest
import one.zerosixteen.stackconnect.core.model.CodeHostUser
import one.zerosixteen.stackconnect.core.model.CodeHostWriteAccess
import one.zerosixteen.stackconnect.core.model.CodeInboxFilter
import one.zerosixteen.stackconnect.core.model.CodeInboxItem
import one.zerosixteen.stackconnect.core.model.CodeIssue
import one.zerosixteen.stackconnect.core.model.CodeIssueComment
import one.zerosixteen.stackconnect.core.model.CodeIssueDraft
import one.zerosixteen.stackconnect.core.model.CodeIssueEdit
import one.zerosixteen.stackconnect.core.model.CodeIssueFilter
import one.zerosixteen.stackconnect.core.model.CodeLabel
import one.zerosixteen.stackconnect.core.model.CodeMergeOptions
import one.zerosixteen.stackconnect.core.model.CodePendingDeployment
import one.zerosixteen.stackconnect.core.model.CodePipelineJob
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodePipelineStatus
import one.zerosixteen.stackconnect.core.model.CodeProjectWebhookCleanup
import one.zerosixteen.stackconnect.core.model.CodePullRequest
import one.zerosixteen.stackconnect.core.model.CodePullRequestDetail
import one.zerosixteen.stackconnect.core.model.CodePushDetail
import one.zerosixteen.stackconnect.core.model.CodePushReference
import one.zerosixteen.stackconnect.core.model.CodeReadme
import one.zerosixteen.stackconnect.core.model.CodeRef
import one.zerosixteen.stackconnect.core.model.CodeRelease
import one.zerosixteen.stackconnect.core.model.CodeReleaseDraft
import one.zerosixteen.stackconnect.core.model.CodeReleaseNotesRequest
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeRepositoryExtras
import one.zerosixteen.stackconnect.core.model.CodeRepositorySearchSort
import one.zerosixteen.stackconnect.core.model.CodeRepositorySettings
import one.zerosixteen.stackconnect.core.model.CodeReviewComment
import one.zerosixteen.stackconnect.core.model.CodeReviewLinePosition
import one.zerosixteen.stackconnect.core.model.CodeReviewSubmission
import one.zerosixteen.stackconnect.core.model.CodeReviewSummary
import one.zerosixteen.stackconnect.core.model.CodeReviewThread
import one.zerosixteen.stackconnect.core.model.CodeReviewer
import one.zerosixteen.stackconnect.core.model.CodeRunFilter
import one.zerosixteen.stackconnect.core.model.CodeSettingChange
import one.zerosixteen.stackconnect.core.model.CodeTag
import one.zerosixteen.stackconnect.core.model.CodeTagDraft
import one.zerosixteen.stackconnect.core.model.CodeTreeEntry
import one.zerosixteen.stackconnect.core.model.CodeWebhook
import one.zerosixteen.stackconnect.core.model.CodeWebhookConfig
import one.zerosixteen.stackconnect.core.model.CodeWebhookTarget
import one.zerosixteen.stackconnect.core.model.CodeWorkflow
import one.zerosixteen.stackconnect.core.model.Page
import kotlin.time.Instant

// What a code host serves, area by area. What a host lacks answers `Unsupported`: ask its capabilities before.

/** The account's repositories, search, stars, watching and forks. */
interface CodeHostRepositories {
    /** Every repository the token reaches as a member, most recent activity first. Archived ones are left out. */
    suspend fun list(): Outcome<List<CodeRepository>>

    /**
     * The repository at `fullPath` (`owner/name` on GitHub). Fails with `NotFound` when there is none, the token cannot
     * see it, or the path has another shape.
     */
    suspend fun find(fullPath: String): Outcome<CodeRepository>

    /**
     * Whether the token can write to the repository, as far as the host says before trying. Never fails: what cannot be
     * told is [CodeHostWriteAccess.UNKNOWN].
     */
    suspend fun writeAccess(repository: CodeRepository): CodeHostWriteAccess

    /** Stars, forks, license and the rest of a repository's page. Azure DevOps has none. */
    suspend fun extras(repository: CodeRepository): Outcome<CodeRepositoryExtras>

    /** The repositories the user starred: at most 300. Azure DevOps has none. */
    suspend fun starred(): Outcome<List<CodeDiscoveredRepository>>

    /** Stars a repository, or takes the star back. Azure DevOps has none. */
    suspend fun setStarred(repository: CodeRepository, isStarred: Boolean): Outcome<Unit>

    /**
     * The repositories the user watches: at most 300 on GitHub. GitLab has no such list and looks among `known`. Azure
     * DevOps has none.
     */
    suspend fun watched(known: List<CodeRepository>): Outcome<List<CodeDiscoveredRepository>>

    /** Watches every activity of a repository, or goes back to the default. Azure DevOps has none. */
    suspend fun setWatching(repository: CodeRepository, isWatching: Boolean): Outcome<Unit>

    /** Searches every repository of the host, 30 per page. GitHub allows 30 searches a minute. Azure DevOps has none. */
    suspend fun search(
        query: String,
        sort: CodeRepositorySearchSort,
        cursor: String? = null,
    ): Outcome<Page<CodeDiscoveredRepository>>

    /** The 30 people with the most commits. Azure DevOps has none. */
    suspend fun contributors(repository: CodeRepository): Outcome<List<CodeContributor>>

    /** Where the user can fork a repository to, their own account first. */
    suspend fun forkDestinations(repository: CodeRepository): Outcome<List<CodeForkDestination>>

    /** Asks for a fork and returns it at once: the host copies the contents afterwards. Follow it with [waitForFork]. */
    suspend fun fork(repository: CodeRepository, request: CodeForkRequest): Outcome<CodeRepository>

    /** Whether a fork is ready to open. */
    suspend fun forkReadiness(fork: CodeRepository): Outcome<CodeForkReadiness>

    /**
     * Waits up to a minute for a fork to be ready and returns it as the host then describes it. One still being created
     * is returned as given. Fails with `Refused(REJECTED)` when the host gave up on it.
     */
    suspend fun waitForFork(fork: CodeRepository): Outcome<CodeRepository>
}

/** Branches, tags, commits and pushes. */
interface CodeHostHistory {
    /**
     * The branches: the default one first, then by last commit. At most 500; GitHub gives the last commit of the first
     * 20 only (the default, the protected, then the rest).
     */
    suspend fun branches(repository: CodeRepository): Outcome<List<CodeBranch>>

    /**
     * The tags: newest first, those without a date by version. At most 300. `withDetails` reads the commit of the first
     * 20 and which have a release; without it this is one listing (a single request on GitHub for up to 100 tags).
     */
    suspend fun tags(repository: CodeRepository, withDetails: Boolean): Outcome<List<CodeTag>>

    /** The commits of a branch or a tag, newest first, 30 per page. */
    suspend fun commits(repository: CodeRepository, reference: CodeRef, cursor: String? = null): Outcome<Page<CodeCommit>>

    /**
     * The commits after `sinceTag` up to `untilTag` (the default branch without one), newest first. Without `sinceTag`,
     * the last 30.
     */
    suspend fun commitsBetween(
        repository: CodeRepository,
        sinceTag: String? = null,
        untilTag: String? = null,
    ): Outcome<List<CodeCommit>>

    /** A commit and the files it changed. */
    suspend fun commit(repository: CodeRepository, sha: String): Outcome<CodeCommitDetail>

    /** The diff of one file of `commit`. GitHub and GitLab sent it with the commit: no request. */
    suspend fun commitFileDiff(repository: CodeRepository, commit: CodeCommitDetail, file: CodeFileChange): Outcome<CodeDiff>

    /** The commits of a push, newest first, at most 100. Fails with `NotFound` when the reference does not name its head. */
    suspend fun pushDetail(repository: CodeRepository, reference: CodePushReference): Outcome<CodePushDetail>

    /**
     * Creates a tag on a commit: annotated when the draft has a message, lightweight otherwise. Check the name first
     * with [CodeHostRules]. Fails with `Refused(DUPLICATE_NAME)` for a taken name, `Refused(BLOCKED_BY_RULE)` when a
     * rule of the repository protects it, `Validation` for one git does not take.
     */
    suspend fun createTag(repository: CodeRepository, draft: CodeTagDraft): Outcome<CodeTag>
}

/** Directories, files and the README. */
interface CodeHostContents {
    /** What the directory at `path` holds (the root when blank): directories first, then by name. */
    suspend fun directory(repository: CodeRepository, path: String, reference: CodeRef): Outcome<List<CodeTreeEntry>>

    /** The file at `path` as something to show: its text, or why there is none (binary, or over 512 KB). */
    suspend fun file(repository: CodeRepository, path: String, reference: CodeRef): Outcome<CodeFileContent>

    /** The bytes of the file at `path`, e.g. an image of a README. GitHub gives up to 1 MB. */
    suspend fun fileBytes(repository: CodeRepository, path: String, reference: CodeRef): Outcome<ByteArray>

    /** The README at `reference` (the default branch without one); `null` when there is none. */
    suspend fun readme(repository: CodeRepository, reference: CodeRef? = null): Outcome<CodeReadme?>
}

/** CI runs, jobs, logs and starting them. */
interface CodeHostPipelines {
    /** The latest run on a branch or a tag (the default branch without one). */
    suspend fun latestRun(repository: CodeRepository, reference: CodeRef? = null): Outcome<CodePipelineRun?>

    /** The runs that match `filter`, newest first, 30 per page. In progress comes as one page (up to 200 on GitHub). */
    suspend fun runs(repository: CodeRepository, filter: CodeRunFilter, cursor: String? = null): Outcome<Page<CodePipelineRun>>

    /**
     * The runs created since [since], on any branch: at most 100. One that started before and is still running is not
     * among them: follow it with [run].
     */
    suspend fun recentRuns(repository: CodeRepository, since: Instant): Outcome<List<CodePipelineRun>>

    /** One run; `null` when it is gone. */
    suspend fun run(repository: CodeRepository, runId: String): Outcome<CodePipelineRun?>

    /**
     * The jobs of the latest attempt of a run, with their steps. While a GitHub run is live, the jobs of its workflow
     * file that do not exist yet come as placeholders. Group them with [CodeHostRules].
     */
    suspend fun jobs(repository: CodeRepository, run: CodePipelineRun): Outcome<List<CodePipelineJob>>

    /**
     * The last meaningful lines of a failed job's log (of the step that failed, when the host has it apart); `null` when
     * the log expired.
     */
    suspend fun failingLog(repository: CodeRepository, job: CodePipelineJob): Outcome<String?>

    /**
     * The combined CI status of commits, for a list of them. Those without a run are left out. With `reference` this is
     * one request; without it, one per commit, for the first 10.
     */
    suspend fun commitStatuses(
        repository: CodeRepository,
        commitShas: List<String>,
        reference: CodeRef? = null,
    ): Outcome<Map<String, CodePipelineStatus>>

    /**
     * Runs the failed jobs of a finished run again. Fails with `Refused(REJECTED)` when the host does not take it (too
     * old, still running), `Forbidden` for a token that only reads.
     */
    suspend fun rerunFailedJobs(repository: CodeRepository, run: CodePipelineRun): Outcome<Unit>

    /**
     * Runs everything again. Returns the new run on the hosts that start another one; `null` when it is a new attempt of
     * the same run (GitHub). Fails as [rerunFailedJobs].
     */
    suspend fun rerun(repository: CodeRepository, run: CodePipelineRun): Outcome<CodePipelineRun?>

    /** Cancels a run. Fails as [rerunFailedJobs]; `Refused(REJECTED)` when it is already over. */
    suspend fun cancel(repository: CodeRepository, run: CodePipelineRun): Outcome<Unit>

    /**
     * What can be started by hand at `reference`, with its inputs. GitHub: the active workflows that declare
     * `workflow_dispatch` (the first 20 files are read).
     */
    suspend fun workflows(repository: CodeRepository, reference: CodeRef): Outcome<List<CodeWorkflow>>

    /**
     * Starts `workflow` at `reference`. A blank input is left to its default. Returns the new run, or `null` when it did
     * not show up within a few seconds: it was still started. Fails with `Refused(REJECTED)` when an input is not
     * accepted.
     */
    suspend fun dispatch(
        repository: CodeRepository,
        workflow: CodeWorkflow,
        reference: CodeRef,
        inputs: Map<String, String>,
    ): Outcome<CodePipelineRun?>
}

/** Deployments that wait for an approval. */
interface CodeHostDeployments {
    /** The environments a run waits for, and whether the token's user can approve each. GitHub only. */
    suspend fun pending(repository: CodeRepository, runId: String): Outcome<List<CodePendingDeployment>>

    /**
     * Approves or rejects the deployments of a run to `environmentIds`. Fails with `Unsupported` except on GitHub,
     * `Refused(REJECTED)` when someone already did.
     */
    suspend fun review(
        repository: CodeRepository,
        runId: String,
        environmentIds: List<Long>,
        decision: CodeDeploymentDecision,
        comment: String,
    ): Outcome<Unit>

    /** Whether a deployment waits for approvals. GitLab only, as the three below. */
    suspend fun approvalStatus(repository: CodeRepository, deploymentId: String): Outcome<CodeDeploymentApprovalStatus>

    /**
     * The id of the deployment a job (or, without one, a run) is blocked by; `null` when it only waits for someone to start
     * its manual job.
     */
    suspend fun blockedDeployment(repository: CodeRepository, runId: String?, jobId: String?): Outcome<String?>

    /**
     * Approves or rejects a deployment. An approval is only sent when one is missing, and once nothing is missing the job
     * of the request, if any, is started. Fails with `Refused(SELF_APPROVAL_NOT_ALLOWED)` for a deployment the person
     * started and `Refused(NOT_AN_APPROVER)` or `Forbidden` when they may not approve.
     */
    suspend fun decide(repository: CodeRepository, request: CodeDeploymentApprovalRequest): Outcome<CodeDeploymentApprovalOutcome>

    /** Starts a manual job. Fails with `Refused(REJECTED)` when it cannot be started by hand, or was already. */
    suspend fun playJob(repository: CodeRepository, jobId: String): Outcome<Unit>

    /**
     * Answers an approval a pipeline of Azure DevOps waits for. Only the event of the approval names `projectId` and
     * `approvalId`. Fails as [decide], and with `Refused(REJECTED)` when it no longer waits.
     */
    suspend fun decidePipelineApproval(
        projectId: String,
        approvalId: String,
        decision: CodeDeploymentDecision,
        comment: String,
    ): Outcome<Unit>
}

/** Pull requests (merge requests on GitLab), reviews and merging. */
interface CodeHostPullRequests {
    /** The open ones, drafts included, newest first. */
    suspend fun open(repository: CodeRepository): Outcome<List<CodePullRequest>>

    /** How many are open, with one request: past 100 it is a lower bound. */
    suspend fun openCount(repository: CodeRepository): Outcome<CodePullRequestCount>

    /** The last 30 merged or closed, latest first. */
    suspend fun recentlyClosed(repository: CodeRepository): Outcome<List<CodePullRequest>>

    /** One pull request: its text, whether and how it can be merged, and why not. */
    suspend fun detail(repository: CodeRepository, number: Int, viewer: CodeHostUser? = null): Outcome<CodePullRequestDetail>

    /** The files it changes, 100 per page. */
    suspend fun changedFiles(
        repository: CodeRepository,
        pullRequest: CodePullRequestDetail,
        cursor: String? = null,
    ): Outcome<Page<CodeFileChange>>

    /** The diff of one of its files. GitHub and GitLab sent it with the list: no request. */
    suspend fun fileDiff(repository: CodeRepository, pullRequest: CodePullRequestDetail, file: CodeFileChange): Outcome<CodeDiff>

    /** Who was asked to review and who did, with the latest verdict of each, the viewer first. */
    suspend fun reviewers(
        repository: CodeRepository,
        pullRequest: CodePullRequestDetail,
        viewer: CodeHostUser? = null,
    ): Outcome<List<CodeReviewer>>

    /** The conversation: comments, review summaries and the threads on lines, oldest first. At most 500 of each. */
    suspend fun conversation(
        repository: CodeRepository,
        pullRequest: CodePullRequestDetail,
        viewer: CodeHostUser? = null,
    ): Outcome<List<CodeReviewThread>>

    /** The CI of its last commit: the latest run of each workflow. */
    suspend fun checks(repository: CodeRepository, pullRequest: CodePullRequestDetail): Outcome<List<CodePipelineRun>>

    /** The reviews of the first 10 of a list, for its rows. One that cannot be read is left out. */
    suspend fun reviewSummaries(
        repository: CodeRepository,
        pullRequests: List<CodePullRequest>,
        viewer: CodeHostUser? = null,
    ): Outcome<List<CodeReviewSummary>>

    /**
     * The comments written since [since] on any pull request of the repository, newest first. `pullRequests` are those
     * already known: they help tell a pull request from an issue.
     */
    suspend fun commentsSince(
        repository: CodeRepository,
        since: Instant,
        pullRequests: List<CodePullRequest>,
    ): Outcome<List<CodeComment>>

    /**
     * Sends a review: the verdict, the summary and every line comment at once. Fails with `Refused(OWN_PULL_REQUEST)`
     * for a verdict on one's own; `Validation` when a comment has no line, before anything is sent; `Refused(REJECTED)`
     * when the host refuses it.
     */
    suspend fun submitReview(
        repository: CodeRepository,
        pullRequest: CodePullRequestDetail,
        submission: CodeReviewSubmission,
    ): Outcome<Unit>

    /** Comments on a line right away, outside of a review. Fails as [submitReview]. */
    suspend fun addLineComment(
        repository: CodeRepository,
        pullRequest: CodePullRequestDetail,
        position: CodeReviewLinePosition,
        body: String,
    ): Outcome<CodeReviewThread>

    /** Answers a thread. One that takes no replies (see [CodeReviewThread.canReply]) gets a comment on the pull request. */
    suspend fun reply(
        repository: CodeRepository,
        pullRequest: CodePullRequestDetail,
        thread: CodeReviewThread,
        body: String,
    ): Outcome<CodeReviewComment>

    /** Comments on the pull request itself. */
    suspend fun addComment(repository: CodeRepository, pullRequest: CodePullRequestDetail, body: String): Outcome<CodeReviewComment>

    /**
     * Merges it. With `bypassRules` the branch rules are not waited for: offer it only when [CodeHostRules] says so. The
     * source branch is deleted when asked, best effort: the merge stands either way. Fails with `Refused(HEAD_CHANGED)`
     * when the branch has commits the person did not see; `Refused(MERGE_STILL_PROCESSING)` and `Refused(MERGE_QUEUED)`
     * when the host took it and has not merged yet; `Refused(BYPASS_UNSUPPORTED)` on a server that cannot;
     * `Refused(REJECTED)` when it refuses.
     */
    suspend fun merge(repository: CodeRepository, pullRequest: CodePullRequestDetail, options: CodeMergeOptions): Outcome<Unit>
}

/** Issues (work items on Azure DevOps) and their comments. */
interface CodeHostIssues {
    /**
     * The issues that match `filter`, latest update first, up to 30 per page: GitHub counts pull requests as issues, and
     * they are left out. The filters each host has are in [CodeHostRules]. Those about the viewer are empty without one.
     */
    suspend fun list(
        repository: CodeRepository,
        filter: CodeIssueFilter,
        viewer: CodeHostUser? = null,
        cursor: String? = null,
    ): Outcome<Page<CodeIssue>>

    /** One issue with its sub-issues (at most 50). Fails with `NotFound` when the number is a pull request's. */
    suspend fun detail(repository: CodeRepository, number: Int): Outcome<CodeIssue>

    /** Its comments, oldest first, at most 300. */
    suspend fun comments(repository: CodeRepository, number: Int): Outcome<List<CodeIssueComment>>

    /**
     * Creates an issue. GitHub leaves out, without saying so, the labels and assignees the user may not set. Fails with
     * `Forbidden` for a token that only reads, `Refused(REJECTED)` when the host refuses it.
     */
    suspend fun create(repository: CodeRepository, draft: CodeIssueDraft): Outcome<CodeIssue>

    /** Changes what `edit` sets and leaves the rest: also closes and reopens. Fails as [create]. */
    suspend fun edit(repository: CodeRepository, number: Int, edit: CodeIssueEdit): Outcome<CodeIssue>

    /** Comments on an issue. Fails as [create]. */
    suspend fun addComment(repository: CodeRepository, number: Int, body: String): Outcome<CodeIssueComment>

    /** The labels an issue can take, at most 100. */
    suspend fun labels(repository: CodeRepository): Outcome<List<CodeLabel>>
}

/** Releases. */
interface CodeHostReleases {
    /** The releases, newest first, 30 per page. The latest one is only marked on the first page. */
    suspend fun list(repository: CodeRepository, cursor: String? = null): Outcome<Page<CodeRelease>>

    /** The release of a tag; `null` when it has none. */
    suspend fun byTag(repository: CodeRepository, tag: String): Outcome<CodeRelease?>

    /** A release by its id, which is all a GitHub notification has; `null` when it is gone. GitHub only. */
    suspend fun byId(repository: CodeRepository, id: String): Outcome<CodeRelease?>

    /**
     * Creates a release, and its tag when the draft names where to put a new one (GitHub creates it once the release is
     * published: not for a draft). Fails with `Refused(DUPLICATE_NAME)` for a tag that has one,
     * `Refused(BLOCKED_BY_RULE)` when a rule protects the tag.
     */
    suspend fun create(repository: CodeRepository, draft: CodeReleaseDraft): Outcome<CodeRelease>

    /**
     * Notes for a release as the host writes them (GitHub: the merged pull requests and the new contributors), in
     * Markdown. For notes made from commits, see [CodeHostRules].
     */
    suspend fun generateNotes(repository: CodeRepository, request: CodeReleaseNotesRequest): Outcome<String>

    /** The milestones a release can be tied to: GitLab's. None on GitHub. */
    suspend fun milestones(repository: CodeRepository): Outcome<List<String>>
}

/** The activity feed and the inbox. */
interface CodeHostFeed {
    /**
     * What the people and repositories the viewer follows did, newest first, at most 100. GitLab has no such feed and
     * reads the events of `repositories`. Azure DevOps has none.
     */
    suspend fun activity(viewer: CodeHostUser, repositories: List<CodeRepository>): Outcome<List<CodeFeedEvent>>

    /** What happened in a repository since [since], newest first. */
    suspend fun repositoryActivity(repository: CodeRepository, since: Instant): Outcome<List<CodeActivityEvent>>

    /**
     * The notifications (to-dos on GitLab, what waits for the viewer on Azure DevOps), latest first, at most 50. Fails
     * with `Forbidden` on GitHub for a fine-grained token: only a classic one with `notifications` reads them.
     */
    suspend fun inbox(
        filter: CodeInboxFilter,
        viewer: CodeHostUser?,
        repositories: List<CodeRepository>,
    ): Outcome<List<CodeInboxItem>>

    /** Marks an item read (done, on GitLab). Azure DevOps has none. */
    suspend fun markRead(item: CodeInboxItem): Outcome<Unit>

    /** Marks everything read. Azure DevOps has none. */
    suspend fun markAllRead(): Outcome<Unit>

    /** Stops notifications about what an item is about. GitHub only. */
    suspend fun mute(item: CodeInboxItem): Outcome<Unit>
}

/** The settings of a repository and the rules of its branches. */
interface CodeHostRepositorySettings {
    /** The settings, and what the person may change. */
    suspend fun read(repository: CodeRepository): Outcome<CodeRepositorySettings>

    /**
     * Makes one change. Show it meanwhile with [CodeHostRules], and go back when this fails. Renaming a repository
     * changes its path: read it again. Fails with `Refused(NOT_APPLIED)` when the host took the request and kept the old
     * value (a policy above the repository), `Refused(PLAN_REQUIRED)`, `Forbidden`, `Refused(NOT_ADMIN)` and
     * `Refused(REJECTED)` when it refused, `Validation` for a setting of another host.
     */
    suspend fun apply(repository: CodeRepository, change: CodeSettingChange): Outcome<Unit>

    /**
     * The rules that protect a branch; `null` when nothing does. Fails with `Refused(PLAN_REQUIRED)` for a private
     * repository on GitHub's free plan.
     */
    suspend fun branchRules(repository: CodeRepository, branch: String): Outcome<CodeBranchRules?>

    /**
     * Protects a branch with `rules`, replacing those it had, and returns them as the host then has them. Fails as
     * [branchRules] and [apply].
     */
    suspend fun saveBranchRules(repository: CodeRepository, rules: CodeBranchRules): Outcome<CodeBranchRules>

    /** Stops protecting a branch. Fails as [apply]. */
    suspend fun removeBranchRules(repository: CodeRepository, branch: String): Outcome<Unit>
}

/** The webhooks of a repository. */
interface CodeHostWebhooks {
    /** The webhooks of the repository. Their secrets are never readable. */
    suspend fun list(repository: CodeRepository): Outcome<List<CodeWebhook>>

    /**
     * Creates a webhook. Fails with `Refused(REJECTED)` when the host refuses it (an event it does not have, one that
     * already delivers there).
     */
    suspend fun create(repository: CodeRepository, config: CodeWebhookConfig): Outcome<CodeWebhook>

    /** Replaces everything a webhook is made of, secret included, and turns it on. */
    suspend fun update(repository: CodeRepository, webhookId: String, config: CodeWebhookConfig): Outcome<Unit>

    /** Changes the events of a webhook, keeping its secret, and turns it on. */
    suspend fun updateEvents(repository: CodeRepository, webhookId: String, events: List<String>): Outcome<Unit>

    /** Deletes a webhook. One that is already gone counts as deleted. */
    suspend fun delete(repository: CodeRepository, webhookId: String): Outcome<Unit>

    /**
     * Makes one webhook deliver to the push relay as `config` says: the one that already does is updated, else one left
     * over from a relay no longer in use, else a new one. Other leftovers of that relay are deleted, best effort; no
     * other webhook is touched. A repository that refuses the security events gets the rest. Fails with `NotFound` and
     * `Forbidden` when the token or the person may not manage webhooks.
     */
    suspend fun ensure(repository: CodeRepository, config: CodeWebhookConfig): Outcome<Unit>

    /**
     * Brings the events of the webhook that delivers to `url` in line with `events`. Whether it had to change: `false`
     * also when there is none.
     */
    suspend fun alignEvents(repository: CodeRepository, url: String, events: List<String>): Outcome<Boolean>

    /** Deletes the webhook that delivers to `url`. None counts as deleted. */
    suspend fun removeByUrl(repository: CodeRepository, url: String): Outcome<Unit>

    /** What the deliveries of the repository call it and the person. Azure DevOps only, as the three below. */
    suspend fun target(repository: CodeRepository): Outcome<CodeWebhookTarget>

    /** Whether the person may delete the webhooks of the project: ask before making any, since one they cannot delete stays. */
    suspend fun canDeleteForProject(projectId: String): Outcome<Boolean>

    /**
     * Makes one webhook deliver the project events of `config` (see `CodeHostRules.webhookProjectEvents`) for every
     * repository of the project. One already there keeps its secret. Fails with `Forbidden` when the token may not manage
     * webhooks and `Refused(NOT_ADMIN)` when the person may not: nothing is left half done.
     */
    suspend fun ensureForProject(projectId: String, config: CodeWebhookConfig): Outcome<Unit>

    /**
     * Deletes the webhooks of the project left over from a relay that forgot them, never another tool's or a teammate's.
     * How many were deleted.
     */
    suspend fun removeStaleForProject(projectId: String, cleanup: CodeProjectWebhookCleanup): Outcome<Int>
}
