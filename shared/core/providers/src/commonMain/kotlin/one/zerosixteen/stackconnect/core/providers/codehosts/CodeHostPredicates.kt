package one.zerosixteen.stackconnect.core.providers.codehosts

import one.zerosixteen.stackconnect.core.model.CodeBranch
import one.zerosixteen.stackconnect.core.model.CodeDiffLine
import one.zerosixteen.stackconnect.core.model.CodeDiffLineKind
import one.zerosixteen.stackconnect.core.model.CodeFileChange
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeHostUser
import one.zerosixteen.stackconnect.core.model.CodeIssueFilter
import one.zerosixteen.stackconnect.core.model.CodeMergeBlock
import one.zerosixteen.stackconnect.core.model.CodeMergeMethod
import one.zerosixteen.stackconnect.core.model.CodePullRequest
import one.zerosixteen.stackconnect.core.model.CodePullRequestDetail
import one.zerosixteen.stackconnect.core.model.CodePullRequestState
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeReviewLinePosition
import one.zerosixteen.stackconnect.core.model.CodeReviewLineSide

// Questions a screen asks while it draws a row, so they are here and not a call to the core. The core has the same rules;
// a test compares the answers.

/** Whether [name] is this user, by login, name or id. */
fun CodeHostUser.isNamed(name: String): Boolean =
    listOfNotNull(login, displayName, id).any { it.isNotEmpty() && it.lowercase() == name.lowercase() }

/** For the "Mine" chip of the branches. */
fun CodeBranch.isAuthoredBy(user: CodeHostUser): Boolean =
    listOfNotNull(lastCommitAuthor, lastCommitAuthorLogin).any(user::isNamed)

fun CodePullRequest.awaitsReviewFrom(user: CodeHostUser): Boolean = requestedReviewers.orEmpty().any(user::isNamed)

/** `owner` of `owner/name`; empty without one. */
val CodeRepository.namespace: String get() = fullPath.trim('/').substringBeforeLast('/', "")

/** Azure DevOps does not tell upper from lower case in its paths. */
fun codeRepositoryIdsMatch(first: String, second: String): Boolean {
    fun isAzure(id: String) = id.startsWith("${CodeHostKind.AZURE_DEV_OPS.raw}:")
    return first == second || (isAzure(first) && isAzure(second) && first.lowercase() == second.lowercase())
}

/** A rebase and a fast-forward keep the commits as they are: there is no message to write. */
val CodeMergeMethod.takesMessage: Boolean
    get() = when (this) {
        CodeMergeMethod.MERGE, CodeMergeMethod.SQUASH, CodeMergeMethod.REBASE_MERGE -> true
        CodeMergeMethod.REBASE, CodeMergeMethod.FAST_FORWARD -> false
    }

/** Whether to offer a merge that does not wait for the rules: only when nothing but rules stands in the way. */
fun CodePullRequestDetail.offersMergeBypass(host: CodeHostKind): Boolean = state == CodePullRequestState.OPEN &&
    mergeability.blocks.isNotEmpty() &&
    mergeability.blocks.all { it.isBypassable(host) } &&
    when (host) {
        CodeHostKind.GITHUB -> viewerCanBypassRules
        CodeHostKind.AZURE_DEV_OPS -> true
        CodeHostKind.GITLAB, CodeHostKind.UNKNOWN -> false
    }

private fun CodeMergeBlock.isBypassable(host: CodeHostKind): Boolean = when (this) {
    CodeMergeBlock.NotOpen, CodeMergeBlock.Draft, CodeMergeBlock.Conflicts -> {
        false
    }

    CodeMergeBlock.ChecksFailing, CodeMergeBlock.ChecksPending, CodeMergeBlock.ChangesRequested,
    is CodeMergeBlock.ApprovalsMissing,
    -> {
        true
    }

    CodeMergeBlock.BehindTarget -> {
        host == CodeHostKind.GITHUB
    }

    CodeMergeBlock.UnresolvedThreads, is CodeMergeBlock.Policy -> {
        host == CodeHostKind.AZURE_DEV_OPS
    }

    is CodeMergeBlock.Other -> {
        code == if (host == CodeHostKind.GITHUB) "blocked" else "rejectedByPolicy"
    }
}

/** Where a comment on this line of [file] goes; `null` when the line has no number. */
fun CodeDiffLine.reviewPosition(file: CodeFileChange): CodeReviewLinePosition? {
    val oldPath = file.previousPath.takeIf { it != file.path }
    return when (kind) {
        CodeDiffLineKind.ADDED -> newNumber?.let { CodeReviewLinePosition(file.path, oldPath, null, it, CodeReviewLineSide.NEW) }
        CodeDiffLineKind.REMOVED -> oldNumber?.let { CodeReviewLinePosition(file.path, oldPath, it, null, CodeReviewLineSide.OLD) }
        CodeDiffLineKind.CONTEXT -> newNumber?.let { CodeReviewLinePosition(file.path, oldPath, oldNumber, it, CodeReviewLineSide.NEW) }
    }
}

/** Whether a comment at this position belongs under [line] of the file at [path]. */
fun CodeReviewLinePosition.matches(line: CodeDiffLine, path: String): Boolean {
    val isRemoved = line.kind == CodeDiffLineKind.REMOVED
    return this.path == path && when (side) {
        CodeReviewLineSide.NEW -> !isRemoved && newLine != null && line.newNumber == newLine
        CodeReviewLineSide.OLD -> isRemoved && oldLine != null && line.oldNumber == oldLine
    }
}

/** The chips of the issues list, in order. */
val CodeHostKind.issueFilters: List<CodeIssueFilter>
    get() = when (this) {
        CodeHostKind.GITHUB, CodeHostKind.GITLAB -> {
            listOf(CodeIssueFilter.OPEN, CodeIssueFilter.ASSIGNED_TO_ME, CodeIssueFilter.MINE, CodeIssueFilter.CLOSED)
        }

        CodeHostKind.AZURE_DEV_OPS -> {
            listOf(CodeIssueFilter.ASSIGNED_TO_ME, CodeIssueFilter.ACTIVE, CodeIssueFilter.NEW, CodeIssueFilter.RESOLVED)
        }

        CodeHostKind.UNKNOWN -> {
            emptyList()
        }
    }
