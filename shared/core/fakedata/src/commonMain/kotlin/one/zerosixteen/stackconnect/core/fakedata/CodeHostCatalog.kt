package one.zerosixteen.stackconnect.core.fakedata

import one.zerosixteen.stackconnect.core.model.CodeActivityEvent
import one.zerosixteen.stackconnect.core.model.CodeActivityKind
import one.zerosixteen.stackconnect.core.model.CodeComment
import one.zerosixteen.stackconnect.core.model.CodeHostAccountSnapshot
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeHostRepositorySnapshot
import one.zerosixteen.stackconnect.core.model.CodeHostUser
import one.zerosixteen.stackconnect.core.model.CodePipelineConclusion
import one.zerosixteen.stackconnect.core.model.CodePipelineJob
import one.zerosixteen.stackconnect.core.model.CodePipelineJobDisplayState
import one.zerosixteen.stackconnect.core.model.CodePipelineJobHold
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodePipelineRunProgress
import one.zerosixteen.stackconnect.core.model.CodePipelineRunSegment
import one.zerosixteen.stackconnect.core.model.CodePipelineState
import one.zerosixteen.stackconnect.core.model.CodePipelineStep
import one.zerosixteen.stackconnect.core.model.CodePipelineTrigger
import one.zerosixteen.stackconnect.core.model.CodePullRequest
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeRepositorySummary
import one.zerosixteen.stackconnect.core.model.CodeRepositoryVisibility
import one.zerosixteen.stackconnect.core.model.CodeTag
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.model.isLive
import kotlin.time.Instant

// Not the addresses of the real hosts: an organization with one of these names may exist there.
internal const val GITHUB_WEB = "https://github.fakedata.example"
internal const val GITLAB_WEB = "https://gitlab.fakedata.example"
internal const val AZURE_WEB = "https://azure.fakedata.example"
internal const val AZURE_ORGANIZATION = "northwind"
internal const val PLACEHOLDER_TOKEN = "fake-data-mode-token-not-real"

/** One repository of the demo, everything a provider answers about it. */
data class FakeRepository(
    val repository: CodeRepository,
    val latestRun: CodePipelineRun? = null,
    val runs: List<CodePipelineRun> = emptyList(),
    /** Jobs by run id. */
    val jobs: Map<String, List<CodePipelineJob>> = emptyMap(),
    /** The end of the log of a failed job, by job id. */
    val excerpts: Map<String, String> = emptyMap(),
    val pullRequests: List<CodePullRequest> = emptyList(),
    val tags: List<CodeTag> = emptyList(),
    val comments: List<CodeComment> = emptyList(),
    val events: List<CodeActivityEvent> = emptyList(),
)

/** The repositories of one code host account. */
internal class CodeHostCatalog(private val host: CodeHostKind, private val accountId: String, private val clock: FakeClock) {
    val repositories: List<FakeRepository> = when (host) {
        CodeHostKind.GITHUB -> listOf(trailheadIos(), ledgerPocket(), designTokens())
        CodeHostKind.GITLAB -> listOf(trailheadAndroid(), apiGateway())
        CodeHostKind.AZURE_DEV_OPS -> listOf(azureTrailhead(), azureMosaic(), amperia())
        CodeHostKind.UNKNOWN -> emptyList()
    }

    val user: CodeHostUser = when (host) {
        CodeHostKind.GITHUB -> CodeHostUser("northwind-labs", "Northwind Labs")
        CodeHostKind.GITLAB -> CodeHostUser("northwind", "Northwind Labs")
        else -> CodeHostUser(AZURE_ORGANIZATION)
    }

    fun accountSnapshot() = CodeHostAccountSnapshot(
        accountId = accountId,
        user = user,
        userFetchedAt = clock.now,
        watchedRepositoryIds = repositories.map { it.repository.id },
        syncedAt = clock.now,
    )

    fun snapshots(): List<CodeHostRepositorySnapshot> = repositories.map { entry ->
        CodeHostRepositorySnapshot(
            accountId = accountId,
            repository = entry.repository,
            runs = entry.runs,
            pullRequests = entry.pullRequests,
            tags = entry.tags,
            tagsFirstSeenAt = entry.tags.associate { it.name to if (it.name == NEW_TAG) clock.hoursAgo(1.0) else clock.daysAgo(365.0) },
            fetchedAt = clock.now,
            comments = entry.comments,
            commentsFetchedAt = clock.now,
            events = entry.events,
            eventsFetchedAt = clock.now,
            runProgress = entry.runs
                .filter { it.isLive }
                .associate { it.id to progress(it, entry.jobs[it.id].orEmpty()) }
                .ifEmpty { null },
        )
    }

