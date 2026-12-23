package one.zerosixteen.stackconnect.core.providers.codehosts

import io.github.r1b2ns.stackcore.codeBranchIsAuthoredBy
import io.github.r1b2ns.stackcore.codeHostCapabilities
import io.github.r1b2ns.stackcore.codeIssueFilters
import io.github.r1b2ns.stackcore.codeMergeBypassIsOffered
import io.github.r1b2ns.stackcore.codeMergeMethodTakesMessage
import io.github.r1b2ns.stackcore.codePullRequestAwaitsReviewFrom
import io.github.r1b2ns.stackcore.codeRepositoryId
import io.github.r1b2ns.stackcore.codeRepositoryIdsMatch
import io.github.r1b2ns.stackcore.codeRepositoryNamespace
import io.github.r1b2ns.stackcore.codeReviewLinePosition
import io.github.r1b2ns.stackcore.codeReviewPositionMatches
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.AppError.Refused.Reason
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.model.CodeBranch
import one.zerosixteen.stackconnect.core.model.CodeCommit
import one.zerosixteen.stackconnect.core.model.CodeDiffLine
import one.zerosixteen.stackconnect.core.model.CodeDiffLineKind
import one.zerosixteen.stackconnect.core.model.CodeFileChange
import one.zerosixteen.stackconnect.core.model.CodeFileChangeKind
import one.zerosixteen.stackconnect.core.model.CodeHostCredentials
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeHostUser
import one.zerosixteen.stackconnect.core.model.CodeIssue
import one.zerosixteen.stackconnect.core.model.CodeIssueFilter
import one.zerosixteen.stackconnect.core.model.CodeIssueState
import one.zerosixteen.stackconnect.core.model.CodeMergeBlock
import one.zerosixteen.stackconnect.core.model.CodeMergeMethod
import one.zerosixteen.stackconnect.core.model.CodeMergeability
import one.zerosixteen.stackconnect.core.model.CodePipelineConclusion
import one.zerosixteen.stackconnect.core.model.CodePipelineJob
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodePipelineState
import one.zerosixteen.stackconnect.core.model.CodePipelineStatus
import one.zerosixteen.stackconnect.core.model.CodePullRequest
import one.zerosixteen.stackconnect.core.model.CodePullRequestDetail
import one.zerosixteen.stackconnect.core.model.CodePullRequestState
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeRepositoryVisibility
import one.zerosixteen.stackconnect.core.model.CodeRunJobCount
import one.zerosixteen.stackconnect.core.model.CodeTagNameIssue
import one.zerosixteen.stackconnect.core.model.CodeTaskListSegment
import one.zerosixteen.stackconnect.core.model.CodeTaskProgress
import one.zerosixteen.stackconnect.core.model.CodeWebhookAlert
import one.zerosixteen.stackconnect.core.model.CodeWorkflowInput
import one.zerosixteen.stackconnect.core.model.CodeWorkflowInputKind
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.providers.CoreConnectionDependencies
import one.zerosixteen.stackconnect.core.providers.CoreConnectionFactory
import one.zerosixteen.stackconnect.core.providers.RustCoreConnector
import one.zerosixteen.stackconnect.core.providers.appstore.AppleSessionStatus
import one.zerosixteen.stackconnect.core.providers.codehosts.core.CoreCodeHostRules
import one.zerosixteen.stackconnect.core.providers.codehosts.core.toCore
import one.zerosixteen.stackconnect.core.providers.codehosts.core.toModel
import one.zerosixteen.stackconnect.core.providers.google.NoGoogleSignIn
import one.zerosixteen.stackconnect.core.rustcore.AppleSessionStore
import one.zerosixteen.stackconnect.core.testing.FakeConnectivity
import one.zerosixteen.stackconnect.core.testing.FakePreferenceStore
import one.zerosixteen.stackconnect.core.testing.FakeSecretStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

/** What the app answers by itself against what the core answers, and the rules only the core has. */
class CodeHostCoreRulesTest {
    private val hosts = CodeHostKind.entries - CodeHostKind.UNKNOWN
    private val rules = CoreCodeHostRules(Dispatchers.Default)
    private val dana = CodeHostUser("dana", "Dana Reyes", "GUID-1")

    @Test
    fun theTableOfCapabilitiesIsTheOneOfTheCore() {
        for (host in hosts) assertEquals(codeHostCapabilities(host.toCore()).map { it.toModel() }.toSet(), host.capabilities)
    }

    @Test
    fun theIssueFiltersAreThoseOfTheCore() {
        for (host in hosts) assertEquals(codeIssueFilters(host.toCore()).map { it.toModel() }, host.issueFilters)
    }

