package one.zerosixteen.stackconnect.core.providers.codehosts

import one.zerosixteen.stackconnect.core.model.CodeBranchRules
import one.zerosixteen.stackconnect.core.model.CodeCommit
import one.zerosixteen.stackconnect.core.model.CodeCommitDetail
import one.zerosixteen.stackconnect.core.model.CodeFeedTarget
import one.zerosixteen.stackconnect.core.model.CodeFileChange
import one.zerosixteen.stackconnect.core.model.CodeFileChangeKind
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeHostSettings
import one.zerosixteen.stackconnect.core.model.CodeHostUser
import one.zerosixteen.stackconnect.core.model.CodeInboxItem
import one.zerosixteen.stackconnect.core.model.CodeInboxReason
import one.zerosixteen.stackconnect.core.model.CodeInboxSubjectKind
import one.zerosixteen.stackconnect.core.model.CodeIssue
import one.zerosixteen.stackconnect.core.model.CodeIssueReference
import one.zerosixteen.stackconnect.core.model.CodeIssueState
import one.zerosixteen.stackconnect.core.model.CodeLabel
import one.zerosixteen.stackconnect.core.model.CodeMergeBlock
import one.zerosixteen.stackconnect.core.model.CodeMergeMethod
import one.zerosixteen.stackconnect.core.model.CodeMergeability
import one.zerosixteen.stackconnect.core.model.CodePipelineConclusion
import one.zerosixteen.stackconnect.core.model.CodePipelineJob
import one.zerosixteen.stackconnect.core.model.CodePipelineJobHold
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodePipelineState
import one.zerosixteen.stackconnect.core.model.CodePipelineStatus
import one.zerosixteen.stackconnect.core.model.CodePipelineStep
import one.zerosixteen.stackconnect.core.model.CodePipelineTrigger
import one.zerosixteen.stackconnect.core.model.CodePullRequest
import one.zerosixteen.stackconnect.core.model.CodePullRequestClosure
import one.zerosixteen.stackconnect.core.model.CodePullRequestDetail
import one.zerosixteen.stackconnect.core.model.CodePullRequestState
import one.zerosixteen.stackconnect.core.model.CodePushReference
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeRepositorySettings
import one.zerosixteen.stackconnect.core.model.CodeRepositoryVisibility
import one.zerosixteen.stackconnect.core.model.CodeReviewComment
import one.zerosixteen.stackconnect.core.model.CodeReviewLinePosition
import one.zerosixteen.stackconnect.core.model.CodeReviewLineSide
import one.zerosixteen.stackconnect.core.model.CodeReviewThread
import one.zerosixteen.stackconnect.core.model.CodeReviewThreadKind
import one.zerosixteen.stackconnect.core.model.CodeReviewVerdict
import one.zerosixteen.stackconnect.core.model.CodeSettingFlag
import one.zerosixteen.stackconnect.core.model.CodeSettingFlagValue
import one.zerosixteen.stackconnect.core.model.CodeSettingsAccess
import one.zerosixteen.stackconnect.core.model.CodeTaskProgress
import one.zerosixteen.stackconnect.core.model.CodeWebhookConfig
import one.zerosixteen.stackconnect.core.model.CodeWorkItemFields
import one.zerosixteen.stackconnect.core.model.CodeWorkflow
import one.zerosixteen.stackconnect.core.model.CodeWorkflowInput
import one.zerosixteen.stackconnect.core.model.CodeWorkflowInputKind
import one.zerosixteen.stackconnect.core.model.GitHubBranchProtection
import one.zerosixteen.stackconnect.core.model.GitHubMergeMessage
import one.zerosixteen.stackconnect.core.model.GitHubMergeSettings
import one.zerosixteen.stackconnect.core.model.GitHubMergeTitle
import one.zerosixteen.stackconnect.core.model.GitHubPushRestrictions
import one.zerosixteen.stackconnect.core.model.GitHubSettings
import one.zerosixteen.stackconnect.core.model.GitHubSquashMessage
import one.zerosixteen.stackconnect.core.model.GitHubSquashTitle
import one.zerosixteen.stackconnect.core.providers.codehosts.core.toCore
import one.zerosixteen.stackconnect.core.providers.codehosts.core.toCoreOrNull
import one.zerosixteen.stackconnect.core.providers.codehosts.core.toModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.time.Instant
import io.github.r1b2ns.stackcore.CodeActivityEvent as CoreActivityEvent
import io.github.r1b2ns.stackcore.CodeActivityKind as CoreActivityKind
import io.github.r1b2ns.stackcore.CodeComment as CoreComment
import io.github.r1b2ns.stackcore.CodeJobState as CoreJobState
import io.github.r1b2ns.stackcore.CodePipelineStatus as CoreStatus
import io.github.r1b2ns.stackcore.CodeRunProgress as CoreRunProgress
import io.github.r1b2ns.stackcore.CodeRunSegment as CoreRunSegment
import io.github.r1b2ns.stackcore.CodeTag as CoreTag

