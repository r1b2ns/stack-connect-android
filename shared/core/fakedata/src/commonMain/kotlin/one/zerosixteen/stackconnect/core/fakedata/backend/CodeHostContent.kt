package one.zerosixteen.stackconnect.core.fakedata.backend

import io.github.r1b2ns.stackcore.CodeActivityEvent
import io.github.r1b2ns.stackcore.CodeActivityKind
import io.github.r1b2ns.stackcore.CodeBranch
import io.github.r1b2ns.stackcore.CodeBranchRules
import io.github.r1b2ns.stackcore.CodeComment
import io.github.r1b2ns.stackcore.CodeCommit
import io.github.r1b2ns.stackcore.CodeContributor
import io.github.r1b2ns.stackcore.CodeHostKind
import io.github.r1b2ns.stackcore.CodeHostRepository
import io.github.r1b2ns.stackcore.CodeHostSettings
import io.github.r1b2ns.stackcore.CodeHostUser
import io.github.r1b2ns.stackcore.CodeIssue
import io.github.r1b2ns.stackcore.CodeIssueCloseReason
import io.github.r1b2ns.stackcore.CodeIssueComment
import io.github.r1b2ns.stackcore.CodeIssueReference
import io.github.r1b2ns.stackcore.CodeIssueState
import io.github.r1b2ns.stackcore.CodeLabel
import io.github.r1b2ns.stackcore.CodeMergeBlock
import io.github.r1b2ns.stackcore.CodeMergeMethod
import io.github.r1b2ns.stackcore.CodeMergeability
import io.github.r1b2ns.stackcore.CodePendingDeployment
import io.github.r1b2ns.stackcore.CodePipelineJob
import io.github.r1b2ns.stackcore.CodePipelineJobHold
import io.github.r1b2ns.stackcore.CodePipelineRun
import io.github.r1b2ns.stackcore.CodePipelineStatus
import io.github.r1b2ns.stackcore.CodePipelineStep
import io.github.r1b2ns.stackcore.CodePullRequest
import io.github.r1b2ns.stackcore.CodePullRequestClosure
import io.github.r1b2ns.stackcore.CodePullRequestDetail
import io.github.r1b2ns.stackcore.CodePullRequestState
import io.github.r1b2ns.stackcore.CodeRelease
import io.github.r1b2ns.stackcore.CodeReleaseAsset
import io.github.r1b2ns.stackcore.CodeRepositoryExtras
import io.github.r1b2ns.stackcore.CodeRepositorySettings
import io.github.r1b2ns.stackcore.CodeRepositoryVisibility
import io.github.r1b2ns.stackcore.CodeReviewComment
import io.github.r1b2ns.stackcore.CodeReviewLinePosition
import io.github.r1b2ns.stackcore.CodeReviewLineSide
import io.github.r1b2ns.stackcore.CodeReviewThread
import io.github.r1b2ns.stackcore.CodeReviewThreadKind
import io.github.r1b2ns.stackcore.CodeReviewVerdict
import io.github.r1b2ns.stackcore.CodeReviewer
import io.github.r1b2ns.stackcore.CodeSettingFlag
import io.github.r1b2ns.stackcore.CodeSettingFlagValue
import io.github.r1b2ns.stackcore.CodeSettingsAccess
import io.github.r1b2ns.stackcore.CodeTag
import io.github.r1b2ns.stackcore.CodeTaskProgress
import io.github.r1b2ns.stackcore.CodeWebhook
import io.github.r1b2ns.stackcore.CodeWorkItemFields
import io.github.r1b2ns.stackcore.CodeWorkflow
import io.github.r1b2ns.stackcore.CodeWorkflowInput
import io.github.r1b2ns.stackcore.CodeWorkflowInputKind
import io.github.r1b2ns.stackcore.GitHubBranchProtection
import io.github.r1b2ns.stackcore.GitHubMergeMessage
import io.github.r1b2ns.stackcore.GitHubMergeSettings
import io.github.r1b2ns.stackcore.GitHubMergeTitle
import io.github.r1b2ns.stackcore.GitHubSettings
import io.github.r1b2ns.stackcore.GitHubSquashMessage
import io.github.r1b2ns.stackcore.GitHubSquashTitle
import one.zerosixteen.stackconnect.core.fakedata.CodeHostCatalog
import one.zerosixteen.stackconnect.core.fakedata.FakeClock
import one.zerosixteen.stackconnect.core.fakedata.FakeRepository
import one.zerosixteen.stackconnect.core.fakedata.fakeSha
import one.zerosixteen.stackconnect.core.providers.codehosts.core.toCore
import kotlin.time.Instant
import one.zerosixteen.stackconnect.core.model.CodeActivityEvent as StoredEvent
import one.zerosixteen.stackconnect.core.model.CodeActivityKind as StoredKind
import one.zerosixteen.stackconnect.core.model.CodeComment as StoredComment

