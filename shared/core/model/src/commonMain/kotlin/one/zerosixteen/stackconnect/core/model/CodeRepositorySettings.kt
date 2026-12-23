package one.zerosixteen.stackconnect.core.model

/** Whether the person can change the settings with this token. */
enum class CodeSettingsAccess {
    /** They can, or the host cannot tell before a write. */
    CAN_EDIT,
    READ_ONLY_TOKEN,

    /** Their role does not allow it. */
    NOT_ADMIN,
}

/** A permission some settings need besides the access above, when the host tells up front (Azure DevOps). */
enum class CodeSettingsPermission {
    RENAME,
    EDIT_POLICIES,

    /** Disable or enable the repository. */
    DISABLE,
}

/** A setting that is on or off, saved by itself. */
enum class CodeSettingFlag {
    /** GitHub. */
    TEMPLATE,

    /** GitHub. */
    ISSUES,

    /** GitHub. */
    PROJECTS,

    /** GitHub. */
    WIKI,

    /** GitHub. It may ignore the change: see `Refused(NOT_APPLIED)`. */
    DISCUSSIONS,

    /** GitHub. */
    AUTO_MERGE,

    /** GitHub. */
    DELETE_BRANCH_ON_MERGE,

    /** GitHub. */
    SUGGEST_UPDATE_BRANCH,

    /** GitHub. */
    FORKING,

    /** GitHub. */
    WEB_COMMIT_SIGNOFF,

    /** GitHub. */
    DEPENDABOT_ALERTS,

    /** GitHub. */
    SECRET_SCANNING,

    /** GitHub. */
    PUSH_PROTECTION,

    /** GitLab. */
    PIPELINE_MUST_SUCCEED,

    /** GitLab. */
    SKIPPED_PIPELINE_SUCCEEDS,

    /** GitLab. */
    ALL_THREADS_RESOLVED,

    /** GitLab. */
    REMOVE_SOURCE_BRANCH,

    /** GitLab. */
    AUTOCLOSE_ISSUES,

    /** Azure DevOps. */
    CASE_ENFORCEMENT,
}

/** A flag this repository has, and its value. */
data class CodeSettingFlagValue(val flag: CodeSettingFlag, val isOn: Boolean = false)

data class CodeRepositorySettings(
    val name: String,
    /** `null` where the host has none (Azure DevOps). */
    val description: String? = null,
    /** GitHub: the website. */
    val homepage: String? = null,
    /** `null` where the host has none (Azure DevOps). */
    val topics: List<String>? = null,
    val defaultBranch: String? = null,
    /** `null` where it is the project's (Azure DevOps). */
    val visibility: CodeRepositoryVisibility? = null,
    /** Archived, or disabled on Azure DevOps. */
    val isArchived: Boolean = false,
    /** As the host names it (`Admin`, `Maintainer`). */
    val roleName: String? = null,
    val access: CodeSettingsAccess,
    /** What the person cannot change though `access` allows editing (Azure DevOps). */
    val deniedPermissions: List<CodeSettingsPermission> = emptyList(),
    val canArchive: Boolean = false,
    /** A flag that is missing is not this repository's: do not show it. */
    val flags: List<CodeSettingFlagValue> = emptyList(),
    val hostSettings: CodeHostSettings,
)

/** What only one host has. Append only. */
sealed interface CodeHostSettings {
    data class GitHub(val settings: GitHubSettings) : CodeHostSettings
}

data class GitHubSettings(
    val merge: GitHubMergeSettings,
    /** Owned by an organization: "Allow forking" applies. */
    val isOrganizationOwned: Boolean = false,
    /** `null` when it could not be read. */
    val activeRulesets: Int? = null,
    /** `null` when the branch has none, or it could not be read. */
    val defaultBranchProtection: GitHubBranchProtection? = null,
    /** A private repository on the free plan has no branch protection: a limit of the plan, not a permission. */
    val protectionNeedsPaidPlan: Boolean = false,
)

/** The merge methods a repository allows and the wording of their commits. */
data class GitHubMergeSettings(
    val allowMergeCommit: Boolean = false,
    val allowSquashMerge: Boolean = false,
    val allowRebaseMerge: Boolean = false,
    val squashTitle: GitHubSquashTitle,
    val squashMessage: GitHubSquashMessage,
    val mergeTitle: GitHubMergeTitle,
    val mergeMessage: GitHubMergeMessage,
)

/** Classic branch protection. */
data class GitHubBranchProtection(
    val branch: String,
    val requirePullRequest: Boolean = false,
    /** From 0 to 6. */
    val requiredApprovals: Int,
    val dismissStaleReviews: Boolean = false,
    val requireCodeOwnerReviews: Boolean = false,
    val requireStatusChecks: Boolean = false,
    val statusChecks: List<String> = emptyList(),
    /** The branch must be up to date before merging. */
    val requireUpToDate: Boolean = false,
    val requireConversationResolution: Boolean = false,
    val requireLinearHistory: Boolean = false,
    val allowForcePushes: Boolean = false,
    val allowDeletions: Boolean = false,
    val enforceAdmins: Boolean = false,
    /** Who may push, as read: send it back so a save does not drop it. */
    val restrictions: GitHubPushRestrictions? = null,
)

data class GitHubPushRestrictions(
    val users: List<String> = emptyList(),
    val teams: List<String> = emptyList(),
    val apps: List<String> = emptyList(),
)

/** The rules of one branch, per host. Append only. */
sealed interface CodeBranchRules {
    data class GitHub(val protection: GitHubBranchProtection) : CodeBranchRules
}

/** One change, saved by itself. Append only. */
sealed interface CodeSettingChange {
    data class Name(val value: String) : CodeSettingChange

    data class Description(val value: String) : CodeSettingChange

    data class Homepage(val value: String) : CodeSettingChange

    /** Replaces the whole list. */
    data class Topics(val values: List<String> = emptyList()) : CodeSettingChange

    data class DefaultBranch(val value: String) : CodeSettingChange

    data class Visibility(val value: CodeRepositoryVisibility) : CodeSettingChange

    /** Archive, or disable on Azure DevOps. */
    data class Archived(val value: Boolean = false) : CodeSettingChange

    data class Flag(val flag: CodeSettingFlag, val isOn: Boolean = false) : CodeSettingChange

    /** The merge methods and their wording, as one save. */
    data class GitHubMerge(val settings: GitHubMergeSettings) : CodeSettingChange
}

enum class GitHubSquashTitle { PULL_REQUEST_TITLE, COMMIT_OR_PULL_REQUEST_TITLE }

enum class GitHubSquashMessage { PULL_REQUEST_BODY, COMMIT_MESSAGES, BLANK }

enum class GitHubMergeTitle { PULL_REQUEST_TITLE, MERGE_MESSAGE }

enum class GitHubMergeMessage { PULL_REQUEST_BODY, PULL_REQUEST_TITLE, BLANK }
