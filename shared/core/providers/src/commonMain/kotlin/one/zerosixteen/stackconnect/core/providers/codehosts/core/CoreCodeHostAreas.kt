package one.zerosixteen.stackconnect.core.providers.codehosts.core

import io.github.r1b2ns.stackcore.CodeHostProvider
import io.github.r1b2ns.stackcore.CodeWorkflowInputValue
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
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
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostContents
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostDeployments
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostFeed
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostHistory
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostIssues
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostPipelines
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostPullRequests
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostReleases
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostRepositories
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostRepositorySettings
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostWebhooks
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostWrite
import one.zerosixteen.stackconnect.core.providers.codehosts.CodePullRequestCount
import kotlin.time.Instant

internal class CoreCodeHostRepositories(private val session: CodeHostSession) : CodeHostRepositories {
    override suspend fun list(): Outcome<List<CodeRepository>> =
        session.read(CodeHostProvider::repositories) { api -> api.list().map { it.toModel() } }

    override suspend fun find(fullPath: String): Outcome<CodeRepository> =
        session.read(CodeHostProvider::repositories) { api -> api.find(fullPath).toModel() }

    override suspend fun writeAccess(repository: CodeRepository): CodeHostWriteAccess =
        session
            .read(CodeHostProvider::repositories) { api ->
                api.writeAccess(repository.toCore()).toModel()
            }.getOrNull() ?: CodeHostWriteAccess.UNKNOWN

    override suspend fun extras(repository: CodeRepository): Outcome<CodeRepositoryExtras> =
        session.read(CodeHostProvider::repositories) { api -> api.extras(repository.toCore()).toModel() }

    override suspend fun starred(): Outcome<List<CodeDiscoveredRepository>> =
        session.read(CodeHostProvider::repositories) { api -> api.starred().map { it.toModel() } }

    override suspend fun setStarred(repository: CodeRepository, isStarred: Boolean): Outcome<Unit> =
        session.write(CodeHostWrite.DISCOVERY, CodeHostProvider::repositories) { api -> api.setStarred(repository.toCore(), isStarred) }

    override suspend fun watched(known: List<CodeRepository>): Outcome<List<CodeDiscoveredRepository>> =
        session.read(CodeHostProvider::repositories) { api -> api.watched(known.map { it.toCore() }).map { it.toModel() } }

    override suspend fun setWatching(repository: CodeRepository, isWatching: Boolean): Outcome<Unit> =
        session.write(CodeHostWrite.DISCOVERY, CodeHostProvider::repositories) { api ->
            api.setWatching(repository.toCore(), isWatching)
        }

    override suspend fun search(
        query: String,
        sort: CodeRepositorySearchSort,
        cursor: String?,
    ): Outcome<Page<CodeDiscoveredRepository>> =
        session.read(CodeHostProvider::repositories) { api ->
            api.search(query, sort.toCore(), cursor).let { page -> Page(page.items.map { item -> item.toModel() }, page.nextCursor) }
        }

    override suspend fun contributors(repository: CodeRepository): Outcome<List<CodeContributor>> =
        session.read(CodeHostProvider::repositories) { api -> api.contributors(repository.toCore()).map { it.toModel() } }

    override suspend fun forkDestinations(repository: CodeRepository): Outcome<List<CodeForkDestination>> =
        session.read(CodeHostProvider::repositories) { api -> api.forkDestinations(repository.toCore()).map { it.toModel() } }

    override suspend fun fork(repository: CodeRepository, request: CodeForkRequest): Outcome<CodeRepository> =
        session.write(CodeHostWrite.DISCOVERY, CodeHostProvider::repositories) { api ->
            api.fork(repository.toCore(), request.toCore()).toModel()
        }

    override suspend fun forkReadiness(fork: CodeRepository): Outcome<CodeForkReadiness> =
        session.read(CodeHostProvider::repositories) { api -> api.forkReadiness(fork.toCore()).toModel() }

    override suspend fun waitForFork(fork: CodeRepository): Outcome<CodeRepository> =
        session.read(CodeHostProvider::repositories) { api -> api.waitForFork(fork.toCore()).toModel() }
}