    fun summaries(): Map<String, CodeRepositorySummary> = repositories.associate { entry ->
        entry.repository.id to CodeRepositorySummary(
            latestRun = entry.runs.firstOrNull { it.branch == entry.repository.defaultBranch } ?: entry.latestRun,
            openPullRequestCount = entry.pullRequests.size,
            loadedAt = clock.hoursAgo(1.0),
        )
    }

    private fun progress(run: CodePipelineRun, jobs: List<CodePipelineJob>): CodePipelineRunProgress {
        val hasStages = jobs.any { it.stage != null }
        return CodePipelineRunProgress(
            runId = run.id,
            segments = jobs.map { CodePipelineRunSegment(it.stage ?: it.name, it.displayState(), job = it.name.takeIf { _ -> hasStages }) },
            isStages = hasStages,
            fetchedAt = clock.now,
        )
    }

    // GitHub

    private fun trailheadIos(): FakeRepository {
        val base = repository("810001", "northwind-labs/trailhead-ios", summary = "Offline hiking maps & GPS for iPhone and iPad.", hoursAgo = 3.0)
        val live = run(base, "810001-run-live", 808, "Release", "7001", "release/3.2", 0.07, null, null, "Bump version to 3.2.0", "avery-j")
        val passed = run(
            base,
            "810001-run-ci",
            807,
            "CI",
            "7000",
            "main",
            3.2,
            0.2,
            CodePipelineConclusion.SUCCEEDED,
            "Offline tile cache: evict by region",
            "mateus-r",
        )
        val pulls = pulls(
            base,
            Pull("Offline tile cache: evict by region", "mateus-r", daysAgo = 1.0),
            Pull("Bump version to 3.2.0", "avery-j", daysAgo = 0.2),
            Pull("WIP: Apple Watch route preview", "lukas-k", daysAgo = 6.0, isDraft = true),
        ).map { pull ->
            if (pull.number != COMMENTED_PULL_REQUEST) return@map pull.copy(requestedReviewers = emptyList())
            pull.copy(requestedReviewers = listOf("northwind-labs"), sourceBranch = "release/3.2")
        }
        return FakeRepository(
            repository = base,
            latestRun = passed,
            runs = listOf(live, passed),
            jobs = mapOf(
                live.id to listOf(
                    fakeJob("810001-job-build", live, "Build", clock.hoursAgo(0.07), clock.hoursAgo(0.03), CodePipelineConclusion.SUCCEEDED)
                        .withSteps("Checkout", "Build"),
                    fakeJob("810001-job-archive", live, "Archive and upload", clock.hoursAgo(0.03), null, null)
                        .withSteps("Checkout", "Archive"),
                ),
            ),
            pullRequests = pulls,
            tags = listOf(CodeTag(NEW_TAG, live.commitSha)) + tags(base, "v3.1.0", "v3.0.2", "v3.0.0"),
            comments = listOf(
                comment(base, "review.9001", COMMENTED_PULL_REQUEST, "mateus-r", 0.4, "CFBundleShortVersionString still says 3.1.1 in the widget extension.")
                    .copy(filePath = "TrailheadWidget/Info.plist", line = 22),
                comment(base, "issue.9002", COMMENTED_PULL_REQUEST, "lukas-k", 1.1, "Release notes are in. Ready once CI is green."),
                comment(base, "issue.9003", COMMENTED_PULL_REQUEST, "avery-j", 5.0, "Bumped the build number too."),
            ),
            events = listOf(
                event(base, "gh-push-1", CodeActivityKind.PUSH, "avery-j", "release/3.2", 0.08),
                event(base, "gh-tag-1", CodeActivityKind.TAG, "avery-j", NEW_TAG, 1.0),
                event(base, "gh-merge-1", CodeActivityKind.MERGE, "mateus-r", "main", 6.0).copy(title = "Map style picker", number = 40),
            ),
        )
    }