/** What goes to the core and comes back is what the app had: a value lost on the way would fail here. */
class CodeHostMappersTest {
    private val day = Instant.parse("2026-01-02T03:04:05Z")
    private val repository = CodeRepository(
        CodeHostKind.GITHUB,
        "42",
        "northwind/skylight",
        "skylight",
        "main",
        "https://example.com/northwind/skylight",
        CodeRepositoryVisibility.INTERNAL,
        day,
        "An app",
    )
    private val file = CodeFileChange("a.kt", "b.kt", CodeFileChangeKind.RENAMED, 3, 2, "@@ -1 +1 @@", true, true, "o1", "o0", 9)
    private val position = CodeReviewLinePosition("a.kt", "b.kt", 4, 5, CodeReviewLineSide.NEW)

    @Test
    fun storedTypesSurviveTheTrip() {
        assertEquals(repository, repository.toCore().toModel())
        val user = CodeHostUser("dana", "Dana Reyes", "guid")
        assertEquals(user, user.toCore().toModel())
        val pullRequest = CodePullRequest(
            7,
            "Title",
            "dana",
            day,
            "https://example.com/7",
            true,
            "feature",
            "main",
            listOf("kim"),
            "abc",
            CodePullRequestClosure.MERGED,
            day,
        )
        assertEquals(pullRequest, pullRequest.toCore().toModel())
        assertEquals(position, position.toCore().toModel())
    }

    @Test
    fun aRunKeepsItsStateAndItsConclusion() {
        for (status in CodePipelineStatus.entries) {
            val core = status.toCore()
            assertEquals(status, core.toModel())
            val run = coreRun(core).toModel()
            assertEquals(status, CodePipelineStatus.of(run.state, run.conclusion))
            assertEquals(core, run.toCore().status)
            assertEquals(run.state == CodePipelineState.COMPLETED, run.conclusion != null)
        }
        // A cache written by another version can lack the conclusion.
        assertEquals(CodePipelineStatus.NEUTRAL, CodePipelineStatus.of(CodePipelineState.COMPLETED, null))
    }

    private fun coreRun(status: CoreStatus) = run.toCore().copy(status = status)

    private val run = CodePipelineRun(
        "1",
        "Tests",
        "main",
        "abc",
        CodePipelineState.COMPLETED,
        CodePipelineConclusion.FAILED,
        "failure",
        day,
        day,
        "https://example.com/1",
        "w1",
        "Fix",
        "dana",
        "12",
        CodePipelineTrigger.PULL_REQUEST,
        7,
        ".github/workflows/ci.yml",
    )

