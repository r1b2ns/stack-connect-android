package one.zerosixteen.stackconnect.core.fakedata

import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.catalog.activity
import one.zerosixteen.stackconnect.core.catalog.body
import one.zerosixteen.stackconnect.core.catalog.text
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.AppError.Refused.Reason
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.map
import one.zerosixteen.stackconnect.core.fakedata.backend.find
import one.zerosixteen.stackconnect.core.fakedata.backend.refusal
import one.zerosixteen.stackconnect.core.model.CodeBranchRules
import one.zerosixteen.stackconnect.core.model.CodeDeploymentDecision
import one.zerosixteen.stackconnect.core.model.CodeFileBody
import one.zerosixteen.stackconnect.core.model.CodeFileChangeKind
import one.zerosixteen.stackconnect.core.model.CodeForkDestinationKind
import one.zerosixteen.stackconnect.core.model.CodeForkReadiness
import one.zerosixteen.stackconnect.core.model.CodeForkRequest
import one.zerosixteen.stackconnect.core.model.CodeHostCredentials
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeHostUser
import one.zerosixteen.stackconnect.core.model.CodeHostWriteAccess
import one.zerosixteen.stackconnect.core.model.CodeInboxFilter
import one.zerosixteen.stackconnect.core.model.CodeIssueDraft
import one.zerosixteen.stackconnect.core.model.CodeIssueEdit
import one.zerosixteen.stackconnect.core.model.CodeIssueFilter
import one.zerosixteen.stackconnect.core.model.CodeIssueState
import one.zerosixteen.stackconnect.core.model.CodeMergeMethod
import one.zerosixteen.stackconnect.core.model.CodeMergeOptions
import one.zerosixteen.stackconnect.core.model.CodePipelineStatus
import one.zerosixteen.stackconnect.core.model.CodeRef
import one.zerosixteen.stackconnect.core.model.CodeRefKind
import one.zerosixteen.stackconnect.core.model.CodeReleaseDraft
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeRepositorySearchSort
import one.zerosixteen.stackconnect.core.model.CodeReviewDraftComment
import one.zerosixteen.stackconnect.core.model.CodeReviewSubmission
import one.zerosixteen.stackconnect.core.model.CodeReviewSubmissionVerdict
import one.zerosixteen.stackconnect.core.model.CodeReviewThreadKind
import one.zerosixteen.stackconnect.core.model.CodeReviewVerdict
import one.zerosixteen.stackconnect.core.model.CodeRunFilter
import one.zerosixteen.stackconnect.core.model.CodeRunStatusFilter
import one.zerosixteen.stackconnect.core.model.CodeSettingChange
import one.zerosixteen.stackconnect.core.model.CodeSettingFlag
import one.zerosixteen.stackconnect.core.model.CodeTagDraft
import one.zerosixteen.stackconnect.core.model.CodeWebhookConfig
import one.zerosixteen.stackconnect.core.model.codeHost
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.model.isLive
import one.zerosixteen.stackconnect.core.model.pipelineStatus
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostCapability
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostConnection
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostWrite
import one.zerosixteen.stackconnect.core.providers.codehosts.capabilities
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days

class FakeCodeHostTest {
    private val demo = FakeConnections()
    private val hosts = listOf(CodeHostKind.GITHUB, CodeHostKind.GITLAB, CodeHostKind.AZURE_DEV_OPS)

    private fun open(host: CodeHostKind, token: String = "typed in the demo") =
        demo.factory.codeHost(CodeHostCredentials(host = host, token = token, organization = "northwind"))

    private suspend fun CodeHostConnection.repository(name: String): CodeRepository = repositories.list().value.first { it.fullPath.endsWith(name) }

    private val Outcome<*>.reason: Reason? get() = (errorOrNull() as? AppError.Refused)?.reason

    @Test
    fun everyHostFillsEveryScreen() = runTest {
        for (host in hosts) {
            val connection = open(host)
            val viewer = connection.currentUser().value
            val all = connection.repositories.list().value
            assertTrue(all.isNotEmpty() && all.all { it.host == host })
            for (repository in all) checkEveryScreen(connection, repository, viewer)
            assertTrue(
                connection.feed
                    .inbox(CodeInboxFilter.ALL, viewer, all)
                    .value
                    .isNotEmpty(),
            )
        }
    }

