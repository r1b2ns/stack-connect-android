package one.zerosixteen.stackconnect.core.model

import kotlin.time.Instant

/** Where a feed event or an inbox item opens. The repository is the item's `repositoryPath`. */
sealed interface CodeFeedTarget {
    /** [commentId]: the comment to scroll to. [opensReview]: open the review composer: a review was asked for. */
    data class PullRequest(val number: Int, val commentId: String? = null, val opensReview: Boolean = false) : CodeFeedTarget

    data class Issue(val number: Int, val commentId: String? = null) : CodeFeedTarget

    /** GitHub notifications name a release by id only. */
    data class Release(val tag: String? = null, val releaseId: String? = null) : CodeFeedTarget

    data class Push(val reference: CodePushReference) : CodeFeedTarget

    /** `runId` is `null` when the host does not say which. */
    data class Run(val runId: String? = null, val jobId: String? = null) : CodeFeedTarget

    data class Commit(val sha: String) : CodeFeedTarget

    data class Repository(val path: String) : CodeFeedTarget

    /** Nothing in the app shows it: the host's page. */
    data class Web(val url: String) : CodeFeedTarget
}

enum class CodeFeedEventKind {
    PULL_REQUEST_OPENED,
    PULL_REQUEST_MERGED,
    PULL_REQUEST_CLOSED,
    PULL_REQUEST_COMMENT,
    PULL_REQUEST_REVIEW,
    ISSUE_OPENED,
    ISSUE_CLOSED,
    ISSUE_COMMENT,
    RELEASE_PUBLISHED,
    PUSH,
    BRANCH_CREATED,
    TAG_CREATED,
    STAR,
    FORK,
}

/** The chips of the activity feed. */
enum class CodeFeedCategory {
    PULL_REQUESTS,
    RELEASES,
    STARS_AND_FORKS,

    /** Only under "all". */
    OTHER,
}

/** One event of the activity feed: `actor` did `kind` to `subject`. */
data class CodeFeedEvent(
    val id: String,
    val kind: CodeFeedEventKind,
    /** The chip it falls under. */
    val category: CodeFeedCategory,
    val actor: String? = null,
    val actorAvatarUrl: String? = null,
    val repositoryPath: String,
    /** `#953`, a tag, a branch, a fork's path; `null` for a star. */
    val subject: String? = null,
    /** A title, a release name, a comment's start. */
    val excerpt: String? = null,
    val date: Instant,
    val target: CodeFeedTarget,
    val webUrl: String? = null,
)

/** Why an inbox item is there. */
enum class CodeInboxReason {
    REVIEW_REQUESTED,
    CI_FAILED,
    MENTION,
    AUTHOR,
    WATCHING,
    ASSIGNED,
    COMMENT,
    STATE_CHANGE,
    APPROVAL_REQUIRED,
    OTHER,
}

enum class CodeInboxSubjectKind { PULL_REQUEST, ISSUE, RELEASE, COMMIT, RUN, DISCUSSION, OTHER }

/** A GitHub notification, a GitLab to-do or something pending on Azure DevOps (which has no read state: always unread). */
data class CodeInboxItem(
    val id: String,
    val repositoryPath: String,
    val title: String,
    val reason: CodeInboxReason,
    /** The viewer takes part in it: the Participating chip. */
    val isParticipating: Boolean = false,
    val subjectKind: CodeInboxSubjectKind,
    val isUnread: Boolean = false,
    val updatedAt: Instant? = null,
    val target: CodeFeedTarget,
    val webUrl: String? = null,
    val canMarkRead: Boolean = false,
)

enum class CodeInboxFilter { UNREAD, PARTICIPATING, ALL }