    @Test
    fun jobsAndWorkflowsSurviveTheTrip() {
        assertEquals(run, run.toCore().toModel())
        val step = CodePipelineStep(2, "Build", CodePipelineState.RUNNING, null, "log", listOf("broken"))
        val job = CodePipelineJob(
            "j",
            "1",
            "build",
            "Build",
            CodePipelineState.QUEUED,
            null,
            "waiting",
            day,
            day,
            "https://example.com/j",
            listOf(step),
            true,
            CodePipelineJobHold.MANUAL_APPROVAL,
            listOf("lint"),
            true,
            3,
        )
        assertEquals(job, job.toCore().toModel())
        assertNull(
            job
                .copy(waitsFor = null)
                .toCore()
                .toModel()
                .waitsFor,
        )
        val input = CodeWorkflowInput("level", "How much", CodeWorkflowInputKind.CHOICE, "low", listOf("low", "high"), true)
        val workflow = CodeWorkflow("w", "Deploy", "deploy.yml", listOf(input), "https://example.com/w", true)
        assertEquals(workflow, workflow.toCore().toModel())
    }

    @Test
    fun reviewsSurviveTheTrip() {
        val blocks = listOf(
            CodeMergeBlock.NotOpen,
            CodeMergeBlock.Draft,
            CodeMergeBlock.Conflicts,
            CodeMergeBlock.ChecksFailing,
            CodeMergeBlock.ChecksPending,
            CodeMergeBlock.ApprovalsMissing(2),
            CodeMergeBlock.ChangesRequested,
            CodeMergeBlock.BehindTarget,
            CodeMergeBlock.UnresolvedThreads,
            CodeMergeBlock.Policy("Two reviewers"),
            CodeMergeBlock.Other("blocked"),
        )
        val detail = CodePullRequestDetail(
            7,
            "Title",
            "Body",
            "dana",
            "Dana",
            CodePullRequestState.DRAFT,
            "feature",
            "main",
            "head",
            "base",
            "start",
            5,
            day,
            "https://example.com/7",
            true,
            CodeMergeability(blocks, true),
            CodeMergeMethod.entries,
            CodeMergeMethod.SQUASH,
            true,
            4,
            10,
            2,
            true,
            true,
        )
        assertEquals(detail, detail.toCore().toModel())
        for (state in CodePullRequestState.entries) {
            assertEquals(
                state,
                detail
                    .copy(state = state)
                    .toCore()
                    .toModel()
                    .state,
            )
        }
        val comments = CodeReviewVerdict.entries.map { CodeReviewComment("c", "dana", "Hi", day, it, true) }
        for (kind in CodeReviewThreadKind.entries) {
            val thread = CodeReviewThread("t", kind, position, comments, false, true, true)
            assertEquals(thread, thread.toCore().toModel())
        }
    }

    @Test
    fun commitsAndIssuesSurviveTheTrip() {
        val files = CodeFileChangeKind.entries.map { file.copy(kind = it) }
        val commit =
            CodeCommitDetail(
                CodeCommit("abc", "Fix", "Dana", day, "https://example.com/abc"),
                "Fix\n\nMore",
                "dana",
                "d@example.com",
                listOf("p"),
                files,
                true,
            )
        assertEquals(commit, commit.toCore().toModel())
        val issue = CodeIssue(
            3,
            "Crash",
            CodeIssueState.CLOSED,
            null,
            "dana",
            listOf(CodeLabel("bug", "d73a4a")),
            listOf("kim"),
            day,
            day,
            day,
            2,
            "- [x] a",
            CodeTaskProgress(1, 2),
            listOf(CodeIssueReference(4, "Part", CodeIssueState.OPEN, "https://example.com/4")),
            CodeTaskProgress(0, 1),
            "https://example.com/3",
            CodeWorkItemFields("Bug", "Active", "App", "Sprint 1"),
        )
        assertEquals(issue, issue.toCore().toModel())
    }

