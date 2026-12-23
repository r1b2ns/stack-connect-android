package one.zerosixteen.stackconnect.core.providers.codehosts.core

import one.zerosixteen.stackconnect.core.model.CodeFeedCategory
import one.zerosixteen.stackconnect.core.model.CodeFeedEvent
import one.zerosixteen.stackconnect.core.model.CodeFeedEventKind
import one.zerosixteen.stackconnect.core.model.CodeFeedTarget
import one.zerosixteen.stackconnect.core.model.CodeInboxFilter
import one.zerosixteen.stackconnect.core.model.CodeInboxItem
import one.zerosixteen.stackconnect.core.model.CodeInboxReason
import one.zerosixteen.stackconnect.core.model.CodeInboxSubjectKind
import kotlin.time.Instant
import io.github.r1b2ns.stackcore.CodeFeedCategory as CoreCodeFeedCategory
import io.github.r1b2ns.stackcore.CodeFeedEvent as CoreCodeFeedEvent
import io.github.r1b2ns.stackcore.CodeFeedEventKind as CoreCodeFeedEventKind
import io.github.r1b2ns.stackcore.CodeFeedTarget as CoreCodeFeedTarget
import io.github.r1b2ns.stackcore.CodeInboxFilter as CoreCodeInboxFilter
import io.github.r1b2ns.stackcore.CodeInboxItem as CoreCodeInboxItem
import io.github.r1b2ns.stackcore.CodeInboxReason as CoreCodeInboxReason
import io.github.r1b2ns.stackcore.CodeInboxSubjectKind as CoreCodeInboxSubjectKind

fun CoreCodeFeedTarget.toModel(): CodeFeedTarget = when (this) {
    is CoreCodeFeedTarget.PullRequest -> CodeFeedTarget.PullRequest(number.toInt(), commentId, opensReview)
    is CoreCodeFeedTarget.Issue -> CodeFeedTarget.Issue(number.toInt(), commentId)
    is CoreCodeFeedTarget.Release -> CodeFeedTarget.Release(tag, releaseId)
    is CoreCodeFeedTarget.Push -> CodeFeedTarget.Push(reference.toModel())
    is CoreCodeFeedTarget.Run -> CodeFeedTarget.Run(runId, jobId)
    is CoreCodeFeedTarget.Commit -> CodeFeedTarget.Commit(sha)
    is CoreCodeFeedTarget.Repository -> CodeFeedTarget.Repository(path)
    is CoreCodeFeedTarget.Web -> CodeFeedTarget.Web(url)
}

fun CodeFeedTarget.toCore(): CoreCodeFeedTarget = when (this) {
    is CodeFeedTarget.PullRequest -> CoreCodeFeedTarget.PullRequest(number.toLong(), commentId, opensReview)
    is CodeFeedTarget.Issue -> CoreCodeFeedTarget.Issue(number.toLong(), commentId)
    is CodeFeedTarget.Release -> CoreCodeFeedTarget.Release(tag, releaseId)
    is CodeFeedTarget.Push -> CoreCodeFeedTarget.Push(reference.toCore())
    is CodeFeedTarget.Run -> CoreCodeFeedTarget.Run(runId, jobId)
    is CodeFeedTarget.Commit -> CoreCodeFeedTarget.Commit(sha)
    is CodeFeedTarget.Repository -> CoreCodeFeedTarget.Repository(path)
    is CodeFeedTarget.Web -> CoreCodeFeedTarget.Web(url)
}

fun CoreCodeFeedEventKind.toModel(): CodeFeedEventKind = when (this) {
    CoreCodeFeedEventKind.PULL_REQUEST_OPENED -> CodeFeedEventKind.PULL_REQUEST_OPENED
    CoreCodeFeedEventKind.PULL_REQUEST_MERGED -> CodeFeedEventKind.PULL_REQUEST_MERGED
    CoreCodeFeedEventKind.PULL_REQUEST_CLOSED -> CodeFeedEventKind.PULL_REQUEST_CLOSED
    CoreCodeFeedEventKind.PULL_REQUEST_COMMENT -> CodeFeedEventKind.PULL_REQUEST_COMMENT
    CoreCodeFeedEventKind.PULL_REQUEST_REVIEW -> CodeFeedEventKind.PULL_REQUEST_REVIEW
    CoreCodeFeedEventKind.ISSUE_OPENED -> CodeFeedEventKind.ISSUE_OPENED
    CoreCodeFeedEventKind.ISSUE_CLOSED -> CodeFeedEventKind.ISSUE_CLOSED
    CoreCodeFeedEventKind.ISSUE_COMMENT -> CodeFeedEventKind.ISSUE_COMMENT
    CoreCodeFeedEventKind.RELEASE_PUBLISHED -> CodeFeedEventKind.RELEASE_PUBLISHED
    CoreCodeFeedEventKind.PUSH -> CodeFeedEventKind.PUSH
    CoreCodeFeedEventKind.BRANCH_CREATED -> CodeFeedEventKind.BRANCH_CREATED
    CoreCodeFeedEventKind.TAG_CREATED -> CodeFeedEventKind.TAG_CREATED
    CoreCodeFeedEventKind.STAR -> CodeFeedEventKind.STAR
    CoreCodeFeedEventKind.FORK -> CodeFeedEventKind.FORK
}

fun CoreCodeFeedCategory.toModel(): CodeFeedCategory = when (this) {
    CoreCodeFeedCategory.PULL_REQUESTS -> CodeFeedCategory.PULL_REQUESTS
    CoreCodeFeedCategory.RELEASES -> CodeFeedCategory.RELEASES
    CoreCodeFeedCategory.STARS_AND_FORKS -> CodeFeedCategory.STARS_AND_FORKS
    CoreCodeFeedCategory.OTHER -> CodeFeedCategory.OTHER
}

