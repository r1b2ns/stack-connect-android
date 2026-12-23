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

    data class GitLab(val settings: GitLabSettings) : CodeHostSettings

    data class AzureDevOps(val settings: AzureDevOpsSettings) : CodeHostSettings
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

    data class GitLab(val branch: GitLabProtectedBranch) : CodeBranchRules

    data class AzureDevOps(val policies: AzureBranchPolicies) : CodeBranchRules
}

/** The branch the rules are for. */
val CodeBranchRules.branchName: String
    get() = when (this) {
        is CodeBranchRules.GitHub -> protection.branch
        is CodeBranchRules.GitLab -> branch.name
        is CodeBranchRules.AzureDevOps -> policies.branch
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

    data class GitLabAccess(val feature: GitLabFeature, val level: GitLabAccessLevel) : CodeSettingChange

    data class GitLabMerge(val method: GitLabMergeMethod) : CodeSettingChange

    data class GitLabSquash(val option: GitLabSquashOption) : CodeSettingChange
}

enum class GitHubSquashTitle { PULL_REQUEST_TITLE, COMMIT_OR_PULL_REQUEST_TITLE }

enum class GitHubSquashMessage { PULL_REQUEST_BODY, COMMIT_MESSAGES, BLANK }

enum class GitHubMergeTitle { PULL_REQUEST_TITLE, MERGE_MESSAGE }

enum class GitHubMergeMessage { PULL_REQUEST_BODY, PULL_REQUEST_TITLE, BLANK }

data class GitLabSettings(
    /** Who can use each feature, for those the server has. */
    val features: List<GitLabFeatureAccess> = emptyList(),
    val mergeMethod: GitLabMergeMethod,
    val squashOption: GitLabSquashOption,
    /** `null` when they could not be read: it takes the Maintainer role. */
    val protectedBranches: List<GitLabProtectedBranch>? = null,
    /** `null` when it could not be read. */
    val approvalRules: Int? = null,
    /** Approval rules are a paid feature this project does not have. */
    val approvalsNeedPaidPlan: Boolean = false,
)

data class GitLabFeatureAccess(val feature: GitLabFeature, val level: GitLabAccessLevel)

/** A feature of a project with an access of its own. */
enum class GitLabFeature {
    ISSUES,
    MERGE_REQUESTS,
    WIKI,

    /** CI/CD. */
    BUILDS,
    CONTAINER_REGISTRY,
    PACKAGE_REGISTRY,
}

enum class GitLabAccessLevel {
    /** Everyone who can see the project. */
    ENABLED,

    /** Its members only. */
    PRIVATE,
    DISABLED,
}

enum class GitLabMergeMethod {
    MERGE,

    /** Rebased first, then a merge commit. */
    REBASE_MERGE,
    FAST_FORWARD,
}

enum class GitLabSquashOption {
    NEVER,

    /** Allowed, off by default. */
    DEFAULT_OFF,

    /** Encouraged: on by default. */
    DEFAULT_ON,
    ALWAYS,
}

/** The lowest role that may do something to a protected branch. */
enum class GitLabBranchAccess {
    NO_ONE,
    DEVELOPERS,
    MAINTAINERS,

    /** The administrators of the server: show it, never offer it. */
    ADMINS,
}

/** The people, groups and deploy keys allowed besides the role are not here; saving keeps them. */
data class GitLabProtectedBranch(
    /** A name or a pattern, where a star stands for any text. */
    val name: String,
    val pushAccess: GitLabBranchAccess = GitLabBranchAccess.MAINTAINERS,
    val mergeAccess: GitLabBranchAccess = GitLabBranchAccess.MAINTAINERS,
    val allowForcePush: Boolean = false,
)

data class AzureDevOpsSettings(
    /** How many policies each branch has, for those that have one; `null` when they could not be read. */
    val branchPolicyCounts: Map<String, Int>? = null,
    /** In bytes; `null` without a limit. */
    val maximumFileSize: Long? = null,
)

/** The policies of one branch. A policy that covers other branches too stays as it is for them. */
data class AzureBranchPolicies(
    val branch: String,
    val requireMinimumReviewers: Boolean = false,
    /** From 1 to 10. */
    val minimumReviewers: Int = 2,
    val creatorVoteCounts: Boolean = false,
    val resetOnSourcePush: Boolean = false,
    val requireLinkedWorkItems: Boolean = false,
    val requireCommentResolution: Boolean = false,
    /** The ways to merge that are left; `null` without a limit. Never empty. */
    val mergeTypes: Set<AzureMergeType>? = null,
    val builds: List<AzureBuildPolicy> = emptyList(),
) {
    /** The policies that are on. */
    val count: Int
        get() = builds.count { it.isEnabled } +
            listOf(requireMinimumReviewers, requireLinkedWorkItems, requireCommentResolution, mergeTypes != null).count { it }
}

enum class AzureMergeType { NO_FAST_FORWARD, SQUASH, REBASE, REBASE_MERGE }

/** A build that checks a pull request. Which pipeline runs is chosen in Azure DevOps. */
data class AzureBuildPolicy(
    val id: Long,
    val name: String? = null,
    val isEnabled: Boolean = false,
    /** A pull request cannot complete without it. */
    val isRequired: Boolean = false,
    /** How long a result counts; 0 for ever, `null` when unknown. */
    val validMinutes: Int? = null,
)