/** The repositories of the catalogue with what only their own screens show: code, history, reviews, issues, releases. */
internal fun codeHostState(catalog: CodeHostCatalog, clock: FakeClock): CodeHostState {
    val user = catalog.user.toCore()
    val content = catalog.repositories.map { CodeRepositoryContent(it.repository.toCore(), it, user, clock).build() }
    val host = catalog.host.toCore()
    return CodeHostState(host, user, content.toMutableList()).apply {
        if (host != CodeHostKind.AZURE_DEV_OPS) community += communityRepositories(host, clock)
        visit = { found -> CodeRepositoryContent(found.repository, null, user, clock).build().apply { extras = found.extras } }
        inbox += inboxOf(content, clock, canMarkRead = host != CodeHostKind.AZURE_DEV_OPS)
        if (host != CodeHostKind.AZURE_DEV_OPS) feed += feedOf(content, clock)
    }
}

/** Fills one repository. Without a [seed] it belongs to somebody else and has code and history only. */
@Suppress("TooManyFunctions")
internal class CodeRepositoryContent(
    private val record: CodeHostRepository,
    private val seed: FakeRepository?,
    private val user: CodeHostUser,
    private val clock: FakeClock,
) {
    private val seededRuns = seed?.runs.orEmpty()
    private val seededPullRequests = seed?.pullRequests.orEmpty()
    private val host = record.host
    private val path = record.fullPath
    private val web = record.webUrl.orEmpty()
    private val random = FakeRandom(path)
    private val people = listOf("avery-j", "mateus-r", "lukas-k").map { if (host == CodeHostKind.AZURE_DEV_OPS) azureNames.getValue(it) else it }
    private val texts = CodeHostTexts.of(path)

    fun build(): CodeRepositoryState = CodeRepositoryState(record).apply {
        if (seed != null) {
            runs += seededRuns.map { it.toCore() }
            jobs += seed.jobs.mapValues { (_, jobs) -> jobs.map { it.toCore() } }
            logs += seed.excerpts
            comments += seed.comments.map { it.toCore() }
            events += seed.events.map { it.toCore() }
        }
        files += texts.files.mapValues { (_, text) -> text.encodeToByteArray() } + (texts.imagePath to CodeHostTexts.pixel)
        addHistory()
        addDeliveries()
        addPullRequests()
        addIssues()
        extras = extras()
        contributors += people.mapIndexed { index, name ->
            CodeContributor(name, azureNames[name], (random.int(200..290) * (3 - index)).toUInt(), null, "$web/people/$name")
        }
        // Enough people for a long list.
        contributors += contributorNames.flatMap { name -> (1..CONTRIBUTORS_PER_NAME).map { "$name-$it" } }.map { name ->
            CodeContributor(name, null, random.int(1..190).toUInt(), null, "$web/people/$name")
        }
        contributors.sortByDescending { it.contributions }
        if (host == CodeHostKind.GIT_HUB) addSettings() else addOwnSettings()
        webhooks += CodeWebhook("hook-1", "https://ci.fakedata.example/hooks", listOf("push"), isActive = true)
    }

    private fun extras(): CodeRepositoryExtras = CodeRepositoryExtras(
        stars = random.int(3..480).toUInt(),
        forks = random.int(0..40).toUInt(),
        watchers = if (host == CodeHostKind.GIT_HUB) random.int(1..30).toUInt() else null,
        license = "MIT",
        website = "https://northwind.example",
        language = texts.language,
        openIssues = 4u,
        isStarred = path.endsWith("ios"),
        isWatching = true,
        forkedFrom = null,
        parent = null,
    )

    // History

    private fun CodeRepositoryState.addHistory() {
        val main = defaultBranch
        val head = seed?.latestRun?.takeIf { it.branch == main }?.commitSha ?: fakeSha("$path#0")
        val titles = listOfNotNull(seed?.latestRun?.takeIf { it.branch == main }?.title) + commitTitles
        commits[main] = List(MAIN_COMMITS) { index ->
            val sha = if (index == 0) head else fakeSha("$path#$index")
            commit(sha, titles[index % titles.size], people[index % people.size], clock.hoursAgo(4.0 + index * HOURS_BETWEEN_COMMITS))
        }
        branches += branch(main, commits.getValue(main).first(), isDefault = true)
        for (pull in seededPullRequests) {
            val name = pull.sourceBranch ?: continue
            val own = commit(headOf(pull.number), pull.title, pull.author.orEmpty(), pull.createdAt ?: clock.now)
            commits[name] = listOf(own) + commits.getValue(main)
            branches += branch(name, own)
        }
        val mine = commit(fakeSha("$path#mine"), "Try the new icons", user.displayName ?: user.login, clock.daysAgo(3.0))
        commits["spike/icons"] = listOf(mine) + commits.getValue(main).drop(2)
        branches += branch("spike/icons", mine).copy(lastCommitAuthorLogin = user.login, behindCount = 2u)
        addRunBranches()
        addTags()
    }

    /** Deployment and release branches, which only the runs name. */
    private fun CodeRepositoryState.addRunBranches() {
        val main = commits.getValue(defaultBranch)
        for ((name, ofBranch) in runs.groupBy { it.branch }) {
            if (name == null || name in commits) continue
            val run = ofBranch.first()
            val own = commit(run.commitSha.orEmpty(), run.title.orEmpty(), run.author.orEmpty(), clock.hoursAgo(1.0))
            commits[name] = listOf(own) + main
            branches += branch(name, own)
        }
    }

    private fun CodeRepositoryState.addTags() {
        if (seed == null) {
            tags += commits.getValue(defaultBranch).filterIndexed { index, _ -> index in listOf(2, 9, 21) }.mapIndexed { index, commit ->
                CodeTag("v2.${3 - index}.0", commit.sha, commit.dateMs, commit.title, commit.author, null, true, "$web/releases/tag/v2.${3 - index}.0")
            }
        }
        tags += seed?.tags.orEmpty().map { tag ->
            val tagged = commits.values.flatten().firstOrNull { it.sha == tag.commitSha }
            CodeTag(
                name = tag.name,
                commitSha = tag.commitSha,
                dateMs = tag.date?.toEpochMilliseconds() ?: tagged?.dateMs,
                commitTitle = tagged?.title,
                commitAuthor = tagged?.author,
                message = tag.message,
                hasRelease = if (host == CodeHostKind.AZURE_DEV_OPS) null else true,
                webUrl = "$web/releases/tag/${tag.name}",
            )
        }
    }

    private fun commit(sha: String, title: String, author: String, date: Instant) =
        CodeCommit(sha, title, author, date.toEpochMilliseconds(), "$web/commit/$sha")

    private fun branch(name: String, commit: CodeCommit, isDefault: Boolean = false) = CodeBranch(
        name = name,
        commitSha = commit.sha,
        isDefault = isDefault,
        isProtected = isDefault || name.startsWith("release/"),
        lastCommitAuthor = commit.author,
        lastCommitAuthorLogin = null,
        lastCommitAtMs = commit.dateMs,
        lastCommitTitle = commit.title,
        aheadCount = if (host == CodeHostKind.AZURE_DEV_OPS && !isDefault) 1u else null,
        behindCount = if (host == CodeHostKind.AZURE_DEV_OPS && !isDefault) 0u else null,
        webUrl = "$web/tree/$name",
    )

    private fun headOf(number: Int) = fakeSha("$path#pull$number")

    // Runs and releases

    private fun CodeRepositoryState.addDeliveries() {
        workflows += when (host) {
            CodeHostKind.GIT_HUB -> listOf(
                CodeWorkflow("7001", "Release", ".github/workflows/release.yml", releaseInputs, "$web/actions/workflows/release.yml", false),
                CodeWorkflow("7000", "CI", ".github/workflows/ci.yml", emptyList(), "$web/actions/workflows/ci.yml", false),
            )

            CodeHostKind.GIT_LAB -> listOf(CodeWorkflow("pipeline", record.name, ".gitlab-ci.yml", emptyList(), "$web/-/pipelines/new", true))

            CodeHostKind.AZURE_DEV_OPS -> listOf(CodeWorkflow("30", "${record.name}-CI", "azure-pipelines.yml", emptyList(), web, true))
        }
        for (run in runs) if (run.id !in jobs) jobs[run.id] = listOf(defaultJob(run))
        if (host == CodeHostKind.GIT_HUB) {
            runs.firstOrNull { !it.status.isOver }?.let { pending[it.id] = listOf(CodePendingDeployment(PRODUCTION, "production", true)) }
        }
        if (host == CodeHostKind.GIT_LAB) addManualJobs()
        if (host == CodeHostKind.AZURE_DEV_OPS) return
        releases += tags.mapIndexed { index, tag ->
            val isPrerelease = "beta" in tag.name
            CodeRelease(
                id = if (host == CodeHostKind.GIT_HUB) "${RELEASE_IDS + index}" else tag.name,
                tagName = tag.name,
                name = "${record.name} ${tag.name.removePrefix("v")}",
                body = CodeHostTexts.RELEASE_NOTES,
                author = people.first(),
                publishedAtMs = clock.daysAgo(1.0 + index * 20.0).toEpochMilliseconds(),
                isPrerelease = isPrerelease,
                isDraft = false,
                isLatest = !isPrerelease && tags.take(index).all { "beta" in it.name },
                commitSha = tag.commitSha,
                assets = listOf(
                    CodeReleaseAsset("a$index", "${record.name}-${tag.name}.zip", 8_400_000, 120, "$web/releases/${tag.name}.zip", false),
                    CodeReleaseAsset("s$index", "Source code (zip)", null, null, "$web/archive/${tag.name}.zip", true),
                ),
                webUrl = "$web/releases/tag/${tag.name}",
            )
        }
    }

    /** A run that passed can still have jobs somebody has to start. One also needs an approval. */
    private fun CodeRepositoryState.addManualJobs() {
        val run = runs.firstOrNull { it.status == CodePipelineStatus.SUCCEEDED } ?: return

        fun manual(name: String) = defaultJob(run).copy(
            id = "${run.id}-$name",
            name = name,
            stage = "deploy",
            status = CodePipelineStatus.QUEUED,
            rawStatus = "manual",
            startedAtMs = null,
            finishedAtMs = null,
            steps = emptyList(),
            allowsFailure = true,
            hold = CodePipelineJobHold.MANUAL_APPROVAL,
        )
        val production = manual("deploy_production")
        jobs[run.id] = jobs[run.id].orEmpty() + production + manual("notify_testers")
        missingApprovals[production.id] = 1u
    }

    private fun defaultJob(run: CodePipelineRun) = CodePipelineJob(
        id = "${run.id}-job",
        runId = run.id,
        name = "build",
        stage = if (host == CodeHostKind.GIT_HUB) null else "build",
        status = run.status,
        rawStatus = run.rawStatus,
        startedAtMs = run.startedAtMs,
        finishedAtMs = run.finishedAtMs,
        webUrl = run.webUrl,
        steps = listOf(CodePipelineStep(1, "Checkout", run.status, null, emptyList()), CodePipelineStep(2, "Build", run.status, null, emptyList())),
        allowsFailure = false,
        hold = null,
        waitsFor = emptyList(),
        isPlaceholder = false,
        attempt = 1u,
    )

    // Pull requests

    private fun CodeRepositoryState.addPullRequests() {
        for ((index, seeded) in seededPullRequests.withIndex()) {
            val summary = seeded.toCore().copy(headSha = headOf(seeded.number))
            val blocks = when {
                seeded.isDraft -> listOf(CodeMergeBlock.Draft)
                path.endsWith("ledger-pocket") -> listOf(CodeMergeBlock.Conflicts, CodeMergeBlock.ChecksFailing)
                index == 1 -> listOf(CodeMergeBlock.ChecksPending, CodeMergeBlock.ApprovalsMissing(1u))
                else -> emptyList()
            }
            pullRequests += pullState(summary, blocks).apply { fill(index) }
        }
        pullRequests += List(CLOSED_PULL_REQUESTS) { index ->
            val number = seededPullRequests.size.let { if (it == 0) 40L else 40L - index }
            val at = clock.daysAgo(3.0 + index * 4).toEpochMilliseconds()
            val summary = CodePullRequest(
                number = number,
                title = commitTitles[(index + 3) % commitTitles.size],
                author = people[index % people.size],
                createdAtMs = at - DAY_MS,
                webUrl = pullUrl(number),
                isDraft = false,
                sourceBranch = "feature/$number",
                targetBranch = defaultBranch,
                requestedReviewers = emptyList(),
                headSha = headOf(number.toInt()),
                closure = if (index == 1) CodePullRequestClosure.CLOSED else CodePullRequestClosure.MERGED,
                closedAtMs = at,
            )
            pullState(summary, listOf(CodeMergeBlock.NotOpen)).apply { files += CodeHostTexts.changes(texts) }
        }.distinctBy { it.detail.number }
    }

    private fun pullUrl(number: Long) = "$web/${if (host == CodeHostKind.GIT_LAB) "-/merge_requests" else "pull"}/$number"

    private fun CodeRepositoryState.pullState(summary: CodePullRequest, blocks: List<CodeMergeBlock>): CodePullState {
        val changes = CodeHostTexts.changes(texts)
        val detail = CodePullRequestDetail(
            number = summary.number,
            title = summary.title,
            body = CodeHostTexts.PULL_REQUEST_BODY,
            author = summary.author,
            authorDisplayName = null,
            state = when {
                summary.closure == CodePullRequestClosure.MERGED -> CodePullRequestState.MERGED
                summary.closure == CodePullRequestClosure.CLOSED -> CodePullRequestState.CLOSED
                summary.isDraft -> CodePullRequestState.DRAFT
                else -> CodePullRequestState.OPEN
            },
            sourceBranch = summary.sourceBranch.orEmpty(),
            targetBranch = summary.targetBranch ?: defaultBranch,
            headSha = summary.headSha,
            baseSha = commits.getValue(defaultBranch).first().sha,
            startSha = null,
            latestIterationId = if (host == CodeHostKind.AZURE_DEV_OPS) 1L else null,
            createdAtMs = summary.createdAtMs,
            webUrl = summary.webUrl,
            isViewerAuthor = summary.author == user.login,
            mergeability = CodeMergeability(blocks, isUnknown = false),
            allowedMergeMethods = when (host) {
                CodeHostKind.GIT_HUB -> listOf(CodeMergeMethod.SQUASH, CodeMergeMethod.MERGE, CodeMergeMethod.REBASE)
                CodeHostKind.GIT_LAB -> listOf(CodeMergeMethod.MERGE, CodeMergeMethod.SQUASH)
                CodeHostKind.AZURE_DEV_OPS -> listOf(CodeMergeMethod.SQUASH, CodeMergeMethod.MERGE, CodeMergeMethod.REBASE_MERGE)
            },
            defaultMergeMethod = if (host == CodeHostKind.GIT_LAB) CodeMergeMethod.MERGE else CodeMergeMethod.SQUASH,
            deletesSourceBranchByDefault = true,
            changedFilesCount = changes.size.toUInt(),
            additions = changes.sumOf { it.additions ?: 0u },
            deletions = changes.sumOf { it.deletions ?: 0u },
            isFromFork = false,
            viewerCanBypassRules = host == CodeHostKind.GIT_HUB && blocks.isNotEmpty(),
        )
        return CodePullState(summary, detail)
    }

    private fun CodePullState.fill(index: Int) {
        files += CodeHostTexts.changes(texts)
        val other = people.first { it != detail.author }
        reviewers += listOf(
            reviewer(user.login, CodeReviewVerdict.PENDING, isViewer = true),
            reviewer(other, if (index == 1) CodeReviewVerdict.CHANGES_REQUESTED else CodeReviewVerdict.APPROVED),
        ).filterNot { it.isViewer && detail.isViewerAuthor }
        val at = (detail.createdAtMs ?: 0) + HOUR_MS
        val position = CodeReviewLinePosition(files.first().path, null, null, 4u, CodeReviewLineSide.NEW)
        threads += thread("line-1", CodeReviewThreadKind.LINE, position, comment("lc-1", other, "Can this be a constant?", at))
        threads += thread("review-1", CodeReviewThreadKind.REVIEW, null, comment("rv-1", other, "Nice work overall.", at, reviewers.last().verdict))
            .copy(canReply = false)
        threads += seed?.comments.orEmpty().filter { it.pullRequestNumber.toLong() == detail.number }.map { stored ->
            val place = stored.filePath?.let { CodeReviewLinePosition(it, null, null, stored.line?.toUInt(), CodeReviewLineSide.NEW) }
            val kind = if (place == null) CodeReviewThreadKind.GENERAL else CodeReviewThreadKind.LINE
            val written = comment(stored.id, stored.author.orEmpty(), stored.body, stored.createdAt.toEpochMilliseconds())
            thread(stored.id, kind, place, written).copy(canReply = place != null || host != CodeHostKind.GIT_HUB)
        }
        val removed = CodeReviewLinePosition(files.first().path, null, 3u, null, CodeReviewLineSide.OLD)
        threads += thread("line-2", CodeReviewThreadKind.LINE, removed, comment("lc-2", other, "Clearing everything was too much.", at + HOUR_MS))
            .copy(isResolved = if (host == CodeHostKind.GIT_HUB) null else true, isOutdated = true)
        threads.sortBy { it.comments.first().createdAtMs }
        runs += seededRuns.filter { it.branch == detail.sourceBranch }.map { it.toCore() }.ifEmpty {
            seededRuns.takeLast(1).map { it.toCore().copy(id = "${it.id}-pr${detail.number}", branch = detail.sourceBranch, commitSha = detail.headSha) }
        }
    }

    private fun reviewer(id: String, verdict: CodeReviewVerdict, isViewer: Boolean = false) =
        CodeReviewer(id, id, if (isViewer) user.displayName else null, verdict, isRequired = false, isViewer = isViewer, isTeam = false)

    private fun comment(id: String, author: String, body: String, at: Long, verdict: CodeReviewVerdict? = null) =
        CodeReviewComment(id, author, body, at, verdict, isViewer = author == user.login)

    private fun thread(id: String, kind: CodeReviewThreadKind, position: CodeReviewLinePosition?, comment: CodeReviewComment) =
        CodeReviewThread(id, kind, position, listOf(comment), if (host == CodeHostKind.GIT_HUB) null else false, isOutdated = false, canReply = true)

    // Issues

    private fun CodeRepositoryState.addIssues() {
        labels += listOf(CodeLabel("bug", "d73a4a"), CodeLabel("enhancement", "a2eeef"), CodeLabel("documentation", "0075ca"))
            .map { if (host == CodeHostKind.AZURE_DEV_OPS) it.copy(colorHex = null) else it }
        issues += issueTitles.mapIndexed { index, title ->
            val number = 60L - index
            val isClosed = index >= OPEN_ISSUES
            val updated = clock.hoursAgo(2.0 + index * 9)
            val hasTasks = index == 0
            CodeIssue(
                number = number,
                title = title,
                state = if (isClosed) CodeIssueState.CLOSED else CodeIssueState.OPEN,
                closeReason = if (isClosed && host == CodeHostKind.GIT_HUB) CodeIssueCloseReason.COMPLETED else null,
                author = if (index == 1) user.login else people[index % people.size],
                labels = listOf(labels[index % labels.size]),
                assignees = if (index % 2 == 0) listOf(user.login) else listOf(people[1]),
                createdAtMs = clock.daysAgo(2.0 + index).toEpochMilliseconds(),
                updatedAtMs = updated.toEpochMilliseconds(),
                closedAtMs = if (isClosed) updated.toEpochMilliseconds() else null,
                commentCount = if (hasTasks) 2u else 0u,
                body = if (hasTasks) CodeHostTexts.ISSUE_WITH_TASKS else "It happens on every start. Steps are in the title.",
                taskProgress = if (hasTasks) CodeTaskProgress(1u, 3u) else null,
                subIssues = emptyList(),
                subIssueProgress = null,
                webUrl = "$web/issues/$number",
                workItem = if (host == CodeHostKind.AZURE_DEV_OPS) workItem(index, isClosed) else null,
            )
        }
        val parent = issues.first()
        if (host != CodeHostKind.GIT_LAB) {
            val children = issues.drop(OPEN_ISSUES - 1).take(2).map { CodeIssueReference(it.number, it.title, it.state, it.webUrl) }
            issues[0] = parent.copy(subIssues = children, subIssueProgress = CodeTaskProgress(1u, 2u))
        }
        issueComments[parent.number] = listOf(
            CodeIssueComment("ic-1", people[1], "I can reproduce it on **Android 16**.", clock.hoursAgo(20.0).toEpochMilliseconds(), null),
            CodeIssueComment("ic-2", people[2], "The fix is ready for review.", clock.hoursAgo(2.0).toEpochMilliseconds(), null),
        )
    }

    private fun workItem(index: Int, isClosed: Boolean): CodeWorkItemFields {
        val state = if (isClosed) "Closed" else listOf("New", "Active")[index % 2]
        return CodeWorkItemFields(listOf("Bug", "User Story", "Task")[index % 3], state, "Mobile", "Mobile\\Sprint 12")
    }

    // Settings

    private fun CodeRepositoryState.addSettings() {
        val isPublic = record.visibility == CodeRepositoryVisibility.PUBLIC
        // A private repository without a paid plan has no branch protection: one of the three shows how that looks.
        val needsPlan = path.endsWith("ledger-pocket")
        val protection = GitHubBranchProtection(defaultBranch, statusChecks = listOf("CI"), requireStatusChecks = true)
        if (!needsPlan) rules[defaultBranch] = CodeBranchRules.GitHub(protection)
        val flags = CodeSettingFlag.entries.filter { it.ordinal <= CodeSettingFlag.PUSH_PROTECTION.ordinal }
        settings = CodeRepositorySettings(
            name = record.name,
            description = record.summary,
            homepage = "https://northwind.example",
            topics = listOf("maps", "offline", "hiking"),
            defaultBranch = defaultBranch,
            visibility = record.visibility,
            isArchived = false,
            roleName = "Admin",
            access = CodeSettingsAccess.CAN_EDIT,
            deniedPermissions = emptyList(),
            canArchive = true,
            flags = flags.map { CodeSettingFlagValue(it, isOn = it in defaultFlags || (isPublic && it == CodeSettingFlag.SECRET_SCANNING)) },
            hostSettings = CodeHostSettings.GitHub(
                GitHubSettings(
                    merge = GitHubMergeSettings(
                        allowMergeCommit = true,
                        allowSquashMerge = true,
                        allowRebaseMerge = false,
                        squashTitle = GitHubSquashTitle.PULL_REQUEST_TITLE,
                        squashMessage = GitHubSquashMessage.COMMIT_MESSAGES,
                        mergeTitle = GitHubMergeTitle.MERGE_MESSAGE,
                        mergeMessage = GitHubMergeMessage.PULL_REQUEST_TITLE,
                    ),
                    isOrganizationOwned = true,
                    activeRulesets = if (needsPlan) null else 1u,
                    defaultBranchProtection = protection.takeUnless { needsPlan },
                    protectionNeedsPaidPlan = needsPlan,
                ),
            ),
        )
    }

    private companion object {
        const val MAIN_COMMITS = 74
        const val CONTRIBUTORS_PER_NAME = 6
        val contributorNames = listOf("amelie", "bruno", "chiara", "deepa", "emil", "farah", "goran")
        const val HOURS_BETWEEN_COMMITS = 11
        const val CLOSED_PULL_REQUESTS = 3
        const val OPEN_ISSUES = 4
        const val PRODUCTION = 501L
        const val RELEASE_IDS = 88_000
        const val HOUR_MS = 3_600_000L
        const val DAY_MS = 24 * HOUR_MS
        val azureNames = mapOf("avery-j" to "Jordan Avery", "mateus-r" to "Mateus Rocha", "lukas-k" to "Lukas Keller")
        val defaultFlags =
            setOf(CodeSettingFlag.ISSUES, CodeSettingFlag.WIKI, CodeSettingFlag.DELETE_BRANCH_ON_MERGE, CodeSettingFlag.DEPENDABOT_ALERTS)
        val releaseInputs = listOf(
            CodeWorkflowInput("version", "The version to release", CodeWorkflowInputKind.TEXT, null, emptyList(), isRequired = true),
            CodeWorkflowInput("track", "Where it goes", CodeWorkflowInputKind.CHOICE, "beta", listOf("beta", "production"), isRequired = true),
            CodeWorkflowInput("notify", "Tell the team", CodeWorkflowInputKind.BOOLEAN, "true", emptyList(), isRequired = false),
            CodeWorkflowInput("rollout", "Percentage of people", CodeWorkflowInputKind.NUMBER, "10", emptyList(), isRequired = false),
        )
        val commitTitles = listOf(
            "Map style picker",
            "Keep the camera where it was after a rotation",
            "Update the translations",
            "Read elevation from the tile header",
            "Fix the crash when a route has one point",
            "Move the settings to their own module",
            "Faster cold start",
            "Bump dependencies",
        )
        val issueTitles = listOf(
            "Offline maps are lost after an update",
            "Show the remaining distance on the lock screen",
            "The compass jumps near metal bridges",
            "Document how tiles are cached",
            "Export a route as GPX",
            "Crash when the disk is full",
        )
    }
}

// Only the core reads these from a host, so it has no way back from the models of the app.

private fun StoredComment.toCore() = CodeComment(
    id = id,
    pullRequestNumber = pullRequestNumber.toLong(),
    author = author,
    body = body,
    filePath = filePath,
    line = line?.toUInt(),
    createdAtMs = createdAt.toEpochMilliseconds(),
    webUrl = webUrl,
)

private fun StoredEvent.toCore() = CodeActivityEvent(
    id = id,
    kind = CodeActivityKind.valueOf(kind.takeIf { it != StoredKind.UNKNOWN }?.name ?: "PUSH"),
    actor = actor,
    reference = ref,
    title = title,
    number = number?.toLong(),
    dateMs = date.toEpochMilliseconds(),
    webUrl = webUrl,
    commitCount = commitCount?.toUInt(),
)