fun CoreCodeFeedEvent.toModel() = CodeFeedEvent(
    id = id,
    kind = kind.toModel(),
    category = category.toModel(),
    actor = actor,
    actorAvatarUrl = actorAvatarUrl,
    repositoryPath = repositoryPath,
    subject = subject,
    excerpt = excerpt,
    date = Instant.fromEpochMilliseconds(dateMs),
    target = target.toModel(),
    webUrl = webUrl,
)

fun CoreCodeInboxReason.toModel(): CodeInboxReason = when (this) {
    CoreCodeInboxReason.REVIEW_REQUESTED -> CodeInboxReason.REVIEW_REQUESTED
    CoreCodeInboxReason.CI_FAILED -> CodeInboxReason.CI_FAILED
    CoreCodeInboxReason.MENTION -> CodeInboxReason.MENTION
    CoreCodeInboxReason.AUTHOR -> CodeInboxReason.AUTHOR
    CoreCodeInboxReason.WATCHING -> CodeInboxReason.WATCHING
    CoreCodeInboxReason.ASSIGNED -> CodeInboxReason.ASSIGNED
    CoreCodeInboxReason.COMMENT -> CodeInboxReason.COMMENT
    CoreCodeInboxReason.STATE_CHANGE -> CodeInboxReason.STATE_CHANGE
    CoreCodeInboxReason.APPROVAL_REQUIRED -> CodeInboxReason.APPROVAL_REQUIRED
    CoreCodeInboxReason.OTHER -> CodeInboxReason.OTHER
}

fun CodeInboxReason.toCore(): CoreCodeInboxReason = when (this) {
    CodeInboxReason.REVIEW_REQUESTED -> CoreCodeInboxReason.REVIEW_REQUESTED
    CodeInboxReason.CI_FAILED -> CoreCodeInboxReason.CI_FAILED
    CodeInboxReason.MENTION -> CoreCodeInboxReason.MENTION
    CodeInboxReason.AUTHOR -> CoreCodeInboxReason.AUTHOR
    CodeInboxReason.WATCHING -> CoreCodeInboxReason.WATCHING
    CodeInboxReason.ASSIGNED -> CoreCodeInboxReason.ASSIGNED
    CodeInboxReason.COMMENT -> CoreCodeInboxReason.COMMENT
    CodeInboxReason.STATE_CHANGE -> CoreCodeInboxReason.STATE_CHANGE
    CodeInboxReason.APPROVAL_REQUIRED -> CoreCodeInboxReason.APPROVAL_REQUIRED
    CodeInboxReason.OTHER -> CoreCodeInboxReason.OTHER
}

fun CoreCodeInboxSubjectKind.toModel(): CodeInboxSubjectKind = when (this) {
    CoreCodeInboxSubjectKind.PULL_REQUEST -> CodeInboxSubjectKind.PULL_REQUEST
    CoreCodeInboxSubjectKind.ISSUE -> CodeInboxSubjectKind.ISSUE
    CoreCodeInboxSubjectKind.RELEASE -> CodeInboxSubjectKind.RELEASE
    CoreCodeInboxSubjectKind.COMMIT -> CodeInboxSubjectKind.COMMIT
    CoreCodeInboxSubjectKind.RUN -> CodeInboxSubjectKind.RUN
    CoreCodeInboxSubjectKind.DISCUSSION -> CodeInboxSubjectKind.DISCUSSION
    CoreCodeInboxSubjectKind.OTHER -> CodeInboxSubjectKind.OTHER
}

fun CodeInboxSubjectKind.toCore(): CoreCodeInboxSubjectKind = when (this) {
    CodeInboxSubjectKind.PULL_REQUEST -> CoreCodeInboxSubjectKind.PULL_REQUEST
    CodeInboxSubjectKind.ISSUE -> CoreCodeInboxSubjectKind.ISSUE
    CodeInboxSubjectKind.RELEASE -> CoreCodeInboxSubjectKind.RELEASE
    CodeInboxSubjectKind.COMMIT -> CoreCodeInboxSubjectKind.COMMIT
    CodeInboxSubjectKind.RUN -> CoreCodeInboxSubjectKind.RUN
    CodeInboxSubjectKind.DISCUSSION -> CoreCodeInboxSubjectKind.DISCUSSION
    CodeInboxSubjectKind.OTHER -> CoreCodeInboxSubjectKind.OTHER
}

fun CoreCodeInboxItem.toModel() = CodeInboxItem(
    id = id,
    repositoryPath = repositoryPath,
    title = title,
    reason = reason.toModel(),
    isParticipating = isParticipating,
    subjectKind = subjectKind.toModel(),
    isUnread = isUnread,
    updatedAt = updatedAtMs?.let { Instant.fromEpochMilliseconds(it) },
    target = target.toModel(),
    webUrl = webUrl,
    canMarkRead = canMarkRead,
)

fun CodeInboxItem.toCore() = CoreCodeInboxItem(
    id = id,
    repositoryPath = repositoryPath,
    title = title,
    reason = reason.toCore(),
    isParticipating = isParticipating,
    subjectKind = subjectKind.toCore(),
    isUnread = isUnread,
    updatedAtMs = updatedAt?.toEpochMilliseconds(),
    target = target.toCore(),
    webUrl = webUrl,
    canMarkRead = canMarkRead,
)

fun CodeInboxFilter.toCore(): CoreCodeInboxFilter = when (this) {
    CodeInboxFilter.UNREAD -> CoreCodeInboxFilter.UNREAD
    CodeInboxFilter.PARTICIPATING -> CoreCodeInboxFilter.PARTICIPATING
    CodeInboxFilter.ALL -> CoreCodeInboxFilter.ALL
}