    private suspend fun checkEveryScreen(connection: CodeHostConnection, repository: CodeRepository, viewer: CodeHostUser) {
        val main = CodeRef(assertNotNull(repository.defaultBranch), CodeRefKind.BRANCH)
        val branches = connection.history.branches(repository).value
        assertEquals(main.name, branches.first().name)
        val commit = connection.history
            .commits(repository, main)
            .value.items
            .first()
        val detail = connection.history.commit(repository, commit.sha).value
        assertTrue(
            connection.history
                .commitFileDiff(repository, detail, detail.files.first())
                .value.hunks
                .isNotEmpty(),
        )
        assertTrue(
            connection.contents
                .directory(repository, "", main)
                .value
                .isNotEmpty(),
        )
        assertNotNull(connection.contents.readme(repository).value)
        assertTrue(
            connection.pipelines
                .workflows(repository, main)
                .value
                .isNotEmpty(),
        )
        assertTrue(
            connection.pullRequests
                .recentlyClosed(repository)
                .value
                .isNotEmpty(),
        )
        assertTrue(
            connection.issues
                .list(repository, CodeIssueFilter.OPEN, viewer)
                .value.items
                .isNotEmpty(),
        )
        assertTrue(
            connection.webhooks
                .list(repository)
                .value
                .isNotEmpty(),
        )
    }

    @Test
    fun whatAHostLacksIsUnsupported() = runTest {
        val azure = open(CodeHostKind.AZURE_DEV_OPS)
        val repository = azure.repositories
            .list()
            .value
            .first()
        assertFalse(CodeHostCapability.RELEASES in azure.capabilities)
        val answers = listOf(
            azure.repositories.extras(repository),
            azure.repositories.starred(),
            azure.repositories.search("map", CodeRepositorySearchSort.BEST_MATCH),
            azure.releases.list(repository),
            azure.feed.activity(azure.currentUser().value, listOf(repository)),
            azure.feed.markAllRead(),
            open(CodeHostKind.GITLAB).let {
                it.deployments.pending(
                    it.repositories
                        .list()
                        .value
                        .first(),
                    "1",
                )
            },
        )
        answers.forEach { assertIs<AppError.Unsupported>(it.errorOrNull(), "$it") }
    }

    @Test
    fun aBadTokenAndOneThatOnlyReads() = runTest {
        assertIs<AppError.Unauthorized>(open(CodeHostKind.GITHUB, "fake-invalid").currentUser().errorOrNull())

        val reader = open(CodeHostKind.GITHUB, "fake-read-only")
        val repository = reader.repository("trailhead-ios")
        assertEquals(CodeHostWriteAccess.READ_ONLY, reader.repositories.writeAccess(repository))
        assertIs<AppError.Forbidden>(reader.issues.addComment(repository, 60, "Hello").errorOrNull())
        assertEquals(setOf(CodeHostWrite.ISSUES), reader.deniedWrites.value)
        assertEquals(
            2,
            reader.issues
                .comments(repository, 60)
                .value.size,
        )
    }

    @Test
    fun filesAreATree() = runTest {
        val connection = open(CodeHostKind.GITHUB)
        val repository = connection.repository("trailhead-ios")
        val main = CodeRef("main", CodeRefKind.BRANCH)
        assertEquals(
            listOf("docs", "Resources", "Trailhead", ".gitignore", "LICENSE", "README.md"),
            connection.contents
                .directory(repository, "", main)
                .value
                .map { it.name },
        )
        assertEquals(
            listOf("route", "MapScreen.swift", "TileCache.swift", "TileStore.swift"),
            connection.contents
                .directory(repository, "Trailhead/Map", main)
                .value
                .map { it.name },
        )
        val source = connection.contents.file(repository, "Trailhead/Map/MapScreen.swift", main).value
        assertTrue("maxRegions" in assertIs<CodeFileBody.Text>(source.body).text)
        assertEquals(
            CodeFileBody.Binary,
            connection.contents
                .file(repository, "docs/images/banner.png", main)
                .value.body,
        )
        val png = connection.contents.fileBytes(repository, "docs/images/banner.png", main).value
        assertContentEquals("PNG".encodeToByteArray(), png.copyOfRange(1, 4))
        assertIs<AppError.NotFound>(connection.contents.file(repository, "nothing.txt", main).errorOrNull())
        assertIs<AppError.NotFound>(connection.contents.directory(repository, "nothing", main).errorOrNull())
    }

