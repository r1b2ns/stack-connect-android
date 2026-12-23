package one.zerosixteen.stackconnect.core.fakedata.backend

import io.github.r1b2ns.stackcore.CodeDiscoveredRepository
import io.github.r1b2ns.stackcore.CodeFeedCategory
import io.github.r1b2ns.stackcore.CodeFeedEvent
import io.github.r1b2ns.stackcore.CodeFeedEventKind
import io.github.r1b2ns.stackcore.CodeFeedTarget
import io.github.r1b2ns.stackcore.CodeHostKind
import io.github.r1b2ns.stackcore.CodeHostRepository
import io.github.r1b2ns.stackcore.CodeInboxItem
import io.github.r1b2ns.stackcore.CodeInboxReason
import io.github.r1b2ns.stackcore.CodeInboxSubjectKind
import io.github.r1b2ns.stackcore.CodePipelineStatus
import io.github.r1b2ns.stackcore.CodePullRequestState
import io.github.r1b2ns.stackcore.CodePushReference
import io.github.r1b2ns.stackcore.CodeRepositoryExtras
import io.github.r1b2ns.stackcore.CodeRepositoryVisibility
import one.zerosixteen.stackconnect.core.fakedata.FakeClock
import one.zerosixteen.stackconnect.core.fakedata.GITHUB_WEB
import one.zerosixteen.stackconnect.core.fakedata.GITLAB_WEB

/** Repositories of nobody, for the search and the stars: more than one page of them. */
internal fun communityRepositories(host: CodeHostKind, clock: FakeClock): List<CodeDiscoveredRepository> {
    val owners = listOf("contoso", "fabrikam", "tailspin")
    val names = listOf("map-kit", "gpx-reader", "tile-server", "compass", "route-planner", "weather-cli")
    val languages = listOf("Kotlin", "Swift", "Rust", "TypeScript")
    val web = if (host == CodeHostKind.GIT_LAB) GITLAB_WEB else GITHUB_WEB
    return owners.flatMap { owner -> names.map { owner to it } }.flatMapIndexed { index, (owner, name) ->
        listOf(name, "$name-samples").mapIndexed { variant, full ->
            val stars = (4_000 - index * 190 - variant * 90).coerceAtLeast(3).toUInt()
            CodeDiscoveredRepository(
                CodeHostRepository(
                    host = host,
                    externalId = "community-$index-$variant",
                    fullPath = "$owner/$full",
                    name = full,
                    defaultBranch = "main",
                    webUrl = "$web/$owner/$full",
                    visibility = CodeRepositoryVisibility.PUBLIC,
                    lastActivityAtMs = clock.daysAgo(index + variant * 0.5).toEpochMilliseconds(),
                    summary = "Open source tools for maps and trails.",
                ),
                CodeRepositoryExtras(
                    stars = stars,
                    forks = stars / 9u,
                    watchers = null,
                    license = "Apache-2.0",
                    website = null,
                    language = languages[index % languages.size],
                    openIssues = 3u,
                    isStarred = index < STARRED && variant == 0,
                    isWatching = false,
                    forkedFrom = null,
                    parent = null,
                ),
            )
        }
    }
}

private const val STARRED = 3

/** What waits for the user: one item of each kind a host sends. */
internal fun inboxOf(repositories: List<CodeRepositoryState>, clock: FakeClock, canMarkRead: Boolean): List<CodeInboxItem> {
    val first = repositories.first()
    val pull = first.pullRequests.firstOrNull { it.detail.state == CodePullRequestState.OPEN }?.detail
    val issue = first.issues.first()
    val run = repositories.firstNotNullOfOrNull { state -> state.runs.firstOrNull { it.status == CodePipelineStatus.FAILED }?.let { state to it } }
    val release = first.releases.firstOrNull()

    fun item(id: String, repository: CodeRepositoryState, title: String, reason: CodeInboxReason, hoursAgo: Double, target: CodeFeedTarget) =
        CodeInboxItem(
            id = id,
            repositoryPath = repository.record.fullPath,
            title = title,
            reason = reason,
            isParticipating = reason != CodeInboxReason.WATCHING,
            subjectKind = when (target) {
                is CodeFeedTarget.PullRequest -> CodeInboxSubjectKind.PULL_REQUEST
                is CodeFeedTarget.Issue -> CodeInboxSubjectKind.ISSUE
                is CodeFeedTarget.Release -> CodeInboxSubjectKind.RELEASE
                is CodeFeedTarget.Run -> CodeInboxSubjectKind.RUN
                else -> CodeInboxSubjectKind.OTHER
            },
            isUnread = !canMarkRead || hoursAgo < HOURS_UNREAD,
            updatedAtMs = clock.hoursAgo(hoursAgo).toEpochMilliseconds(),
            target = target,
            webUrl = repository.record.webUrl,
            canMarkRead = canMarkRead,
        )
    return listOfNotNull(
        pull?.let {
            item("n1", first, it.title, CodeInboxReason.REVIEW_REQUESTED, 0.5, CodeFeedTarget.PullRequest(it.number, null, opensReview = true))
        },
        run?.let { (state, failed) ->
            item("n2", state, "${failed.name} failed on ${failed.branch}", CodeInboxReason.CI_FAILED, 1.3, CodeFeedTarget.Run(failed.id, null))
        },
        item("n3", first, issue.title, CodeInboxReason.MENTION, 6.0, CodeFeedTarget.Issue(issue.number, "ic-2")),
        release?.let { item("n4", first, it.name.orEmpty(), CodeInboxReason.WATCHING, 30.0, CodeFeedTarget.Release(it.tagName, it.id)) },
    )
}

