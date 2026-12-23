package one.zerosixteen.stackconnect.core.providers.codehosts.core

import one.zerosixteen.stackconnect.core.model.CodeBranch
import one.zerosixteen.stackconnect.core.model.CodeCommit
import one.zerosixteen.stackconnect.core.model.CodeCommitDetail
import one.zerosixteen.stackconnect.core.model.CodeDiff
import one.zerosixteen.stackconnect.core.model.CodeDiffHunk
import one.zerosixteen.stackconnect.core.model.CodeDiffLine
import one.zerosixteen.stackconnect.core.model.CodeDiffLineKind
import one.zerosixteen.stackconnect.core.model.CodeFileChange
import one.zerosixteen.stackconnect.core.model.CodeFileChangeKind
import one.zerosixteen.stackconnect.core.model.CodePushDetail
import one.zerosixteen.stackconnect.core.model.CodePushReference
import one.zerosixteen.stackconnect.core.model.CodeRef
import one.zerosixteen.stackconnect.core.model.CodeRefKind
import one.zerosixteen.stackconnect.core.model.CodeTagDraft
import one.zerosixteen.stackconnect.core.model.CodeTagNameIssue
import one.zerosixteen.stackconnect.core.model.CodeVersionBump
import one.zerosixteen.stackconnect.core.model.CodeVersionSuggestion
import one.zerosixteen.stackconnect.core.model.CodeVersionSuggestions
import kotlin.time.Instant
import io.github.r1b2ns.stackcore.CodeBranch as CoreCodeBranch
import io.github.r1b2ns.stackcore.CodeCommit as CoreCodeCommit
import io.github.r1b2ns.stackcore.CodeCommitDetail as CoreCodeCommitDetail
import io.github.r1b2ns.stackcore.CodeDiff as CoreCodeDiff
import io.github.r1b2ns.stackcore.CodeDiffHunk as CoreCodeDiffHunk
import io.github.r1b2ns.stackcore.CodeDiffLine as CoreCodeDiffLine
import io.github.r1b2ns.stackcore.CodeDiffLineKind as CoreCodeDiffLineKind
import io.github.r1b2ns.stackcore.CodeFileChange as CoreCodeFileChange
import io.github.r1b2ns.stackcore.CodeFileChangeKind as CoreCodeFileChangeKind
import io.github.r1b2ns.stackcore.CodePushDetail as CoreCodePushDetail
import io.github.r1b2ns.stackcore.CodePushReference as CoreCodePushReference
import io.github.r1b2ns.stackcore.CodeRef as CoreCodeRef
import io.github.r1b2ns.stackcore.CodeRefKind as CoreCodeRefKind
import io.github.r1b2ns.stackcore.CodeTagDraft as CoreCodeTagDraft
import io.github.r1b2ns.stackcore.CodeTagNameIssue as CoreCodeTagNameIssue
import io.github.r1b2ns.stackcore.CodeVersionBump as CoreCodeVersionBump
import io.github.r1b2ns.stackcore.CodeVersionSuggestion as CoreCodeVersionSuggestion
import io.github.r1b2ns.stackcore.CodeVersionSuggestions as CoreCodeVersionSuggestions

fun CodeRefKind.toCore(): CoreCodeRefKind = when (this) {
    CodeRefKind.BRANCH -> CoreCodeRefKind.BRANCH
    CodeRefKind.TAG -> CoreCodeRefKind.TAG
}

fun CodeRef.toCore() = CoreCodeRef(name, kind.toCore())

fun CoreCodeBranch.toModel() = CodeBranch(
    name = name,
    commitSha = commitSha,
    isDefault = isDefault,
    isProtected = isProtected,
    lastCommitAuthor = lastCommitAuthor,
    lastCommitAuthorLogin = lastCommitAuthorLogin,
    lastCommitAt = lastCommitAtMs?.let { Instant.fromEpochMilliseconds(it) },
    lastCommitTitle = lastCommitTitle,
    aheadCount = aheadCount?.toInt(),
    behindCount = behindCount?.toInt(),
    webUrl = webUrl,
)

fun CoreCodeCommit.toModel() = CodeCommit(
    sha = sha,
    title = title,
    author = author,
    date = dateMs?.let { Instant.fromEpochMilliseconds(it) },
    webUrl = webUrl,
)

fun CodeCommit.toCore() = CoreCodeCommit(
    sha = sha,
    title = title,
    author = author,
    dateMs = date?.toEpochMilliseconds(),
    webUrl = webUrl,
)

fun CoreCodeCommitDetail.toModel() = CodeCommitDetail(
    commit = commit.toModel(),
    message = message,
    authorLogin = authorLogin,
    authorEmail = authorEmail,
    parentShas = parentShas,
    files = files.map { it.toModel() },
    filesTruncated = filesTruncated,
)

fun CodeCommitDetail.toCore() = CoreCodeCommitDetail(
    commit = commit.toCore(),
    message = message,
    authorLogin = authorLogin,
    authorEmail = authorEmail,
    parentShas = parentShas,
    files = files.map { it.toCore() },
    filesTruncated = filesTruncated,
)

