package one.zerosixteen.stackconnect.core.model

import kotlin.time.Instant

enum class CodeRefKind { BRANCH, TAG }

/** A branch or a tag, by its short name (`main`, `v2.6.0`). */
data class CodeRef(
    /** Without `refs/heads/` or `refs/tags/`. */
    val name: String,
    val kind: CodeRefKind,
)

/** A branch, with its last commit. */
data class CodeBranch(
    /** Without `refs/heads/`. */
    val name: String,
    val commitSha: String? = null,
    val isDefault: Boolean = false,
    /** Protected (GitHub, GitLab) or locked (Azure DevOps). */
    val isProtected: Boolean = false,
    /** The last commit's author. On GitHub only the first branches say. */
    val lastCommitAuthor: String? = null,
    /** Their login (GitHub) or e-mail (GitLab, Azure DevOps). */
    val lastCommitAuthorLogin: String? = null,
    val lastCommitAt: Instant? = null,
    val lastCommitTitle: String? = null,
    /** Commits ahead of the default branch (Azure DevOps). */
    val aheadCount: Int? = null,
    val behindCount: Int? = null,
    val webUrl: String? = null,
)

data class CodeCommit(
    val sha: String,
    /** The first line of the message. */
    val title: String,
    val author: String? = null,
    val date: Instant? = null,
    val webUrl: String? = null,
)

/** One commit in full. */
data class CodeCommitDetail(
    val commit: CodeCommit,
    /** The whole message, its first line included. */
    val message: String,
    /** GitHub login, when the commit is linked to an account. */
    val authorLogin: String? = null,
    val authorEmail: String? = null,
    /** Two or more for a merge, none for a root commit. */
    val parentShas: List<String> = emptyList(),
    val files: List<CodeFileChange> = emptyList(),
    /** The host lists more files than were read. */
    val filesTruncated: Boolean = false,
)

enum class CodeFileChangeKind { ADDED, MODIFIED, DELETED, RENAMED }

/** One file a commit or a pull request changed. */
data class CodeFileChange(
    /** Without a leading slash; the path before the change for a deleted file. */
    val path: String,
    /** The path before a rename. */
    val previousPath: String? = null,
    val kind: CodeFileChangeKind,
    /** `null` when the host does not say (Azure DevOps). */
    val additions: Int? = null,
    val deletions: Int? = null,
    /** The hunks of its unified diff; `null` when the host left them out or never sends them (Azure DevOps). */
    val patch: String? = null,
    val isBinary: Boolean = false,
    /** The diff was left out for its size. */
    val isTooLarge: Boolean = false,
    /** Azure DevOps: the blob after the change. */
    val objectId: String? = null,
    /** Azure DevOps: the blob before the change. */
    val previousObjectId: String? = null,
    /** Azure DevOps pull requests: what a line comment refers to. */
    val changeTrackingId: Long? = null,
)

/** One file's diff. */
data class CodeDiff(
    /** Empty when there is nothing to show (only a rename), or for a binary or too large file. */
    val hunks: List<CodeDiffHunk> = emptyList(),
    val isBinary: Boolean = false,
    val isTooLarge: Boolean = false,
    val additions: Int,
    val deletions: Int,
)

/** `@@ -41,12 +41,20 @@ fn layout` and its lines. */
data class CodeDiffHunk(
    val oldStart: Int,
    val oldCount: Int,
    val newStart: Int,
    val newCount: Int,
    /** The text after the second `@@` (the enclosing function). */
    val section: String? = null,
    val lines: List<CodeDiffLine> = emptyList(),
)

data class CodeDiffLine(
    val kind: CodeDiffLineKind,
    /** Its number before the change; `null` for an added line. */
    val oldNumber: Int? = null,
    /** Its number after the change; `null` for a removed line. */
    val newNumber: Int? = null,
    /** Without the leading ` `, `+` or `-` and without the line break. */
    val text: String,
)

enum class CodeDiffLineKind { CONTEXT, ADDED, REMOVED }

/** A push as the feed names it: enough to read its commits. */
data class CodePushReference(
    val branch: String,
    val beforeSha: String? = null,
    val headSha: String? = null,
    /** Azure DevOps. */
    val pushId: String? = null,
    val actor: String? = null,
    val date: Instant? = null,
    /** When the event says. */
    val commitCount: Int? = null,
)

/** The commits of one push, newest first. */
data class CodePushDetail(
    val reference: CodePushReference,
    val commits: List<CodeCommit> = emptyList(),
    /** May be more than `commits`. */
    val totalCommits: Int,
    val changedFiles: Int? = null,
    val additions: Int? = null,
    val deletions: Int? = null,
    val compareUrl: String? = null,
)

/** A tag to create. */
data class CodeTagDraft(
    /** Without `refs/tags/`. Checked against git's rules before anything is sent. */
    val name: String,
    /** The full SHA it points to. */
    val commitSha: String,
    /** An annotated tag's message; blank or `null` for a lightweight one. */
    val message: String? = null,
)

/** Why a tag name cannot be used. */
enum class CodeTagNameIssue {
    EMPTY,

    /** It breaks git's rules (`git check-ref-format`). */
    INVALID,

    /** The repository already has it. */
    EXISTS,
}

enum class CodeVersionBump { PATCH, MINOR, MAJOR }

/** The name a bump gives. */
data class CodeVersionSuggestion(val bump: CodeVersionBump, val name: String)

/** The names to suggest for a new tag. */
data class CodeVersionSuggestions(
    /** The highest stable version there is. */
    val latest: String? = null,
    /** The patch, minor and major after it; empty when no tag is a version. */
    val suggestions: List<CodeVersionSuggestion> = emptyList(),
)