private const val HOURS_UNREAD = 24

/** What the people around the account did. */
internal fun feedOf(repositories: List<CodeRepositoryState>, clock: FakeClock): List<CodeFeedEvent> = repositories
    .flatMap { state ->
        val sign = if (state.record.host == CodeHostKind.GIT_LAB) "!" else "#"
        val pulls = state.pullRequests.map { pull ->
            val isMerged = pull.detail.state == CodePullRequestState.MERGED
            val kind = if (isMerged) CodeFeedEventKind.PULL_REQUEST_MERGED else CodeFeedEventKind.PULL_REQUEST_OPENED
            val at = if (isMerged) pull.summary.closedAtMs else pull.summary.createdAtMs
            val target = CodeFeedTarget.PullRequest(pull.detail.number, null, opensReview = false)
            event(state, "pull-${pull.detail.number}", kind, pull.detail.author, "$sign${pull.detail.number}", pull.detail.title, at, target)
        }
        val releases = state.releases.map {
            event(state, "release-${it.id}", CodeFeedEventKind.RELEASE_PUBLISHED, it.author, it.tagName, it.name, it.publishedAtMs, CodeFeedTarget.Release(it.tagName, it.id))
        }
        val star = event(
            state,
            "star",
            CodeFeedEventKind.STAR,
            "lukas-k",
            null,
            null,
            clock.hoursAgo(7.0).toEpochMilliseconds(),
            CodeFeedTarget.Repository(state.record.fullPath),
        )
        val commits = state.commits.getValue(state.defaultBranch)
        val push = CodePushReference(
            branch = state.defaultBranch,
            beforeSha = commits.getOrNull(PUSHED)?.sha,
            headSha = commits.first().sha,
            pushId = null,
            actor = commits.first().author,
            dateMs = commits.first().dateMs,
            commitCount = PUSHED.toUInt(),
        )
        val pushed = event(
            state,
            "push",
            CodeFeedEventKind.PUSH,
            push.actor,
            push.branch,
            commits.first().title,
            push.dateMs,
            CodeFeedTarget.Push(push),
        )
        pulls + releases + star + pushed
    }.sortedByDescending { it.dateMs }

private const val PUSHED = 3

private fun event(
    state: CodeRepositoryState,
    id: String,
    kind: CodeFeedEventKind,
    actor: String?,
    subject: String?,
    excerpt: String?,
    at: Long?,
    target: CodeFeedTarget,
) = CodeFeedEvent(
    id = "${state.record.externalId}-$id",
    kind = kind,
    category = when (kind) {
        CodeFeedEventKind.STAR, CodeFeedEventKind.FORK -> CodeFeedCategory.STARS_AND_FORKS
        CodeFeedEventKind.RELEASE_PUBLISHED -> CodeFeedCategory.RELEASES
        CodeFeedEventKind.PUSH -> CodeFeedCategory.OTHER
        else -> CodeFeedCategory.PULL_REQUESTS
    },
    actor = actor,
    actorAvatarUrl = null,
    repositoryPath = state.record.fullPath,
    subject = subject,
    excerpt = excerpt,
    dateMs = at ?: 0,
    target = target,
    webUrl = state.record.webUrl,
)