    @Test
    fun anInboxItemKeepsWhereItOpens() {
        val push = CodePushReference("main", "a", "b", "9", "dana", day, 3)
        val targets = listOf(
            CodeFeedTarget.PullRequest(7, "c", true),
            CodeFeedTarget.Issue(3, "c"),
            CodeFeedTarget.Release("v1", "9"),
            CodeFeedTarget.Push(push),
            CodeFeedTarget.Run("1", "2"),
            CodeFeedTarget.Commit("abc"),
            CodeFeedTarget.Repository("northwind/skylight"),
            CodeFeedTarget.Web("https://example.com"),
        )
        for ((index, target) in targets.withIndex()) {
            val reason = CodeInboxReason.entries[index]
            val item =
                CodeInboxItem(
                    "1",
                    "northwind/skylight",
                    "T",
                    reason,
                    true,
                    CodeInboxSubjectKind.RUN,
                    true,
                    day,
                    target,
                    "https://example.com",
                    true,
                )
            assertEquals(item, item.toCore().toModel())
        }
    }

    @Test
    fun settingsSurviveTheTrip() {
        val protection = GitHubBranchProtection(
            "main",
            true,
            2,
            true,
            true,
            true,
            listOf("build"),
            true,
            true,
            true,
            true,
            true,
            true,
            GitHubPushRestrictions(listOf("dana"), listOf("core"), listOf("bot")),
        )
        val merge = GitHubMergeSettings(
            true,
            true,
            true,
            GitHubSquashTitle.COMMIT_OR_PULL_REQUEST_TITLE,
            GitHubSquashMessage.COMMIT_MESSAGES,
            GitHubMergeTitle.MERGE_MESSAGE,
            GitHubMergeMessage.PULL_REQUEST_TITLE,
        )
        val settings = CodeRepositorySettings(
            "skylight",
            "An app",
            "https://example.com",
            listOf("android"),
            "main",
            CodeRepositoryVisibility.PRIVATE,
            true,
            "Admin",
            CodeSettingsAccess.CAN_EDIT,
            emptyList(),
            true,
            CodeSettingFlag.entries.map { CodeSettingFlagValue(it, true) },
            CodeHostSettings.GitHub(GitHubSettings(merge, true, 2, protection, true)),
        )
        assertEquals(settings, settings.toCore().toModel())
        assertEquals<CodeBranchRules>(CodeBranchRules.GitHub(protection), CodeBranchRules.GitHub(protection).toCore().toModel())
    }

    @Test
    fun whatOnlyComesFromTheCoreIsRead() {
        val tag = CoreTag("v1", "abc", day.toEpochMilliseconds(), "Release", "Dana", "Notes", true, "https://example.com/v1").toModel()
        assertEquals(
            listOf("v1", "abc", day, "Release", "Dana", "Notes", true),
            with(tag) {
                listOf(name, commitSha, date, commitTitle, commitAuthor, message, hasRelease)
            },
        )
        val comment = CoreComment("c", 7, "dana", "Hi", "a.kt", 3u, day.toEpochMilliseconds(), null).toModel()
        assertEquals(listOf<Any?>(7, 3, day), listOf(comment.pullRequestNumber, comment.line, comment.createdAt))
        for (kind in CoreActivityKind.entries) {
            val event = CoreActivityEvent("e", kind, "dana", "main", "T", 7, day.toEpochMilliseconds(), null, 2u).toModel()
            assertEquals(
                listOf<Any?>(kind.name, "main", 7, 2, day),
                listOf(event.kind.name, event.ref, event.number, event.commitCount, event.date),
            )
        }
        val segments = CoreJobState.entries.map { CoreRunSegment("s", it, "j", 2u) }
        val progress = CoreRunProgress("1", segments, true, 0u, false).toModel(day)
        assertEquals(CoreJobState.entries.map { it.name }, progress.segments.map { it.state.name })
        assertEquals(day, progress.fetchedAt)
    }

    @Test
    fun anUnknownHostHasNoCounterpart() {
        assertNull(CodeHostKind.UNKNOWN.toCoreOrNull())
        for (host in CodeHostKind.entries - CodeHostKind.UNKNOWN) assertEquals(host, host.toCore().toModel())
    }

    @Test
    fun theSecretOfAWebhookIsNeverPrinted() {
        assertFalse("s3cret" in CodeWebhookConfig("https://example.com", "s3cret", listOf("push")).toString())
    }
}
