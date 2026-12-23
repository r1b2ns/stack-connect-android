package one.zerosixteen.stackconnect.core.providers.codehosts.core

import one.zerosixteen.stackconnect.core.model.CodeMergeBlock
import one.zerosixteen.stackconnect.core.model.CodeMergeMethod
import one.zerosixteen.stackconnect.core.model.CodeMergeOptions
import one.zerosixteen.stackconnect.core.model.CodeMergeability
import one.zerosixteen.stackconnect.core.model.CodePullRequestDetail
import one.zerosixteen.stackconnect.core.model.CodePullRequestState
import one.zerosixteen.stackconnect.core.model.CodeReviewComment
import one.zerosixteen.stackconnect.core.model.CodeReviewSubmission
import one.zerosixteen.stackconnect.core.model.CodeReviewSubmissionVerdict
import one.zerosixteen.stackconnect.core.model.CodeReviewSummary
import one.zerosixteen.stackconnect.core.model.CodeReviewThread
import one.zerosixteen.stackconnect.core.model.CodeReviewThreadKind
import one.zerosixteen.stackconnect.core.model.CodeReviewVerdict
import one.zerosixteen.stackconnect.core.model.CodeReviewer
import kotlin.time.Instant
import io.github.r1b2ns.stackcore.CodeMergeBlock as CoreCodeMergeBlock
import io.github.r1b2ns.stackcore.CodeMergeMethod as CoreCodeMergeMethod
import io.github.r1b2ns.stackcore.CodeMergeOptions as CoreCodeMergeOptions
import io.github.r1b2ns.stackcore.CodeMergeability as CoreCodeMergeability
import io.github.r1b2ns.stackcore.CodePullRequestDetail as CoreCodePullRequestDetail
import io.github.r1b2ns.stackcore.CodePullRequestState as CoreCodePullRequestState
import io.github.r1b2ns.stackcore.CodeReviewComment as CoreCodeReviewComment
import io.github.r1b2ns.stackcore.CodeReviewSubmission as CoreCodeReviewSubmission
import io.github.r1b2ns.stackcore.CodeReviewSubmissionVerdict as CoreCodeReviewSubmissionVerdict
import io.github.r1b2ns.stackcore.CodeReviewSummary as CoreCodeReviewSummary
import io.github.r1b2ns.stackcore.CodeReviewThread as CoreCodeReviewThread
import io.github.r1b2ns.stackcore.CodeReviewThreadKind as CoreCodeReviewThreadKind
import io.github.r1b2ns.stackcore.CodeReviewVerdict as CoreCodeReviewVerdict
import io.github.r1b2ns.stackcore.CodeReviewer as CoreCodeReviewer

fun CoreCodePullRequestState.toModel(): CodePullRequestState = when (this) {
    CoreCodePullRequestState.OPEN -> CodePullRequestState.OPEN
    CoreCodePullRequestState.DRAFT -> CodePullRequestState.DRAFT
    CoreCodePullRequestState.MERGED -> CodePullRequestState.MERGED
    CoreCodePullRequestState.CLOSED -> CodePullRequestState.CLOSED
}

fun CodePullRequestState.toCore(): CoreCodePullRequestState = when (this) {
    CodePullRequestState.OPEN -> CoreCodePullRequestState.OPEN
    CodePullRequestState.DRAFT -> CoreCodePullRequestState.DRAFT
    CodePullRequestState.MERGED -> CoreCodePullRequestState.MERGED
    CodePullRequestState.CLOSED -> CoreCodePullRequestState.CLOSED
}

fun CoreCodeMergeMethod.toModel(): CodeMergeMethod = when (this) {
    CoreCodeMergeMethod.MERGE -> CodeMergeMethod.MERGE
    CoreCodeMergeMethod.SQUASH -> CodeMergeMethod.SQUASH
    CoreCodeMergeMethod.REBASE -> CodeMergeMethod.REBASE
    CoreCodeMergeMethod.REBASE_MERGE -> CodeMergeMethod.REBASE_MERGE
    CoreCodeMergeMethod.FAST_FORWARD -> CodeMergeMethod.FAST_FORWARD
}

fun CodeMergeMethod.toCore(): CoreCodeMergeMethod = when (this) {
    CodeMergeMethod.MERGE -> CoreCodeMergeMethod.MERGE
    CodeMergeMethod.SQUASH -> CoreCodeMergeMethod.SQUASH
    CodeMergeMethod.REBASE -> CoreCodeMergeMethod.REBASE
    CodeMergeMethod.REBASE_MERGE -> CoreCodeMergeMethod.REBASE_MERGE
    CodeMergeMethod.FAST_FORWARD -> CoreCodeMergeMethod.FAST_FORWARD
}