    @Test
    fun aRepositoryOfSomebodyElseOpensAndTakesNoTag() = runTest {
        val connection = open(CodeHostKind.GITHUB)
        val other = connection.repositories.find("contoso/map-kit").value
        val branch = connection.history
            .branches(other)
            .value
            .first()
        assertTrue(
            connection.contents
                .directory(other, "", CodeRef(branch.name, CodeRefKind.BRANCH))
                .value
                .isNotEmpty(),
        )
        assertIs<AppError.Forbidden>(connection.history.createTag(other, CodeTagDraft("v9.0.0", branch.commitSha.orEmpty())).errorOrNull())
    }

    @Test
    fun aForkInAzureGoesToAnotherProject() = runTest {
        val connection = open(CodeHostKind.AZURE_DEV_OPS)
        val source = connection.repositories
            .list()
            .value
            .first()
        val places = connection.repositories.forkDestinations(source).value
        assertTrue(places.all { it.kind == CodeForkDestinationKind.PROJECT } && places.count { it.isSource } == 1)
        val fork = connection.repositories.fork(source, CodeForkRequest(places.last().id, "copy", defaultBranchOnly = false)).value
        assertEquals("northwind/${places.last().id}/copy", fork.fullPath)
        assertEquals(CodeForkReadiness.Creating, connection.repositories.forkReadiness(fork).value)
        assertIs<CodeForkReadiness.Ready>(connection.repositories.forkReadiness(fork).value)
    }

    @Test
    fun commitsComeInPagesAndStartAtATag() = runTest {
        val connection = open(CodeHostKind.GITHUB)
        val repository = connection.repository("trailhead-ios")
        val main = CodeRef("main", CodeRefKind.BRANCH)
        val first = connection.history.commits(repository, main).value
        val second = connection.history.commits(repository, main, assertNotNull(first.nextPageToken)).value
        val third = connection.history.commits(repository, main, assertNotNull(second.nextPageToken)).value
        assertEquals(30 to null, first.items.size to third.nextPageToken)
        assertEquals(74, (first.items + second.items + third.items).distinctBy { it.sha }.size)

        val tag = connection.history
            .tags(repository, withDetails = true)
            .value
            .first { it.name == "v3.0.2" }
        assertEquals(
            tag.commitSha,
            connection.history
                .commits(repository, CodeRef(tag.name, CodeRefKind.TAG))
                .value.items
                .first()
                .sha,
        )
        val since = connection.history.commitsBetween(repository, sinceTag = tag.name).value
        assertEquals(first.items.takeWhile { it.sha != tag.commitSha }, since)
    }

    @Test
    fun aTagIsCreatedOnce() = runTest {
        val connection = open(CodeHostKind.GITLAB)
        val repository = connection.repository("trailhead-android")
        val head = connection.history
            .branches(repository)
            .value
            .first()
            .commitSha
            .orEmpty()
        val tag = connection.history.createTag(repository, CodeTagDraft("v9.0", head, "Nine")).value
        assertEquals(
            tag.name,
            open(CodeHostKind.GITLAB)
                .history
                .tags(repository, false)
                .value
                .first()
                .name,
            "Shared by the accounts",
        )
        assertEquals(Reason.DUPLICATE_NAME, connection.history.createTag(repository, CodeTagDraft("v9.0", head)).reason)
        assertEquals(Reason.BLOCKED_BY_RULE, connection.history.createTag(repository, CodeTagDraft("protected/1", head)).reason)
    }