internal class CoreCodeHostHistory(private val session: CodeHostSession) : CodeHostHistory {
    override suspend fun branches(repository: CodeRepository): Outcome<List<CodeBranch>> =
        session.read(CodeHostProvider::history) { api -> api.branches(repository.toCore()).map { it.toModel() } }

    override suspend fun tags(repository: CodeRepository, withDetails: Boolean): Outcome<List<CodeTag>> =
        session.read(CodeHostProvider::history) { api -> api.tags(repository.toCore(), withDetails).map { it.toModel() } }

    override suspend fun commits(repository: CodeRepository, reference: CodeRef, cursor: String?): Outcome<Page<CodeCommit>> =
        session.read(CodeHostProvider::history) { api ->
            api.commits(repository.toCore(), reference.toCore(), cursor).let { page ->
                Page(page.items.map { item -> item.toModel() }, page.nextCursor)
            }
        }

    override suspend fun commitsBetween(
        repository: CodeRepository,
        sinceTag: String?,
        untilTag: String?,
    ): Outcome<List<CodeCommit>> =
        session.read(CodeHostProvider::history) { api ->
            api.commitsBetween(repository.toCore(), sinceTag, untilTag).map { it.toModel() }
        }

    override suspend fun commit(repository: CodeRepository, sha: String): Outcome<CodeCommitDetail> =
        session.read(CodeHostProvider::history) { api -> api.commit(repository.toCore(), sha).toModel() }

    override suspend fun commitFileDiff(
        repository: CodeRepository,
        commit: CodeCommitDetail,
        file: CodeFileChange,
    ): Outcome<CodeDiff> =
        session.read(CodeHostProvider::history) { api ->
            api.commitFileDiff(repository.toCore(), commit.toCore(), file.toCore()).toModel()
        }

    override suspend fun pushDetail(repository: CodeRepository, reference: CodePushReference): Outcome<CodePushDetail> =
        session.read(CodeHostProvider::history) { api -> api.pushDetail(repository.toCore(), reference.toCore()).toModel() }

    override suspend fun createTag(repository: CodeRepository, draft: CodeTagDraft): Outcome<CodeTag> =
        session.write(CodeHostWrite.TAGS_AND_RELEASES, CodeHostProvider::history) { api ->
            api.createTag(repository.toCore(), draft.toCore()).toModel()
        }
}

internal class CoreCodeHostContents(private val session: CodeHostSession) : CodeHostContents {
    override suspend fun directory(repository: CodeRepository, path: String, reference: CodeRef): Outcome<List<CodeTreeEntry>> =
        session.read(CodeHostProvider::contents) { api ->
            api.directory(repository.toCore(), path, reference.toCore()).map { it.toModel() }
        }

    override suspend fun file(repository: CodeRepository, path: String, reference: CodeRef): Outcome<CodeFileContent> =
        session.read(CodeHostProvider::contents) { api -> api.file(repository.toCore(), path, reference.toCore()).toModel() }

    override suspend fun fileBytes(repository: CodeRepository, path: String, reference: CodeRef): Outcome<ByteArray> =
        session.read(CodeHostProvider::contents) { api -> api.fileBytes(repository.toCore(), path, reference.toCore()) }

    override suspend fun readme(repository: CodeRepository, reference: CodeRef?): Outcome<CodeReadme?> =
        session.read(CodeHostProvider::contents) { api -> api.readme(repository.toCore(), reference?.toCore())?.toModel() }
}

internal class CoreCodeHostPipelines(private val session: CodeHostSession) : CodeHostPipelines {
    override suspend fun latestRun(repository: CodeRepository, reference: CodeRef?): Outcome<CodePipelineRun?> =
        session.read(CodeHostProvider::pipelines) { api -> api.latestRun(repository.toCore(), reference?.toCore())?.toModel() }

    override suspend fun runs(repository: CodeRepository, filter: CodeRunFilter, cursor: String?): Outcome<Page<CodePipelineRun>> =
        session.read(CodeHostProvider::pipelines) { api ->
            api.runs(repository.toCore(), filter.toCore(), cursor).let { page ->
                Page(page.items.map { item -> item.toModel() }, page.nextCursor)
            }
        }