    private fun ledgerPocket(): FakeRepository {
        val base = repository("810002", "northwind-labs/ledger-pocket", summary = "Budgets and receipts.", hoursAgo = 30.0)
        val failed = run(
            base,
            "810002-run-failed",
            808,
            "Tests",
            "7100",
            "main",
            1.4,
            0.15,
            CodePipelineConclusion.FAILED,
            "Fix currency rounding on export",
            "avery-j",
        )
        return FakeRepository(
            repository = base,
            latestRun = failed,
            runs = listOf(failed),
            jobs = mapOf(
                failed.id to listOf(
                    fakeJob("810002-job-lint", failed, "Lint", clock.hoursAgo(1.4), clock.hoursAgo(1.38), CodePipelineConclusion.SUCCEEDED)
                        .withSteps("Checkout", "SwiftLint"),
                    fakeJob(FAILED_TEST_JOB, failed, "Unit tests", clock.hoursAgo(1.38), clock.hoursAgo(1.25), CodePipelineConclusion.FAILED)
                        .withSteps("Checkout", "Select Xcode", "Run tests", skipped = "Upload results"),
                ),
            ),
            excerpts = mapOf(
                FAILED_TEST_JOB to
                    """
                    Test Case '-[CurrencyRoundingTests testExportRoundsHalfEven]' started.
                    CurrencyRoundingTests.swift:42: error: XCTAssertEqual failed: ("12.35") is not equal to ("12.34")
                    Test Case '-[CurrencyRoundingTests testExportRoundsHalfEven]' failed (0.012 seconds).
                    Executed 214 tests, with 1 failure (0 unexpected) in 8.412 seconds
                    ** TEST FAILED **
                    Process completed with exit code 65.
                    """.trimIndent(),
            ),
            pullRequests = pulls(base, Pull("Fix currency rounding on export", "avery-j", daysAgo = 2.0)),
            tags = tags(base, "v2.4.1", "v2.4.0"),
            comments = listOf(comment(base, "issue.9101", 41, "lukas-k", 1.6, "Can we add a test for negative amounts while we're here?")),
        )
    }

    private fun designTokens(): FakeRepository {
        val base = repository("810003", "northwind-labs/design-tokens", summary = "Shared colors, type and spacing.", hoursAgo = 200.0)
            .copy(visibility = CodeRepositoryVisibility.PUBLIC)
        return FakeRepository(base, tags = tags(base, "1.8.0"))
    }

    // GitLab

    private fun trailheadAndroid(): FakeRepository {
        val base = repository("42001", "northwind/mobile/trailhead-android", summary = "Trailhead for Android.", hoursAgo = 5.0)
        val live = run(base, "42001-run", 808, "pipeline", null, "main", 0.3, null, null, "Material 3 map controls", "mateus-r")
        val delivery = run(
            base,
            "42001-run-internal",
            807,
            "Deploy Internal",
            null,
            "deploy/internal",
            1.25,
            0.35,
            CodePipelineConclusion.SUCCEEDED,
            "Internal build 4.3.0 (${PlayCatalog.DELIVERED_VERSION_CODE})",
            "mateus-r",
        )
        val succeeded = CodePipelineConclusion.SUCCEEDED
        return FakeRepository(
            repository = base,
            latestRun = live,
            runs = listOf(live, delivery),
            jobs = mapOf(
                live.id to listOf(
                    fakeJob("42001-job-setup", live, "setup", clock.hoursAgo(0.3), clock.hoursAgo(0.25), succeeded, stage = "setup"),
                    fakeJob("42001-job-build", live, "assembleRelease", clock.hoursAgo(0.25), clock.hoursAgo(0.05), succeeded, stage = "build"),
                    fakeJob("42001-job-test", live, "testReleaseUnitTest", clock.hoursAgo(0.05), null, null, stage = "test"),
                    fakeJob("42001-job-tracker", live, "update_tracker", null, null, null, stage = "update_tracker")
                        .copy(hold = CodePipelineJobHold.PREVIOUS_STAGE),
                ),
            ),
            pullRequests = pulls(base, Pull("Material 3 map controls", "mateus-r", daysAgo = 2.0))
                .map { it.copy(requestedReviewers = listOf("northwind")) },
            tags = tags(base, "v3.1.0", "v3.0.0"),
            events = listOf(
                event(base, "gl-merge-1", CodeActivityKind.MERGE, "mateus-r", "main", 2.0).copy(title = "Offline maps for Android", number = 39),
                event(base, "gl-push-1", CodeActivityKind.PUSH, "mateus-r", "main", 2.01)
                    .copy(title = "Merge branch 'offline-maps' into 'main'", commitCount = 3),
            ),
        )
    }