    @Test
    fun runsCanBeFilteredStartedCancelledAndRepeated() = runTest {
        val connection = open(CodeHostKind.GITHUB)
        val ledger = connection.repository("ledger-pocket")
        val failed = connection.pipelines
            .runs(ledger, CodeRunFilter(status = CodeRunStatusFilter.FAILED))
            .value.items
            .single()
        val job = connection.pipelines
            .jobs(ledger, failed)
            .value
            .first { it.pipelineStatus == CodePipelineStatus.FAILED }
        assertTrue("TEST FAILED" in assertNotNull(connection.pipelines.failingLog(ledger, job).value))
        assertEquals(Reason.REJECTED, connection.pipelines.cancel(ledger, failed).reason, "It is over")
        assertEquals(
            CodePipelineStatus.FAILED,
            connection.pipelines
                .commitStatuses(ledger, listOf(failed.commitSha.orEmpty()))
                .value.values
                .single(),
        )

        assertNull(connection.pipelines.rerun(ledger, failed).value, "GitHub starts another attempt of the same run")
        assertTrue(assertNotNull(connection.pipelines.run(ledger, failed.id).value).isLive)
        connection.pipelines.cancel(ledger, failed).value
        assertEquals(
            CodePipelineStatus.CANCELLED,
            connection.pipelines
                .run(ledger, failed.id)
                .value
                ?.pipelineStatus,
        )
        connection.pipelines.rerunFailedJobs(ledger, failed).value
        demo.elapsed = 1.days
        assertEquals(
            CodePipelineStatus.SUCCEEDED,
            connection.pipelines
                .run(ledger, failed.id)
                .value
                ?.pipelineStatus,
            "It ends after a while",
        )

        val workflow = connection.pipelines
            .workflows(ledger, CodeRef("main", CodeRefKind.BRANCH))
            .value
            .first()
        assertEquals(Reason.REJECTED, connection.pipelines.dispatch(ledger, workflow, CodeRef("main", CodeRefKind.BRANCH), emptyMap()).reason)
        val started = connection.pipelines.dispatch(ledger, workflow, CodeRef("main", CodeRefKind.BRANCH), mapOf("version" to "2.5")).value
        assertEquals(started, connection.pipelines.latestRun(ledger).value)
    }

    @Test
    fun gitLabStartsAnotherRun() = runTest {
        val connection = open(CodeHostKind.GITLAB)
        val repository = connection.repository("api-gateway")
        val before = assertNotNull(connection.pipelines.latestRun(repository).value)
        val again = assertNotNull(connection.pipelines.rerun(repository, before).value)
        assertTrue(again.id != before.id && again.isLive)
        assertTrue(
            connection.pipelines
                .jobs(repository, again)
                .value
                .all { it.runId == again.id },
        )
    }

    @Test
    fun aDeploymentIsAnsweredOnce() = runTest {
        val connection = open(CodeHostKind.GITHUB)
        val repository = connection.repository("trailhead-ios")
        val run = connection.pipelines
            .runs(repository, CodeRunFilter(status = CodeRunStatusFilter.IN_PROGRESS))
            .value.items
            .single()
        val waiting = connection.deployments
            .pending(repository, run.id)
            .value
            .single()
        val ids = listOf(waiting.environmentId)
        connection.deployments.review(repository, run.id, ids, CodeDeploymentDecision.REJECTED, "Not today").value
        assertEquals(
            CodePipelineStatus.FAILED,
            connection.pipelines
                .run(repository, run.id)
                .value
                ?.pipelineStatus,
        )
        assertEquals(Reason.REJECTED, connection.deployments.review(repository, run.id, ids, CodeDeploymentDecision.APPROVED, "").reason)
    }

    @Test
    fun aReviewIsSentWithItsComments() = runTest {
        val connection = open(CodeHostKind.GITHUB)
        val repository = connection.repository("trailhead-ios")
        val viewer = connection.currentUser().value
        val open = connection.pullRequests.open(repository).value
        assertEquals(3 to true, open.size to open.last().isDraft)
        val pull = connection.pullRequests.detail(repository, 42, viewer).value
        val changes = connection.pullRequests
            .changedFiles(repository, pull)
            .value.items
        assertEquals(CodeFileChangeKind.entries.toSet(), changes.map { it.kind }.toSet())
        assertTrue(changes.any { it.isBinary } && changes.any { it.isTooLarge })

        val before = connection.pullRequests.conversation(repository, pull, viewer).value
        val line = before.first { it.kind == CodeReviewThreadKind.LINE }
        val draft = CodeReviewDraftComment("1", assertNotNull(line.position), "Why?", demo.clock.now)
        val review = CodeReviewSubmission(CodeReviewSubmissionVerdict.APPROVE, "Looks good", listOf(draft))
        connection.pullRequests.submitReview(repository, pull, review).value
        connection.pullRequests.reply(repository, pull, line, "Done").value

        val after = connection.pullRequests.conversation(repository, pull, viewer).value
        assertEquals(before.size + 2, after.size)
        assertEquals(
            "Done",
            after
                .first { it.id == line.id }
                .comments
                .last()
                .body,
        )
        val mine = connection.pullRequests
            .reviewers(repository, pull, viewer)
            .value
            .first()
        assertEquals(true to CodeReviewVerdict.APPROVED, mine.isViewer to mine.verdict)
        val comments = connection.pullRequests.commentsSince(repository, demo.clock.now, open).value
        assertTrue(comments.map { it.body }.containsAll(listOf("Why?", "Looks good", "Done")))
    }