    @Test
    fun aMergeBypassIsOfferedAsInTheCore() {
        val blocks = listOf(
            CodeMergeBlock.NotOpen,
            CodeMergeBlock.Draft,
            CodeMergeBlock.Conflicts,
            CodeMergeBlock.ChecksFailing,
            CodeMergeBlock.ChecksPending,
            CodeMergeBlock.ApprovalsMissing(1),
            CodeMergeBlock.ChangesRequested,
            CodeMergeBlock.BehindTarget,
            CodeMergeBlock.UnresolvedThreads,
            CodeMergeBlock.Policy("p"),
            CodeMergeBlock.Other("blocked"),
            CodeMergeBlock.Other("rejectedByPolicy"),
            CodeMergeBlock.Other(null),
        )
        val sets = blocks.map(::listOf) + listOf(emptyList(), listOf(CodeMergeBlock.ChecksFailing, CodeMergeBlock.Conflicts))
        var offered = 0
        for (host in hosts) {
            for (set in sets) {
                for (canBypass in listOf(true, false)) {
                    val detail = CodePullRequestDetail(
                        1,
                        "T",
                        "",
                        state = CodePullRequestState.OPEN,
                        sourceBranch = "a",
                        targetBranch = "b",
                        mergeability = CodeMergeability(set),
                        viewerCanBypassRules = canBypass,
                    )
                    val expected = codeMergeBypassIsOffered(host.toCore(), detail.toCore())
                    assertEquals(expected, detail.offersMergeBypass(host), "$host $set $canBypass")
                    if (expected) offered++
                    assertFalse(detail.copy(state = CodePullRequestState.DRAFT).offersMergeBypass(host))
                }
            }
        }
        assertTrue(offered > 0)
    }

    @Test
    fun peopleAndRepositoriesMatchAsInTheCore() {
        for (name in listOf("DANA", "dana reyes", "guid-1", "kim", "")) {
            val branch = CodeBranch("b", lastCommitAuthor = name)
            assertEquals(codeBranchIsAuthoredBy(branch.toCoreForTest(), dana.toCore()), branch.isAuthoredBy(dana), name)
            val pullRequest = CodePullRequest(1, "T", requestedReviewers = listOf(name))
            assertEquals(codePullRequestAwaitsReviewFrom(pullRequest.toCore(), dana.toCore()), pullRequest.awaitsReviewFrom(dana), name)
        }
        val ids = listOf("github:a/B", "github:a/b", "azureDevOps:P/r", "azureDevOps:p/R")
        for (a in ids) for (b in ids) assertEquals(codeRepositoryIdsMatch(a, b), codeRepositoryIdsMatch(first = a, second = b))
        for (path in listOf("northwind/skylight", "group/sub/app", "alone", "/a/b/")) {
            val repository = CodeRepository(CodeHostKind.GITLAB, "1", path, "n", visibility = CodeRepositoryVisibility.PUBLIC)
            assertEquals(codeRepositoryNamespace(path), repository.namespace)
            assertEquals(codeRepositoryId(repository.host.toCore(), path), repository.id)
        }
        for (method in CodeMergeMethod.entries) assertEquals(codeMergeMethodTakesMessage(method.toCore()), method.takesMessage)
    }

    private fun CodeBranch.toCoreForTest() = io.github.r1b2ns.stackcore.CodeBranch(
        name,
        null,
        false,
        false,
        lastCommitAuthor,
        lastCommitAuthorLogin,
        null,
        null,
        null,
        null,
        null,
    )

    @Test
    fun commentsSitOnTheLinesOfTheCore() {
        val file = CodeFileChange("a.kt", "b.kt", CodeFileChangeKind.RENAMED)
        val lines = listOf(
            CodeDiffLine(CodeDiffLineKind.CONTEXT, 4, 5, "x"),
            CodeDiffLine(CodeDiffLineKind.ADDED, null, 5, "x"),
            CodeDiffLine(CodeDiffLineKind.REMOVED, 5, null, "x"),
            CodeDiffLine(CodeDiffLineKind.ADDED, null, null, "x"),
        )
        for (line in lines) {
            val position = line.reviewPosition(file)
            assertEquals(codeReviewLinePosition(line.toCoreForTest(), file.toCore())?.toModel(), position)
            for (other in lines) {
                if (position == null) continue
                assertEquals(codeReviewPositionMatches(position.toCore(), other.toCoreForTest(), "a.kt"), position.matches(other, "a.kt"))
                assertFalse(position.matches(other, "b.kt"))
            }
        }
    }

    private fun CodeDiffLine.toCoreForTest() = io.github.r1b2ns.stackcore.CodeDiffLine(
        io.github.r1b2ns.stackcore.CodeDiffLineKind
            .valueOf(kind.name),
        oldNumber?.toUInt(),
        newNumber?.toUInt(),
        text,
    )