    override suspend fun recentRuns(repository: CodeRepository, since: Instant): Outcome<List<CodePipelineRun>> =
        session.read(CodeHostProvider::pipelines) { api ->
            api.recentRuns(repository.toCore(), since.toEpochMilliseconds()).map { it.toModel() }
        }

    override suspend fun run(repository: CodeRepository, runId: String): Outcome<CodePipelineRun?> =
        session.read(CodeHostProvider::pipelines) { api -> api.run(repository.toCore(), runId)?.toModel() }

    override suspend fun jobs(repository: CodeRepository, run: CodePipelineRun): Outcome<List<CodePipelineJob>> =
        session.read(CodeHostProvider::pipelines) { api -> api.jobs(repository.toCore(), run.toCore()).map { it.toModel() } }

    override suspend fun failingLog(repository: CodeRepository, job: CodePipelineJob): Outcome<String?> =
        session.read(CodeHostProvider::pipelines) { api -> api.failingLog(repository.toCore(), job.toCore()) }

    override suspend fun commitStatuses(
        repository: CodeRepository,
        commitShas: List<String>,
        reference: CodeRef?,
    ): Outcome<Map<String, CodePipelineStatus>> =
        session.read(CodeHostProvider::pipelines) { api ->
            api.commitStatuses(repository.toCore(), commitShas, reference?.toCore()).associate { it.commitSha to it.status.toModel() }
        }

    override suspend fun rerunFailedJobs(repository: CodeRepository, run: CodePipelineRun): Outcome<Unit> =
        session.write(CodeHostWrite.PIPELINES, CodeHostProvider::pipelines) { api ->
            api.rerunFailedJobs(repository.toCore(), run.toCore())
        }

    override suspend fun rerun(repository: CodeRepository, run: CodePipelineRun): Outcome<CodePipelineRun?> =
        session.write(CodeHostWrite.PIPELINES, CodeHostProvider::pipelines) { api ->
            api.rerun(repository.toCore(), run.toCore())?.toModel()
        }

    override suspend fun cancel(repository: CodeRepository, run: CodePipelineRun): Outcome<Unit> =
        session.write(CodeHostWrite.PIPELINES, CodeHostProvider::pipelines) { api -> api.cancel(repository.toCore(), run.toCore()) }

    override suspend fun workflows(repository: CodeRepository, reference: CodeRef): Outcome<List<CodeWorkflow>> =
        session.read(CodeHostProvider::pipelines) { api -> api.workflows(repository.toCore(), reference.toCore()).map { it.toModel() } }

    override suspend fun dispatch(
        repository: CodeRepository,
        workflow: CodeWorkflow,
        reference: CodeRef,
        inputs: Map<String, String>,
    ): Outcome<CodePipelineRun?> =
        session.write(CodeHostWrite.PIPELINES, CodeHostProvider::pipelines) { api ->
            api
                .dispatch(
                    repository.toCore(),
                    workflow.toCore(),
                    reference.toCore(),
                    inputs.map { (name, value) ->
                        CodeWorkflowInputValue(name, value)
                    },
                )?.toModel()
        }
}

internal class CoreCodeHostDeployments(private val session: CodeHostSession) : CodeHostDeployments {
    override suspend fun pending(repository: CodeRepository, runId: String): Outcome<List<CodePendingDeployment>> =
        session.read(CodeHostProvider::deployments) { api -> api.pending(repository.toCore(), runId).map { it.toModel() } }

    override suspend fun review(
        repository: CodeRepository,
        runId: String,
        environmentIds: List<Long>,
        decision: CodeDeploymentDecision,
        comment: String,
    ): Outcome<Unit> =
        session.write(CodeHostWrite.DEPLOYMENTS, CodeHostProvider::deployments) { api ->
            api.review(repository.toCore(), runId, environmentIds, decision.toCore(), comment)
        }

    override suspend fun approvalStatus(repository: CodeRepository, deploymentId: String): Outcome<CodeDeploymentApprovalStatus> =
        session.read(CodeHostProvider::deployments) { api -> api.approvalStatus(repository.toCore(), deploymentId).toModel() }

    override suspend fun blockedDeployment(repository: CodeRepository, runId: String?, jobId: String?): Outcome<String?> =
        session.read(CodeHostProvider::deployments) { api -> api.blockedDeployment(repository.toCore(), runId, jobId) }