    @Test
    fun aMergeFollowsTheRules() = runTest {
        val connection = open(CodeHostKind.GITHUB)
        val repository = connection.repository("trailhead-ios")
        val pull = connection.pullRequests.detail(repository, 42).value
        val options = CodeMergeOptions(CodeMergeMethod.SQUASH, deleteSourceBranch = true, expectedHeadSha = pull.headSha)
        assertEquals(Reason.HEAD_CHANGED, connection.pullRequests.merge(repository, pull, options.copy(expectedHeadSha = "old")).reason)
        assertEquals(Reason.REJECTED, connection.pullRequests.merge(repository, pull, options).reason)
        connection.pullRequests.merge(repository, pull, options.copy(bypassRules = true)).value

        assertEquals(
            2,
            connection.pullRequests
                .openCount(repository)
                .value.count,
        )
        assertEquals(
            42,
            connection.pullRequests
                .recentlyClosed(repository)
                .value
                .first()
                .number,
        )
        assertFalse(
            connection.history
                .branches(repository)
                .value
                .any { it.name == pull.sourceBranch },
        )
        assertEquals(
            "${pull.title} (#42)",
            connection.history
                .commits(repository, CodeRef("main", CodeRefKind.BRANCH))
                .value.items
                .first()
                .title,
        )
        assertEquals(Reason.REJECTED, connection.pullRequests.merge(repository, pull, options.copy(bypassRules = true)).reason)
    }

    @Test
    fun issuesAreWrittenAndClosed() = runTest {
        for (host in hosts) {
            val connection = open(host)
            val repository = connection.repositories
                .list()
                .value
                .first()
            val viewer = connection.currentUser().value
            val created = connection.issues.create(repository, CodeIssueDraft("New", "- [x] a\n- [ ] b", labels = listOf("bug"))).value
            assertEquals(1 to 2, created.taskProgress?.let { it.completed to it.total })
            assertTrue(
                created in connection.issues
                    .list(repository, CodeIssueFilter.MINE, viewer)
                    .value.items,
            )
            connection.issues.addComment(repository, created.number, "Me too").value
            val closed = connection.issues.edit(repository, created.number, CodeIssueEdit(state = CodeIssueState.CLOSED)).value
            assertEquals(CodeIssueState.CLOSED to 1, closed.state to closed.commentCount)
            assertFalse(
                created.number in connection.issues
                    .list(repository, CodeIssueFilter.OPEN)
                    .value.items
                    .map { it.number },
            )
        }
    }

    @Test
    fun aReleaseMakesItsTagAndBecomesTheLatest() = runTest {
        val connection = open(CodeHostKind.GITHUB)
        val repository = connection.repository("trailhead-ios")
        val draft = CodeReleaseDraft("v4.0", newTagTarget = "main", name = "Four", notes = "New", makeLatest = true)
        val release = connection.releases.create(repository, draft).value
        assertEquals(release, connection.releases.byId(repository, release.id).value)
        assertEquals(
            listOf(release.id),
            connection.releases
                .list(repository)
                .value.items
                .filter { it.isLatest }
                .map { it.id },
        )
        assertTrue(
            connection.history
                .tags(repository, false)
                .value
                .any { it.name == "v4.0" },
        )
        assertEquals(Reason.DUPLICATE_NAME, connection.releases.create(repository, draft).reason)
        assertNull(connection.releases.byTag(repository, "none").value)
    }

