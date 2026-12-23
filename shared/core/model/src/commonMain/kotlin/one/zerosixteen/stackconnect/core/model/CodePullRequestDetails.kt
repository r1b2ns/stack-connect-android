package one.zerosixteen.stackconnect.core.model

import kotlin.time.Instant

enum class CodePullRequestState {
    OPEN,

    /** Open, and marked as a draft. */
    DRAFT,
    MERGED,
    CLOSED,
}

/** How a pull request is merged. */
enum class CodeMergeMethod {
    /** A merge commit. */
    MERGE,

    /** One squashed commit. */
    SQUASH,

    /** The commits rebased onto the target, without a merge commit. */
    REBASE,

    /** Rebased, then a merge commit (GitLab, Azure DevOps). */
    REBASE_MERGE,

    /** Fast-forward only (GitLab). */
    FAST_FORWARD,
}

/** Why a pull request cannot be merged right now. */
sealed interface CodeMergeBlock {
    /** Merged or closed already. */
    data object NotOpen : CodeMergeBlock

    data object Draft : CodeMergeBlock

    data object Conflicts : CodeMergeBlock

    data object ChecksFailing : CodeMergeBlock

    data object ChecksPending : CodeMergeBlock

    /** `missing` when the host says how many. */
    data class ApprovalsMissing(val missing: Int? = null) : CodeMergeBlock

    data object ChangesRequested : CodeMergeBlock

    /** The source branch must be updated with the target first. */
    data object BehindTarget : CodeMergeBlock

    /** GitLab, Azure DevOps. */
    data object UnresolvedThreads : CodeMergeBlock

    /** An Azure DevOps branch policy, by its name. */
    data class Policy(val name: String) : CodeMergeBlock

    /** The host's own word, when it gave one: do not show it as is. */
    data class Other(val code: String? = null) : CodeMergeBlock
}

/** Whether a pull request can be merged, as far as the host said. */
data class CodeMergeability(
    /** Every reason the host gave; empty when it can be merged, or when that is unknown. */
    val blocks: List<CodeMergeBlock> = emptyList(),
    /** The host has not worked it out yet: the merge decides. */
    val isUnknown: Boolean = false,
)

/** One pull request in full. */
data class CodePullRequestDetail(
    val number: Int,
    val title: String,
    /** Markdown; empty when there is none. */
    val body: String,
    val author: String? = null,
    /** GitLab. */
    val authorDisplayName: String? = null,
    val state: CodePullRequestState,
    val sourceBranch: String,
    val targetBranch: String,
    /** The commit a review is made on and a merge expects. */
    val headSha: String? = null,
    /** The diff's base. */
    val baseSha: String? = null,
    /** GitLab: part of a line comment's position. */
    val startSha: String? = null,
    /** Azure DevOps: the last push, which a line comment refers to. */
    val latestIterationId: Long? = null,
    val createdAt: Instant? = null,
    val webUrl: String? = null,
    /** The viewer opened it: they can only comment. */
    val isViewerAuthor: Boolean = false,
    val mergeability: CodeMergeability,
    /** In the order a sheet lists them; never empty for an open one. */
    val allowedMergeMethods: List<CodeMergeMethod> = emptyList(),
    /** One of the allowed ones. */
    val defaultMergeMethod: CodeMergeMethod? = null,
    val deletesSourceBranchByDefault: Boolean = false,
    val changedFilesCount: Int? = null,
    val additions: Int? = null,
    val deletions: Int? = null,
    /** GitHub: the source branch lives in a fork, and is never deleted. */
    val isFromFork: Boolean = false,
    /**
     * GitHub: the viewer may merge without waiting for the branch rules. Worked out only for a blocked one; `false` when
     * unknown.
     */
    val viewerCanBypassRules: Boolean = false,
)

enum class CodeReviewVerdict {
    APPROVED,
    CHANGES_REQUESTED,

    /** Reviewed without a verdict. */
    COMMENTED,

    /** Asked, and has not reviewed yet. */
    PENDING,

    /** Azure DevOps. */
    APPROVED_WITH_SUGGESTIONS,

    /** Azure DevOps. */
    WAITING_FOR_AUTHOR,
}

/** Someone asked to review a pull request, or who did. */
data class CodeReviewer(
    /** A login, or an identity id on Azure DevOps. */
    val id: String,
    val login: String? = null,
    val displayName: String? = null,
    val verdict: CodeReviewVerdict,
    /** Azure DevOps. */
    val isRequired: Boolean = false,
    val isViewer: Boolean = false,
    val isTeam: Boolean = false,
)

data class CodeReviewComment(
    val id: String,
    val author: String? = null,
    val body: String,
    val createdAt: Instant? = null,
    /** A review's summary carries its verdict. */
    val verdict: CodeReviewVerdict? = null,
    val isViewer: Boolean = false,
)

enum class CodeReviewThreadKind {
    /** On the pull request itself. */
    GENERAL,

    /** On a line of the diff. */
    LINE,

    /** The summary of a review. */
    REVIEW,
}

/** A conversation thread. */
data class CodeReviewThread(
    /** What a reply is sent to. */
    val id: String,
    val kind: CodeReviewThreadKind,
    /** Where a line thread sits. */
    val position: CodeReviewLinePosition? = null,
    /** The first one, then the replies, oldest first. Never empty. */
    val comments: List<CodeReviewComment> = emptyList(),
    /** `null` when the host does not say (GitHub). */
    val isResolved: Boolean? = null,
    /** The line changed since. */
    val isOutdated: Boolean = false,
    /** GitHub only takes replies on a line's thread. */
    val canReply: Boolean = false,
)

/** What a list row says of a pull request's reviews. */
data class CodeReviewSummary(
    val pullRequestNumber: Int,
    val approvals: Int,
    val changesRequested: Boolean = false,
    /** The viewer is asked and has not reviewed yet. */
    val awaitsViewer: Boolean = false,
    /** `null` when unknown (GitHub). */
    val hasConflicts: Boolean? = null,
)

/** The verdict a review is sent with. */
enum class CodeReviewSubmissionVerdict {
    COMMENT,
    APPROVE,
    REQUEST_CHANGES,

    /** Azure DevOps. */
    APPROVE_WITH_SUGGESTIONS,

    /** Azure DevOps. */
    WAIT_FOR_AUTHOR,
}

/** A review to send: its verdict, summary and line comments, together. */
data class CodeReviewSubmission(
    val verdict: CodeReviewSubmissionVerdict,
    val summary: String,
    val comments: List<CodeReviewDraftComment> = emptyList(),
)

/** How to merge. */
data class CodeMergeOptions(
    val method: CodeMergeMethod,
    /** The commit's title; the host's own when blank or `null`. */
    val title: String? = null,
    /** The commit's message; the host's own when blank or `null`. */
    val commitMessage: String? = null,
    val deleteSourceBranch: Boolean = false,
    /** The head the person saw: the host refuses the merge when the branch moved since. */
    val expectedHeadSha: String? = null,
    /** Merge without waiting for the branch rules. */
    val bypassRules: Boolean = false,
    /** Azure DevOps: required when bypassing. */
    val bypassReason: String? = null,
)