    override suspend fun decide(
        repository: CodeRepository,
        request: CodeDeploymentApprovalRequest,
    ): Outcome<CodeDeploymentApprovalOutcome> =
        session.write(CodeHostWrite.DEPLOYMENTS, CodeHostProvider::deployments) { api ->
            api.decide(repository.toCore(), request.toCore()).toModel()
        }

    override suspend fun playJob(repository: CodeRepository, jobId: String): Outcome<Unit> =
        session.write(CodeHostWrite.DEPLOYMENTS, CodeHostProvider::deployments) { api -> api.playJob(repository.toCore(), jobId) }

    override suspend fun decidePipelineApproval(
        projectId: String,
        approvalId: String,
        decision: CodeDeploymentDecision,
        comment: String,
    ): Outcome<Unit> =
        session.write(CodeHostWrite.DEPLOYMENTS, CodeHostProvider::deployments) { api ->
            api.decidePipelineApproval(projectId, approvalId, decision.toCore(), comment)
        }
}

internal class CoreCodeHostPullRequests(private val session: CodeHostSession) : CodeHostPullRequests {
    override suspend fun open(repository: CodeRepository): Outcome<List<CodePullRequest>> =
        session.read(CodeHostProvider::pullRequests) { api -> api.open(repository.toCore()).map { it.toModel() } }

    override suspend fun openCount(repository: CodeRepository): Outcome<CodePullRequestCount> =
        session.read(CodeHostProvider::pullRequests) { api -> api.openCount(repository.toCore()).toModel() }

    override suspend fun recentlyClosed(repository: CodeRepository): Outcome<List<CodePullRequest>> =
        session.read(CodeHostProvider::pullRequests) { api -> api.recentlyClosed(repository.toCore()).map { it.toModel() } }

    override suspend fun detail(repository: CodeRepository, number: Int, viewer: CodeHostUser?): Outcome<CodePullRequestDetail> =
        session.read(CodeHostProvider::pullRequests) { api ->
            api.detail(repository.toCore(), number.toLong(), viewer?.toCore()).toModel()
        }

    override suspend fun changedFiles(
        repository: CodeRepository,
        pullRequest: CodePullRequestDetail,
        cursor: String?,
    ): Outcome<Page<CodeFileChange>> =
        session.read(CodeHostProvider::pullRequests) { api ->
            api.changedFiles(repository.toCore(), pullRequest.toCore(), cursor).let { page ->
                Page(page.items.map { item -> item.toModel() }, page.nextCursor)
            }
        }

    override suspend fun fileDiff(
        repository: CodeRepository,
        pullRequest: CodePullRequestDetail,
        file: CodeFileChange,
    ): Outcome<CodeDiff> =
        session.read(CodeHostProvider::pullRequests) { api ->
            api.fileDiff(repository.toCore(), pullRequest.toCore(), file.toCore()).toModel()
        }

    override suspend fun reviewers(
        repository: CodeRepository,
        pullRequest: CodePullRequestDetail,
        viewer: CodeHostUser?,
    ): Outcome<List<CodeReviewer>> =
        session.read(CodeHostProvider::pullRequests) { api ->
            api.reviewers(repository.toCore(), pullRequest.toCore(), viewer?.toCore()).map { it.toModel() }
        }

    override suspend fun conversation(
        repository: CodeRepository,
        pullRequest: CodePullRequestDetail,
        viewer: CodeHostUser?,
    ): Outcome<List<CodeReviewThread>> =
        session.read(CodeHostProvider::pullRequests) { api ->
            api.conversation(repository.toCore(), pullRequest.toCore(), viewer?.toCore()).map { it.toModel() }
        }

    override suspend fun checks(repository: CodeRepository, pullRequest: CodePullRequestDetail): Outcome<List<CodePipelineRun>> =
        session.read(CodeHostProvider::pullRequests) { api ->
            api.checks(repository.toCore(), pullRequest.toCore()).map { it.toModel() }
        }