fun CoreCodeMergeBlock.toModel(): CodeMergeBlock = when (this) {
    CoreCodeMergeBlock.NotOpen -> CodeMergeBlock.NotOpen
    CoreCodeMergeBlock.Draft -> CodeMergeBlock.Draft
    CoreCodeMergeBlock.Conflicts -> CodeMergeBlock.Conflicts
    CoreCodeMergeBlock.ChecksFailing -> CodeMergeBlock.ChecksFailing
    CoreCodeMergeBlock.ChecksPending -> CodeMergeBlock.ChecksPending
    is CoreCodeMergeBlock.ApprovalsMissing -> CodeMergeBlock.ApprovalsMissing(missing?.toInt())
    CoreCodeMergeBlock.ChangesRequested -> CodeMergeBlock.ChangesRequested
    CoreCodeMergeBlock.BehindTarget -> CodeMergeBlock.BehindTarget
    CoreCodeMergeBlock.UnresolvedThreads -> CodeMergeBlock.UnresolvedThreads
    is CoreCodeMergeBlock.Policy -> CodeMergeBlock.Policy(name)
    is CoreCodeMergeBlock.Other -> CodeMergeBlock.Other(code)
}

fun CodeMergeBlock.toCore(): CoreCodeMergeBlock = when (this) {
    CodeMergeBlock.NotOpen -> CoreCodeMergeBlock.NotOpen
    CodeMergeBlock.Draft -> CoreCodeMergeBlock.Draft
    CodeMergeBlock.Conflicts -> CoreCodeMergeBlock.Conflicts
    CodeMergeBlock.ChecksFailing -> CoreCodeMergeBlock.ChecksFailing
    CodeMergeBlock.ChecksPending -> CoreCodeMergeBlock.ChecksPending
    is CodeMergeBlock.ApprovalsMissing -> CoreCodeMergeBlock.ApprovalsMissing(missing?.toUInt())
    CodeMergeBlock.ChangesRequested -> CoreCodeMergeBlock.ChangesRequested
    CodeMergeBlock.BehindTarget -> CoreCodeMergeBlock.BehindTarget
    CodeMergeBlock.UnresolvedThreads -> CoreCodeMergeBlock.UnresolvedThreads
    is CodeMergeBlock.Policy -> CoreCodeMergeBlock.Policy(name)
    is CodeMergeBlock.Other -> CoreCodeMergeBlock.Other(code)
}

fun CoreCodeMergeability.toModel() = CodeMergeability(blocks.map { it.toModel() }, isUnknown)

fun CodeMergeability.toCore() = CoreCodeMergeability(blocks.map { it.toCore() }, isUnknown)

fun CoreCodePullRequestDetail.toModel() = CodePullRequestDetail(
    number = number.toInt(),
    title = title,
    body = body,
    author = author,
    authorDisplayName = authorDisplayName,
    state = state.toModel(),
    sourceBranch = sourceBranch,
    targetBranch = targetBranch,
    headSha = headSha,
    baseSha = baseSha,
    startSha = startSha,
    latestIterationId = latestIterationId,
    createdAt = createdAtMs?.let { Instant.fromEpochMilliseconds(it) },
    webUrl = webUrl,
    isViewerAuthor = isViewerAuthor,
    mergeability = mergeability.toModel(),
    allowedMergeMethods = allowedMergeMethods.map { it.toModel() },
    defaultMergeMethod = defaultMergeMethod?.toModel(),
    deletesSourceBranchByDefault = deletesSourceBranchByDefault,
    changedFilesCount = changedFilesCount?.toInt(),
    additions = additions?.toInt(),
    deletions = deletions?.toInt(),
    isFromFork = isFromFork,
    viewerCanBypassRules = viewerCanBypassRules,
)

fun CodePullRequestDetail.toCore() = CoreCodePullRequestDetail(
    number = number.toLong(),
    title = title,
    body = body,
    author = author,
    authorDisplayName = authorDisplayName,
    state = state.toCore(),
    sourceBranch = sourceBranch,
    targetBranch = targetBranch,
    headSha = headSha,
    baseSha = baseSha,
    startSha = startSha,
    latestIterationId = latestIterationId,
    createdAtMs = createdAt?.toEpochMilliseconds(),
    webUrl = webUrl,
    isViewerAuthor = isViewerAuthor,
    mergeability = mergeability.toCore(),
    allowedMergeMethods = allowedMergeMethods.map { it.toCore() },
    defaultMergeMethod = defaultMergeMethod?.toCore(),
    deletesSourceBranchByDefault = deletesSourceBranchByDefault,
    changedFilesCount = changedFilesCount?.toUInt(),
    additions = additions?.toUInt(),
    deletions = deletions?.toUInt(),
    isFromFork = isFromFork,
    viewerCanBypassRules = viewerCanBypassRules,
)

fun CoreCodeReviewVerdict.toModel(): CodeReviewVerdict = when (this) {
    CoreCodeReviewVerdict.APPROVED -> CodeReviewVerdict.APPROVED
    CoreCodeReviewVerdict.CHANGES_REQUESTED -> CodeReviewVerdict.CHANGES_REQUESTED
    CoreCodeReviewVerdict.COMMENTED -> CodeReviewVerdict.COMMENTED
    CoreCodeReviewVerdict.PENDING -> CodeReviewVerdict.PENDING
    CoreCodeReviewVerdict.APPROVED_WITH_SUGGESTIONS -> CodeReviewVerdict.APPROVED_WITH_SUGGESTIONS
    CoreCodeReviewVerdict.WAITING_FOR_AUTHOR -> CodeReviewVerdict.WAITING_FOR_AUTHOR
}