    @Test
    fun runsAreSummedUpByTheCore() = runTest {
        val run =
            CodePipelineRun("1", state = CodePipelineState.COMPLETED, conclusion = CodePipelineConclusion.FAILED, rawStatus = "failure")
        val jobs = listOf(CodePipelineConclusion.SUCCEEDED, CodePipelineConclusion.FAILED).mapIndexed { index, conclusion ->
            CodePipelineJob("$index", "1", "job $index", state = CodePipelineState.COMPLETED, conclusion = conclusion, rawStatus = "x")
        }
        assertEquals(CodeRunJobCount.Failed(1, 2), rules.runOverview(run, jobs).jobCount)
        val now = Instant.fromEpochMilliseconds(9)
        val progress = rules.runProgress(run, jobs, now)
        assertEquals(listOf(2, now, false), listOf(progress.segments.size, progress.fetchedAt, progress.isStages))
        assertEquals(CodePipelineStatus.FAILED, rules.combinedStatus(listOf(CodePipelineStatus.SUCCEEDED, CodePipelineStatus.FAILED)))
        assertNull(rules.combinedStatus(emptyList()))
    }

    @Test
    fun tagsNotesAndTasksComeFromTheCore() = runTest {
        assertEquals(CodeTagNameIssue.EXISTS, rules.tagNameIssue("v1.0.0", listOf("v1.0.0")))
        assertEquals(CodeTagNameIssue.EMPTY, rules.tagNameIssue("", emptyList()))
        assertNull(rules.tagNameIssue("v1.0.1", listOf("v1.0.0")))
        assertEquals(listOf("v1.0.1", "v1.1.0", "v2.0.0"), rules.versionSuggestions(listOf("v1.0.0")).suggestions.map { it.name })
        assertEquals("v1.0.0", rules.previousTag("v1.1.0", listOf("v1.1.0", "v1.0.0")))
        assertTrue("Fix the crash" in rules.releaseNotes(listOf(CodeCommit("abc", "Fix the crash")), "v1.0.0"))

        val body = "Intro\n\n- [ ] one\n- [x] two"
        assertEquals(CodeTaskProgress(1, 2), rules.taskProgress(body))
        assertEquals(2, rules.taskSegments(body).count { it is CodeTaskListSegment.Task })
        assertEquals("Intro\n\n- [x] one\n- [x] two", rules.togglingTask(body, 0))
        assertNull(rules.togglingTask(body, 5))
        assertEquals(1, rules.unifiedDiff("@@ -1 +1 @@\n-a\n+b").hunks.size)
    }

    @Test
    fun issuesInputsAndWebhooksComeFromTheCore() = runTest {
        val issue = CodeIssue(1, "Crash", CodeIssueState.OPEN, author = "dana")
        assertTrue(rules.issueMatches(issue, CodeIssueFilter.MINE, dana))
        assertFalse(rules.issueMatches(issue, CodeIssueFilter.CLOSED, dana))
        val input = CodeWorkflowInput("n", kind = CodeWorkflowInputKind.NUMBER)
        assertTrue(rules.inputAccepts(input, "3"))
        assertFalse(rules.inputAccepts(input, "three"))
        val events = rules.webhookEvents(CodeHostKind.GITHUB, listOf(CodeWebhookAlert.RELEASE))
        assertTrue(events.isNotEmpty())
        assertTrue(rules.isWebhookUpToDate(events, events))
        assertFalse(rules.isWebhookUpToDate(emptyList(), events))
    }

    @Test
    fun theRealCoreConnectsToGitHubAndRefusesTheOthersForNow() = runTest {
        val secrets = FakeSecretStore()
        val dependencies = CoreConnectionDependencies(
            RustCoreConnector({ null }),
            FakeConnectivity(),
            AppleSessionStore(secrets),
            AppleSessionStatus(FakePreferenceStore()),
            NoGoogleSignIn,
            Dispatchers.Default,
        )
        val factory = CoreConnectionFactory(dependencies)

        // The token would be sent to it, so an address without TLS is refused before any request.
        val insecure = factory.codeHost(CodeHostCredentials(CodeHostKind.GITHUB, "fictional", instanceUrl = "http://example.com"))
        assertIs<AppError.Unauthorized>(insecure.currentUser().errorOrNull())
        val gitlab = factory.codeHost(CodeHostCredentials(CodeHostKind.GITLAB, "fictional", instanceUrl = "https://git.example.com"))
        assertEquals(Reason.HOST_NOT_AVAILABLE, assertIs<AppError.Refused>(gitlab.currentUser().errorOrNull()).reason)
    }
}