    override suspend fun reviewSummaries(
        repository: CodeRepository,
        pullRequests: List<CodePullRequest>,
        viewer: CodeHostUser?,
    ): Outcome<List<CodeReviewSummary>> =
        session.read(CodeHostProvider::pullRequests) { api ->
            api.reviewSummaries(repository.toCore(), pullRequests.map { it.toCore() }, viewer?.toCore()).map { it.toModel() }
        }

    override suspend fun commentsSince(
        repository: CodeRepository,
        since: Instant,
        pullRequests: List<CodePullRequest>,
    ): Outcome<List<CodeComment>> =
        session.read(CodeHostProvider::pullRequests) { api ->
            api.commentsSince(repository.toCore(), since.toEpochMilliseconds(), pullRequests.map { it.toCore() }).map { it.toModel() }
        }

    override suspend fun submitReview(
        repository: CodeRepository,
        pullRequest: CodePullRequestDetail,
        submission: CodeReviewSubmission,
    ): Outcome<Unit> =
        session.write(CodeHostWrite.REVIEWS, CodeHostProvider::pullRequests) { api ->
            api.submitReview(repository.toCore(), pullRequest.toCore(), submission.toCore())
        }

    override suspend fun addLineComment(
        repository: CodeRepository,
        pullRequest: CodePullRequestDetail,
        position: CodeReviewLinePosition,
        body: String,
    ): Outcome<CodeReviewThread> =
        session.write(CodeHostWrite.REVIEWS, CodeHostProvider::pullRequests) { api ->
            api.addLineComment(repository.toCore(), pullRequest.toCore(), position.toCore(), body).toModel()
        }

    override suspend fun reply(
        repository: CodeRepository,
        pullRequest: CodePullRequestDetail,
        thread: CodeReviewThread,
        body: String,
    ): Outcome<CodeReviewComment> =
        session.write(CodeHostWrite.REVIEWS, CodeHostProvider::pullRequests) { api ->
            api.reply(repository.toCore(), pullRequest.toCore(), thread.toCore(), body).toModel()
        }

    override suspend fun addComment(
        repository: CodeRepository,
        pullRequest: CodePullRequestDetail,
        body: String,
    ): Outcome<CodeReviewComment> =
        session.write(CodeHostWrite.REVIEWS, CodeHostProvider::pullRequests) { api ->
            api.addComment(repository.toCore(), pullRequest.toCore(), body).toModel()
        }

    override suspend fun merge(
        repository: CodeRepository,
        pullRequest: CodePullRequestDetail,
        options: CodeMergeOptions,
    ): Outcome<Unit> =
        session.write(CodeHostWrite.MERGE, CodeHostProvider::pullRequests) { api ->
            api.merge(repository.toCore(), pullRequest.toCore(), options.toCore())
        }
}

internal class CoreCodeHostIssues(private val session: CodeHostSession) : CodeHostIssues {
    override suspend fun list(
        repository: CodeRepository,
        filter: CodeIssueFilter,
        viewer: CodeHostUser?,
        cursor: String?,
    ): Outcome<Page<CodeIssue>> =
        session.read(CodeHostProvider::issues) { api ->
            api.list(repository.toCore(), filter.toCore(), viewer?.toCore(), cursor).let { page ->
                Page(page.items.map { item -> item.toModel() }, page.nextCursor)
            }
        }

    override suspend fun detail(repository: CodeRepository, number: Int): Outcome<CodeIssue> =
        session.read(CodeHostProvider::issues) { api -> api.detail(repository.toCore(), number.toLong()).toModel() }

    override suspend fun comments(repository: CodeRepository, number: Int): Outcome<List<CodeIssueComment>> =
        session.read(CodeHostProvider::issues) { api -> api.comments(repository.toCore(), number.toLong()).map { it.toModel() } }

    override suspend fun create(repository: CodeRepository, draft: CodeIssueDraft): Outcome<CodeIssue> =
        session.write(CodeHostWrite.ISSUES, CodeHostProvider::issues) { api ->
            api.create(repository.toCore(), draft.toCore()).toModel()
        }

    override suspend fun edit(repository: CodeRepository, number: Int, edit: CodeIssueEdit): Outcome<CodeIssue> =
        session.write(CodeHostWrite.ISSUES, CodeHostProvider::issues) { api ->
            api.edit(repository.toCore(), number.toLong(), edit.toCore()).toModel()
        }