fun CoreCodeFileChangeKind.toModel(): CodeFileChangeKind = when (this) {
    CoreCodeFileChangeKind.ADDED -> CodeFileChangeKind.ADDED
    CoreCodeFileChangeKind.MODIFIED -> CodeFileChangeKind.MODIFIED
    CoreCodeFileChangeKind.DELETED -> CodeFileChangeKind.DELETED
    CoreCodeFileChangeKind.RENAMED -> CodeFileChangeKind.RENAMED
}

fun CodeFileChangeKind.toCore(): CoreCodeFileChangeKind = when (this) {
    CodeFileChangeKind.ADDED -> CoreCodeFileChangeKind.ADDED
    CodeFileChangeKind.MODIFIED -> CoreCodeFileChangeKind.MODIFIED
    CodeFileChangeKind.DELETED -> CoreCodeFileChangeKind.DELETED
    CodeFileChangeKind.RENAMED -> CoreCodeFileChangeKind.RENAMED
}

fun CoreCodeFileChange.toModel() = CodeFileChange(
    path = path,
    previousPath = previousPath,
    kind = kind.toModel(),
    additions = additions?.toInt(),
    deletions = deletions?.toInt(),
    patch = patch,
    isBinary = isBinary,
    isTooLarge = isTooLarge,
    objectId = objectId,
    previousObjectId = previousObjectId,
    changeTrackingId = changeTrackingId,
)

fun CodeFileChange.toCore() = CoreCodeFileChange(
    path = path,
    previousPath = previousPath,
    kind = kind.toCore(),
    additions = additions?.toUInt(),
    deletions = deletions?.toUInt(),
    patch = patch,
    isBinary = isBinary,
    isTooLarge = isTooLarge,
    objectId = objectId,
    previousObjectId = previousObjectId,
    changeTrackingId = changeTrackingId,
)

fun CoreCodeDiff.toModel() = CodeDiff(
    hunks = hunks.map { it.toModel() },
    isBinary = isBinary,
    isTooLarge = isTooLarge,
    additions = additions.toInt(),
    deletions = deletions.toInt(),
)

fun CoreCodeDiffHunk.toModel() = CodeDiffHunk(
    oldStart = oldStart.toInt(),
    oldCount = oldCount.toInt(),
    newStart = newStart.toInt(),
    newCount = newCount.toInt(),
    section = section,
    lines = lines.map { it.toModel() },
)

fun CoreCodeDiffLine.toModel() = CodeDiffLine(
    kind = kind.toModel(),
    oldNumber = oldNumber?.toInt(),
    newNumber = newNumber?.toInt(),
    text = text,
)

fun CoreCodeDiffLineKind.toModel(): CodeDiffLineKind = when (this) {
    CoreCodeDiffLineKind.CONTEXT -> CodeDiffLineKind.CONTEXT
    CoreCodeDiffLineKind.ADDED -> CodeDiffLineKind.ADDED
    CoreCodeDiffLineKind.REMOVED -> CodeDiffLineKind.REMOVED
}

fun CoreCodePushReference.toModel() = CodePushReference(
    branch = branch,
    beforeSha = beforeSha,
    headSha = headSha,
    pushId = pushId,
    actor = actor,
    date = dateMs?.let { Instant.fromEpochMilliseconds(it) },
    commitCount = commitCount?.toInt(),
)

fun CodePushReference.toCore() = CoreCodePushReference(
    branch = branch,
    beforeSha = beforeSha,
    headSha = headSha,
    pushId = pushId,
    actor = actor,
    dateMs = date?.toEpochMilliseconds(),
    commitCount = commitCount?.toUInt(),
)

fun CoreCodePushDetail.toModel() = CodePushDetail(
    reference = reference.toModel(),
    commits = commits.map { it.toModel() },
    totalCommits = totalCommits.toInt(),
    changedFiles = changedFiles?.toInt(),
    additions = additions?.toInt(),
    deletions = deletions?.toInt(),
    compareUrl = compareUrl,
)

fun CodeTagDraft.toCore() = CoreCodeTagDraft(name, commitSha, message)

fun CoreCodeTagNameIssue.toModel(): CodeTagNameIssue = when (this) {
    CoreCodeTagNameIssue.EMPTY -> CodeTagNameIssue.EMPTY
    CoreCodeTagNameIssue.INVALID -> CodeTagNameIssue.INVALID
    CoreCodeTagNameIssue.EXISTS -> CodeTagNameIssue.EXISTS
}

fun CoreCodeVersionBump.toModel(): CodeVersionBump = when (this) {
    CoreCodeVersionBump.PATCH -> CodeVersionBump.PATCH
    CoreCodeVersionBump.MINOR -> CodeVersionBump.MINOR
    CoreCodeVersionBump.MAJOR -> CodeVersionBump.MAJOR
}

fun CoreCodeVersionSuggestion.toModel() = CodeVersionSuggestion(bump.toModel(), name)

fun CoreCodeVersionSuggestions.toModel() = CodeVersionSuggestions(latest, suggestions.map { it.toModel() })