fun CodeReviewVerdict.toCore(): CoreCodeReviewVerdict = when (this) {
    CodeReviewVerdict.APPROVED -> CoreCodeReviewVerdict.APPROVED
    CodeReviewVerdict.CHANGES_REQUESTED -> CoreCodeReviewVerdict.CHANGES_REQUESTED
    CodeReviewVerdict.COMMENTED -> CoreCodeReviewVerdict.COMMENTED
    CodeReviewVerdict.PENDING -> CoreCodeReviewVerdict.PENDING
    CodeReviewVerdict.APPROVED_WITH_SUGGESTIONS -> CoreCodeReviewVerdict.APPROVED_WITH_SUGGESTIONS
    CodeReviewVerdict.WAITING_FOR_AUTHOR -> CoreCodeReviewVerdict.WAITING_FOR_AUTHOR
}

fun CoreCodeReviewer.toModel() = CodeReviewer(
    id = id,
    login = login,
    displayName = displayName,
    verdict = verdict.toModel(),
    isRequired = isRequired,
    isViewer = isViewer,
    isTeam = isTeam,
)

fun CoreCodeReviewComment.toModel() = CodeReviewComment(
    id = id,
    author = author,
    body = body,
    createdAt = createdAtMs?.let { Instant.fromEpochMilliseconds(it) },
    verdict = verdict?.toModel(),
    isViewer = isViewer,
)

fun CodeReviewComment.toCore() = CoreCodeReviewComment(
    id = id,
    author = author,
    body = body,
    createdAtMs = createdAt?.toEpochMilliseconds(),
    verdict = verdict?.toCore(),
    isViewer = isViewer,
)

fun CoreCodeReviewThreadKind.toModel(): CodeReviewThreadKind = when (this) {
    CoreCodeReviewThreadKind.GENERAL -> CodeReviewThreadKind.GENERAL
    CoreCodeReviewThreadKind.LINE -> CodeReviewThreadKind.LINE
    CoreCodeReviewThreadKind.REVIEW -> CodeReviewThreadKind.REVIEW
}

fun CodeReviewThreadKind.toCore(): CoreCodeReviewThreadKind = when (this) {
    CodeReviewThreadKind.GENERAL -> CoreCodeReviewThreadKind.GENERAL
    CodeReviewThreadKind.LINE -> CoreCodeReviewThreadKind.LINE
    CodeReviewThreadKind.REVIEW -> CoreCodeReviewThreadKind.REVIEW
}

fun CoreCodeReviewThread.toModel() = CodeReviewThread(
    id = id,
    kind = kind.toModel(),
    position = position?.toModel(),
    comments = comments.map { it.toModel() },
    isResolved = isResolved,
    isOutdated = isOutdated,
    canReply = canReply,
)

fun CodeReviewThread.toCore() = CoreCodeReviewThread(
    id = id,
    kind = kind.toCore(),
    position = position?.toCore(),
    comments = comments.map { it.toCore() },
    isResolved = isResolved,
    isOutdated = isOutdated,
    canReply = canReply,
)

fun CoreCodeReviewSummary.toModel() = CodeReviewSummary(
    pullRequestNumber = pullRequestNumber.toInt(),
    approvals = approvals.toInt(),
    changesRequested = changesRequested,
    awaitsViewer = awaitsViewer,
    hasConflicts = hasConflicts,
)

fun CodeReviewSubmissionVerdict.toCore(): CoreCodeReviewSubmissionVerdict = when (this) {
    CodeReviewSubmissionVerdict.COMMENT -> CoreCodeReviewSubmissionVerdict.COMMENT
    CodeReviewSubmissionVerdict.APPROVE -> CoreCodeReviewSubmissionVerdict.APPROVE
    CodeReviewSubmissionVerdict.REQUEST_CHANGES -> CoreCodeReviewSubmissionVerdict.REQUEST_CHANGES
    CodeReviewSubmissionVerdict.APPROVE_WITH_SUGGESTIONS -> CoreCodeReviewSubmissionVerdict.APPROVE_WITH_SUGGESTIONS
    CodeReviewSubmissionVerdict.WAIT_FOR_AUTHOR -> CoreCodeReviewSubmissionVerdict.WAIT_FOR_AUTHOR
}

fun CodeReviewSubmission.toCore() = CoreCodeReviewSubmission(verdict.toCore(), summary, comments.map { it.toCore() })

fun CodeMergeOptions.toCore() = CoreCodeMergeOptions(
    method = method.toCore(),
    title = title,
    commitMessage = commitMessage,
    deleteSourceBranch = deleteSourceBranch,
    expectedHeadSha = expectedHeadSha,
    bypassRules = bypassRules,
    bypassReason = bypassReason,
)