    override suspend fun addComment(repository: CodeRepository, number: Int, body: String): Outcome<CodeIssueComment> =
        session.write(CodeHostWrite.ISSUES, CodeHostProvider::issues) { api ->
            api.addComment(repository.toCore(), number.toLong(), body).toModel()
        }

    override suspend fun labels(repository: CodeRepository): Outcome<List<CodeLabel>> =
        session.read(CodeHostProvider::issues) { api -> api.labels(repository.toCore()).map { it.toModel() } }
}

internal class CoreCodeHostReleases(private val session: CodeHostSession) : CodeHostReleases {
    override suspend fun list(repository: CodeRepository, cursor: String?): Outcome<Page<CodeRelease>> =
        session.read(CodeHostProvider::releases) { api ->
            api.list(repository.toCore(), cursor).let { page -> Page(page.items.map { item -> item.toModel() }, page.nextCursor) }
        }

    override suspend fun byTag(repository: CodeRepository, tag: String): Outcome<CodeRelease?> =
        session.read(CodeHostProvider::releases) { api -> api.byTag(repository.toCore(), tag)?.toModel() }

    override suspend fun byId(repository: CodeRepository, id: String): Outcome<CodeRelease?> =
        session.read(CodeHostProvider::releases) { api -> api.byId(repository.toCore(), id)?.toModel() }

    override suspend fun create(repository: CodeRepository, draft: CodeReleaseDraft): Outcome<CodeRelease> =
        session.write(CodeHostWrite.TAGS_AND_RELEASES, CodeHostProvider::releases) { api ->
            api.create(repository.toCore(), draft.toCore()).toModel()
        }

    override suspend fun generateNotes(repository: CodeRepository, request: CodeReleaseNotesRequest): Outcome<String> =
        session.read(CodeHostProvider::releases) { api -> api.generateNotes(repository.toCore(), request.toCore()) }

    override suspend fun milestones(repository: CodeRepository): Outcome<List<String>> =
        session.read(CodeHostProvider::releases) { api -> api.milestones(repository.toCore()) }
}

internal class CoreCodeHostFeed(private val session: CodeHostSession) : CodeHostFeed {
    override suspend fun activity(viewer: CodeHostUser, repositories: List<CodeRepository>): Outcome<List<CodeFeedEvent>> =
        session.read(CodeHostProvider::feed) { api ->
            api.activity(viewer.toCore(), repositories.map { it.toCore() }).map { it.toModel() }
        }

    override suspend fun repositoryActivity(repository: CodeRepository, since: Instant): Outcome<List<CodeActivityEvent>> =
        session.read(CodeHostProvider::feed) { api ->
            api.repositoryActivity(repository.toCore(), since.toEpochMilliseconds()).map { it.toModel() }
        }

    override suspend fun inbox(
        filter: CodeInboxFilter,
        viewer: CodeHostUser?,
        repositories: List<CodeRepository>,
    ): Outcome<List<CodeInboxItem>> =
        session.read(CodeHostProvider::feed) { api ->
            api.inbox(filter.toCore(), viewer?.toCore(), repositories.map { it.toCore() }).map { it.toModel() }
        }

    override suspend fun markRead(item: CodeInboxItem): Outcome<Unit> =
        session.write(CodeHostWrite.INBOX, CodeHostProvider::feed) { api -> api.markRead(item.toCore()) }

    override suspend fun markAllRead(): Outcome<Unit> =
        session.write(CodeHostWrite.INBOX, CodeHostProvider::feed) { api -> api.markAllRead() }

    override suspend fun mute(item: CodeInboxItem): Outcome<Unit> =
        session.write(CodeHostWrite.INBOX, CodeHostProvider::feed) { api -> api.mute(item.toCore()) }
}

internal class CoreCodeHostRepositorySettings(private val session: CodeHostSession) : CodeHostRepositorySettings {
    override suspend fun read(repository: CodeRepository): Outcome<CodeRepositorySettings> =
        session.read(CodeHostProvider::settings) { api -> api.read(repository.toCore()).toModel() }