    @Test
    fun repositoriesAreFoundStarredAndForked() = runTest {
        val connection = open(CodeHostKind.GITHUB)
        val first = connection.repositories.search("kit", CodeRepositorySearchSort.MOST_STARS).value
        val found = first.items.first()
        val stars = assertNotNull(
            connection.repositories
                .extras(found.repository)
                .value.stars,
        )
        connection.repositories.setStarred(found.repository, true).value
        connection.repositories.setStarred(found.repository, true).value
        assertEquals(
            stars + if (found.extras.isStarred == true) 0 else 1,
            connection.repositories
                .extras(found.repository)
                .value.stars,
        )
        assertTrue(
            connection.repositories
                .starred()
                .value
                .any { it.repository == found.repository },
        )

        val fork = connection.repositories.fork(found.repository, CodeForkRequest(name = "my-kit")).value
        assertEquals(
            "northwind-labs/my-kit",
            connection.repositories
                .waitForFork(fork)
                .value.fullPath,
        )
        assertTrue(fork in connection.repositories.list().value)
        assertEquals(Reason.DUPLICATE_NAME, connection.repositories.fork(found.repository, CodeForkRequest(name = "my-kit")).reason)
    }

    @Test
    fun theInboxCanBeRead() = runTest {
        val connection = open(CodeHostKind.GITHUB)
        val unread = connection.feed.inbox(CodeInboxFilter.UNREAD, null, emptyList()).value
        connection.feed.markRead(unread.first()).value
        assertEquals(unread.drop(1), connection.feed.inbox(CodeInboxFilter.UNREAD, null, emptyList()).value)
        connection.feed.mute(unread.last()).value
        assertFalse(
            unread.last().id in connection.feed
                .inbox(CodeInboxFilter.ALL, null, emptyList())
                .value
                .map { it.id },
        )
        connection.feed.markAllRead().value
        assertTrue(
            connection.feed
                .inbox(CodeInboxFilter.UNREAD, null, emptyList())
                .value
                .isEmpty(),
        )
    }

    @Test
    fun settingsChangeWhatTheListShows() = runTest {
        val connection = open(CodeHostKind.GITHUB)
        val repository = connection.repository("design-tokens")
        connection.settings.apply(repository, CodeSettingChange.Name("tokens")).value
        connection.settings.apply(repository, CodeSettingChange.Flag(CodeSettingFlag.WIKI, false)).value
        val settings = connection.settings.read(repository).value
        assertEquals("tokens" to false, settings.name to settings.flags.first { it.flag == CodeSettingFlag.WIKI }.isOn)
        assertEquals("northwind-labs/tokens", connection.repository("/tokens").fullPath)
        val ignored = CodeSettingChange.Flag(CodeSettingFlag.DISCUSSIONS, true)
        assertEquals(Reason.NOT_APPLIED, connection.settings.apply(repository, ignored).reason)
        connection.settings.apply(repository, CodeSettingChange.Archived(true)).value
        assertFalse(
            connection.repositories
                .list()
                .value
                .any { it.externalId == repository.externalId },
        )
    }

    @Test
    fun branchesAreProtected() = runTest {
        val connection = open(CodeHostKind.GITHUB)
        val repository = connection.repository("trailhead-ios")
        val rules = assertIs<CodeBranchRules.GitHub>(connection.settings.branchRules(repository, "main").value)
        val stricter = CodeBranchRules.GitHub(rules.protection.copy(requiredApprovals = 2))
        assertEquals(stricter, connection.settings.saveBranchRules(repository, stricter).value)
        connection.settings.removeBranchRules(repository, "main").value
        assertNull(connection.settings.branchRules(repository, "main").value)
        assertFalse(
            connection.history
                .branches(repository)
                .value
                .first()
                .isProtected,
        )
        assertEquals(Reason.PLAN_REQUIRED, connection.settings.branchRules(connection.repository("ledger-pocket"), "main").reason)
    }

    @Test
    fun thePushWebhookIsMadeOnceAndRemoved() = runTest {
        for (host in hosts) {
            val connection = open(host)
            val repository = connection.repositories
                .list()
                .value
                .first()
            val config = CodeWebhookConfig("https://hooks.example/1", "secret", listOf("push"))
            connection.webhooks.ensure(repository, config).value
            connection.webhooks.ensure(repository, config).value
            assertEquals(
                1,
                connection.webhooks
                    .list(repository)
                    .value
                    .count { it.url == config.url },
            )
            assertTrue(connection.webhooks.alignEvents(repository, config.url, listOf("push", "release")).value)
            assertFalse(connection.webhooks.alignEvents(repository, config.url, listOf("release", "push")).value)
            connection.webhooks.removeByUrl(repository, config.url).value
            assertEquals(
                1,
                connection.webhooks
                    .list(repository)
                    .value.size,
                "The others stay",
            )
        }
    }
}