    private fun apiGateway(): FakeRepository {
        val base = repository("42002", "northwind/platform/api-gateway", summary = "Public API gateway.", hoursAgo = 50.0)
            .copy(defaultBranch = "develop", visibility = CodeRepositoryVisibility.INTERNAL)
        val run = run(base, "42002-run", 806, "pipeline", null, "develop", 50.2, 0.2, CodePipelineConclusion.SUCCEEDED, "Rate limits", "avery-j")
        return FakeRepository(base, latestRun = run, runs = listOf(run), tags = tags(base, "2026.12.1"))
    }

    // Azure DevOps

    private fun azureTrailhead(): FakeRepository {
        val base = repository("8f2b6c1e-0000-4000-8000-000000000001", "northwind/Mobile/Trailhead", summary = null, hoursAgo = 12.0)
        val title = "Release notes for 3.2.0"
        val run = run(base, "8001-run", 807, "Trailhead-CI", "30", "main", 12.2, 0.2, CodePipelineConclusion.SUCCEEDED, title, "Jordan Avery")
        return FakeRepository(
            repository = base,
            latestRun = run,
            runs = listOf(run),
            pullRequests = pulls(base, Pull(title, "Jordan Avery", daysAgo = 0.5)),
            tags = tags(base, "v3.1.0"),
            events = listOf(
                event(base, "pr.38.completed", CodeActivityKind.MERGE, "Jordan Avery", "main", 4.0).copy(title = "Crash fix for 3.1.1", number = 38),
                event(base, "push.77.refs/heads/main", CodeActivityKind.PUSH, "Jordan Avery", "main", 4.01),
            ),
        )
    }

    private fun azureMosaic(): FakeRepository {
        val base = repository("8f2b6c1e-0000-4000-8000-000000000002", "northwind/Mobile/Mosaic Notes", summary = null, hoursAgo = 90.0)
        val run = run(base, "8002-run", 805, "Mosaic-CI", "33", "main", 90.2, 0.2, CodePipelineConclusion.CANCELLED, "Try the new editor", "Mateus Rocha")
        return FakeRepository(base, latestRun = run, runs = listOf(run))
    }

    private fun amperia(): FakeRepository {
        val base = repository("8f2b6c1e-0000-4000-8000-000000000003", AMPERIA_REPOSITORY, summary = null, hoursAgo = 0.1)
        val pipelines = amperiaPipelines(clock)
        return FakeRepository(
            repository = base,
            latestRun = pipelines.runs.first(),
            runs = pipelines.runs,
            jobs = pipelines.jobs,
            excerpts = pipelines.excerpts,
            tags = tags(base, "v3.5.2"),
        )
    }

    // Parts

    private fun repository(id: String, path: String, summary: String?, hoursAgo: Double) = CodeRepository(
        host = host,
        externalId = id,
        fullPath = path,
        name = path.substringAfterLast('/'),
        defaultBranch = "main",
        webUrl = when (host) {
            CodeHostKind.GITHUB -> "$GITHUB_WEB/$path"
            CodeHostKind.GITLAB -> "$GITLAB_WEB/$path"
            else -> path.split('/').let { (organization, project, name) -> "$AZURE_WEB/$organization/$project/_git/${name.replace(" ", "%20")}" }
        },
        visibility = CodeRepositoryVisibility.PRIVATE,
        lastActivityAt = clock.hoursAgo(hoursAgo),
        summary = summary,
    )

    private fun run(
        repository: CodeRepository,
        id: String,
        number: Int,
        name: String,
        workflowId: String?,
        branch: String,
        hoursAgo: Double,
        duration: Double?,
        conclusion: CodePipelineConclusion?,
        title: String,
        author: String,
    ): CodePipelineRun {
        val state = if (duration == null) CodePipelineState.RUNNING else CodePipelineState.COMPLETED
        return CodePipelineRun(
            id = id,
            name = name,
            branch = branch,
            commitSha = fakeSha("${repository.fullPath}#$id"),
            state = state,
            conclusion = conclusion,
            rawStatus = conclusion?.raw ?: state.raw,
            startedAt = clock.hoursAgo(hoursAgo),
            finishedAt = duration?.let { clock.hoursAgo(hoursAgo - it) },
            webUrl = repository.webUrl + if (host == CodeHostKind.GITLAB) "/-/pipelines/$id" else "/actions/runs/$id",
            workflowId = workflowId,
            title = title,
            author = author,
            runNumber = number.toString(),
            trigger = CodePipelineTrigger.PUSH,
        )
    }

