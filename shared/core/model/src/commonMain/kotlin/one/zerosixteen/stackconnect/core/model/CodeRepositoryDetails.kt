package one.zerosixteen.stackconnect.core.model

/** What a repository's header adds. A value the host does not give is `null`. */
data class CodeRepositoryExtras(
    val stars: Int? = null,
    val forks: Int? = null,
    /** GitHub only. */
    val watchers: Int? = null,
    /** The license's short name (`MIT`, `Apache-2.0`). */
    val license: String? = null,
    /** The project's own website, never the host's page. */
    val website: String? = null,
    /** GitHub only. */
    val language: String? = null,
    val openIssues: Int? = null,
    /** `null` when the host cannot tell. */
    val isStarred: Boolean? = null,
    /** `null` when the host cannot tell. */
    val isWatching: Boolean? = null,
    /** The full path of the repository this one is a fork of. */
    val forkedFrom: String? = null,
    /** That parent, when the host described it alongside. */
    val parent: CodeRepository? = null,
)

/** A repository found outside the account's own list, with what its listing says of it. */
data class CodeDiscoveredRepository(val repository: CodeRepository, val extras: CodeRepositoryExtras)

enum class CodeRepositorySearchSort { BEST_MATCH, MOST_STARS, RECENTLY_UPDATED }

/** Someone who committed to a repository. */
data class CodeContributor(
    /** A login (GitHub) or the commit author's name (GitLab). */
    val login: String,
    val displayName: String? = null,
    val contributions: Int,
    val avatarUrl: String? = null,
    val webUrl: String? = null,
)

/** Where a fork can go. */
data class CodeForkDestination(
    /** An organization's login (GitHub), a namespace's full path (GitLab) or a project's id (Azure DevOps). */
    val id: String,
    val name: String,
    val kind: CodeForkDestinationKind,
    /** The repository cannot be forked here: GitHub refuses a fork into the account that owns it. */
    val isDisabled: Boolean = false,
    /** The repository lives here: a fork needs another name. */
    val isSource: Boolean = false,
)

enum class CodeForkDestinationKind {
    /** The viewer's account (GitHub) or namespace (GitLab): forked into with no namespace. */
    PERSONAL,
    ORGANIZATION,
    GROUP,

    /** An Azure DevOps project. */
    PROJECT,
}

/** A fork to create. */
data class CodeForkRequest(
    /** [CodeForkDestination.id]; `null` for the viewer's own account. */
    val namespace: String? = null,
    /** The repository's own name when `null`. */
    val name: String? = null,
    /** GitHub, GitLab. */
    val defaultBranchOnly: Boolean = false,
)

/** Where a fork is: hosts create it in the background. */
sealed interface CodeForkReadiness {
    /** The fork as the host now describes it. */
    data class Ready(val repository: CodeRepository) : CodeForkReadiness

    data object Creating : CodeForkReadiness

    /** The host gave up. */
    data object Failed : CodeForkReadiness
}

/** Whether the token may write to a repository. */
enum class CodeHostWriteAccess {
    /** The host cannot tell before a write: the write decides. */
    UNKNOWN,
    READ_ONLY,
    CAN_WRITE,
}