    override suspend fun apply(repository: CodeRepository, change: CodeSettingChange): Outcome<Unit> =
        session.write(CodeHostWrite.SETTINGS, CodeHostProvider::settings) { api -> api.apply(repository.toCore(), change.toCore()) }

    override suspend fun branchRules(repository: CodeRepository, branch: String): Outcome<CodeBranchRules?> =
        session.read(CodeHostProvider::settings) { api -> api.branchRules(repository.toCore(), branch)?.toModel() }

    override suspend fun saveBranchRules(repository: CodeRepository, rules: CodeBranchRules): Outcome<CodeBranchRules> =
        session.write(CodeHostWrite.SETTINGS, CodeHostProvider::settings) { api ->
            api.saveBranchRules(repository.toCore(), rules.toCore()).toModel()
        }

    override suspend fun removeBranchRules(repository: CodeRepository, branch: String): Outcome<Unit> =
        session.write(CodeHostWrite.SETTINGS, CodeHostProvider::settings) { api -> api.removeBranchRules(repository.toCore(), branch) }
}

internal class CoreCodeHostWebhooks(private val session: CodeHostSession) : CodeHostWebhooks {
    override suspend fun list(repository: CodeRepository): Outcome<List<CodeWebhook>> =
        session.read(CodeHostProvider::webhooks) { api -> api.list(repository.toCore()).map { it.toModel() } }

    override suspend fun create(repository: CodeRepository, config: CodeWebhookConfig): Outcome<CodeWebhook> =
        session.write(CodeHostWrite.WEBHOOKS, CodeHostProvider::webhooks) { api ->
            api.create(repository.toCore(), config.toCore()).toModel()
        }

    override suspend fun update(repository: CodeRepository, webhookId: String, config: CodeWebhookConfig): Outcome<Unit> =
        session.write(CodeHostWrite.WEBHOOKS, CodeHostProvider::webhooks) { api ->
            api.update(repository.toCore(), webhookId, config.toCore())
        }

    override suspend fun updateEvents(repository: CodeRepository, webhookId: String, events: List<String>): Outcome<Unit> =
        session.write(CodeHostWrite.WEBHOOKS, CodeHostProvider::webhooks) { api ->
            api.updateEvents(repository.toCore(), webhookId, events)
        }

    override suspend fun delete(repository: CodeRepository, webhookId: String): Outcome<Unit> =
        session.write(CodeHostWrite.WEBHOOKS, CodeHostProvider::webhooks) { api -> api.delete(repository.toCore(), webhookId) }

    override suspend fun ensure(repository: CodeRepository, config: CodeWebhookConfig): Outcome<Unit> =
        session.write(CodeHostWrite.WEBHOOKS, CodeHostProvider::webhooks) { api -> api.ensure(repository.toCore(), config.toCore()) }

    override suspend fun alignEvents(repository: CodeRepository, url: String, events: List<String>): Outcome<Boolean> =
        session.write(CodeHostWrite.WEBHOOKS, CodeHostProvider::webhooks) { api -> api.alignEvents(repository.toCore(), url, events) }

    override suspend fun removeByUrl(repository: CodeRepository, url: String): Outcome<Unit> =
        session.write(CodeHostWrite.WEBHOOKS, CodeHostProvider::webhooks) { api -> api.removeByUrl(repository.toCore(), url) }

    override suspend fun target(repository: CodeRepository): Outcome<CodeWebhookTarget> =
        session.read(CodeHostProvider::webhooks) { api -> api.target(repository.toCore()).toModel() }

    override suspend fun canDeleteForProject(projectId: String): Outcome<Boolean> =
        session.read(CodeHostProvider::webhooks) { api -> api.canDeleteForProject(projectId) }

    override suspend fun ensureForProject(projectId: String, config: CodeWebhookConfig): Outcome<Unit> =
        session.write(CodeHostWrite.WEBHOOKS, CodeHostProvider::webhooks) { api -> api.ensureForProject(projectId, config.toCore()) }

    override suspend fun removeStaleForProject(projectId: String, cleanup: CodeProjectWebhookCleanup): Outcome<Int> =
        session.write(CodeHostWrite.WEBHOOKS, CodeHostProvider::webhooks) { api ->
            api.removeStaleForProject(projectId, cleanup.toCore()).toInt()
        }
}