    private class Pull(val title: String, val author: String, val daysAgo: Double, val isDraft: Boolean = false)

    /** Numbered down to 41, newest first. */
    private fun pulls(repository: CodeRepository, vararg pulls: Pull) = pulls.mapIndexed { index, pull ->
        val number = 40 + pulls.size - index
        CodePullRequest(
            number = number,
            title = pull.title,
            author = pull.author,
            createdAt = clock.daysAgo(pull.daysAgo),
            webUrl = pullUrl(repository, number),
            isDraft = pull.isDraft,
            sourceBranch = "feature/$number",
            targetBranch = repository.defaultBranch,
        )
    }

    private fun pullUrl(repository: CodeRepository, number: Int) =
        repository.webUrl + if (host == CodeHostKind.GITLAB) "/-/merge_requests/$number" else "/pull/$number"

    private fun tags(repository: CodeRepository, vararg names: String) = names.mapIndexed { index, name ->
        CodeTag(
            name = name,
            commitSha = fakeSha("${repository.fullPath}#${index + 1}"),
            date = if (host == CodeHostKind.GITLAB) clock.daysAgo((index + 1) * 20.0) else null,
        )
    }

    private fun comment(repository: CodeRepository, id: String, pull: Int, author: String, hoursAgo: Double, body: String) =
        CodeComment(id, pull, author, body, createdAt = clock.hoursAgo(hoursAgo), webUrl = pullUrl(repository, pull))

    private fun event(repository: CodeRepository, id: String, kind: CodeActivityKind, actor: String, ref: String, hoursAgo: Double) =
        CodeActivityEvent(id, kind, actor, ref, date = clock.hoursAgo(hoursAgo), webUrl = repository.webUrl)

    private companion object {
        const val NEW_TAG = "v3.2.0-beta.1"
        const val COMMENTED_PULL_REQUEST = 42
        const val FAILED_TEST_JOB = "810002-job-tests"
    }
}

/** A job is queued without a start and runs without an end. */
internal fun fakeJob(
    id: String,
    run: CodePipelineRun,
    name: String,
    startedAt: Instant?,
    finishedAt: Instant?,
    conclusion: CodePipelineConclusion?,
    stage: String? = null,
): CodePipelineJob {
    val state = when {
        startedAt == null -> CodePipelineState.QUEUED
        finishedAt == null -> CodePipelineState.RUNNING
        else -> CodePipelineState.COMPLETED
    }
    return CodePipelineJob(
        id = id,
        runId = run.id,
        name = name,
        stage = stage,
        state = state,
        conclusion = conclusion,
        rawStatus = conclusion?.raw ?: state.raw,
        startedAt = startedAt,
        finishedAt = finishedAt,
        webUrl = run.webUrl,
    )
}

/** All steps passed but the last, which is where the job is or stopped; [skipped] never ran. */
internal fun CodePipelineJob.withSteps(vararg names: String, skipped: String? = null): CodePipelineJob {
    val steps = names.mapIndexed { index, step ->
        val isLast = index == names.lastIndex
        CodePipelineStep(
            number = index + 1,
            name = step,
            state = if (isLast) state else CodePipelineState.COMPLETED,
            conclusion = if (isLast) conclusion else CodePipelineConclusion.SUCCEEDED,
        )
    }
    val rest = skipped?.let { CodePipelineStep(names.size + 1, it, CodePipelineState.COMPLETED, CodePipelineConclusion.SKIPPED) }
    return copy(steps = steps + listOfNotNull(rest))
}

private fun CodePipelineJob.displayState(): CodePipelineJobDisplayState = when {
    state == CodePipelineState.RUNNING -> CodePipelineJobDisplayState.RUNNING
    hold == CodePipelineJobHold.PREVIOUS_STAGE -> CodePipelineJobDisplayState.WAITING
    state == CodePipelineState.QUEUED -> CodePipelineJobDisplayState.QUEUED
    else -> CodePipelineJobDisplayState.entries.firstOrNull { it.raw == conclusion?.raw } ?: CodePipelineJobDisplayState.NEUTRAL
}
