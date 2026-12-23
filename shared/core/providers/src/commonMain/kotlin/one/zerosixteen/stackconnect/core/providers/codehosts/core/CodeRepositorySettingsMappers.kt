package one.zerosixteen.stackconnect.core.providers.codehosts.core

import one.zerosixteen.stackconnect.core.model.CodeBranchRules
import one.zerosixteen.stackconnect.core.model.CodeHostSettings
import one.zerosixteen.stackconnect.core.model.CodeRepositorySettings
import one.zerosixteen.stackconnect.core.model.CodeSettingChange
import one.zerosixteen.stackconnect.core.model.CodeSettingFlag
import one.zerosixteen.stackconnect.core.model.CodeSettingFlagValue
import one.zerosixteen.stackconnect.core.model.CodeSettingsAccess
import one.zerosixteen.stackconnect.core.model.CodeSettingsPermission
import one.zerosixteen.stackconnect.core.model.GitHubBranchProtection
import one.zerosixteen.stackconnect.core.model.GitHubMergeMessage
import one.zerosixteen.stackconnect.core.model.GitHubMergeSettings
import one.zerosixteen.stackconnect.core.model.GitHubMergeTitle
import one.zerosixteen.stackconnect.core.model.GitHubPushRestrictions
import one.zerosixteen.stackconnect.core.model.GitHubSettings
import one.zerosixteen.stackconnect.core.model.GitHubSquashMessage
import one.zerosixteen.stackconnect.core.model.GitHubSquashTitle
import io.github.r1b2ns.stackcore.CodeBranchRules as CoreCodeBranchRules
import io.github.r1b2ns.stackcore.CodeHostSettings as CoreCodeHostSettings
import io.github.r1b2ns.stackcore.CodeRepositorySettings as CoreCodeRepositorySettings
import io.github.r1b2ns.stackcore.CodeSettingChange as CoreCodeSettingChange
import io.github.r1b2ns.stackcore.CodeSettingFlag as CoreCodeSettingFlag
import io.github.r1b2ns.stackcore.CodeSettingFlagValue as CoreCodeSettingFlagValue
import io.github.r1b2ns.stackcore.CodeSettingsAccess as CoreCodeSettingsAccess
import io.github.r1b2ns.stackcore.CodeSettingsPermission as CoreCodeSettingsPermission
import io.github.r1b2ns.stackcore.GitHubBranchProtection as CoreGitHubBranchProtection
import io.github.r1b2ns.stackcore.GitHubMergeMessage as CoreGitHubMergeMessage
import io.github.r1b2ns.stackcore.GitHubMergeSettings as CoreGitHubMergeSettings
import io.github.r1b2ns.stackcore.GitHubMergeTitle as CoreGitHubMergeTitle
import io.github.r1b2ns.stackcore.GitHubPushRestrictions as CoreGitHubPushRestrictions
import io.github.r1b2ns.stackcore.GitHubSettings as CoreGitHubSettings
import io.github.r1b2ns.stackcore.GitHubSquashMessage as CoreGitHubSquashMessage
import io.github.r1b2ns.stackcore.GitHubSquashTitle as CoreGitHubSquashTitle

fun CoreCodeSettingsAccess.toModel(): CodeSettingsAccess = when (this) {
    CoreCodeSettingsAccess.CAN_EDIT -> CodeSettingsAccess.CAN_EDIT
    CoreCodeSettingsAccess.READ_ONLY_TOKEN -> CodeSettingsAccess.READ_ONLY_TOKEN
    CoreCodeSettingsAccess.NOT_ADMIN -> CodeSettingsAccess.NOT_ADMIN
}

fun CodeSettingsAccess.toCore(): CoreCodeSettingsAccess = when (this) {
    CodeSettingsAccess.CAN_EDIT -> CoreCodeSettingsAccess.CAN_EDIT
    CodeSettingsAccess.READ_ONLY_TOKEN -> CoreCodeSettingsAccess.READ_ONLY_TOKEN
    CodeSettingsAccess.NOT_ADMIN -> CoreCodeSettingsAccess.NOT_ADMIN
}

fun CoreCodeSettingsPermission.toModel(): CodeSettingsPermission = when (this) {
    CoreCodeSettingsPermission.RENAME -> CodeSettingsPermission.RENAME
    CoreCodeSettingsPermission.EDIT_POLICIES -> CodeSettingsPermission.EDIT_POLICIES
    CoreCodeSettingsPermission.DISABLE -> CodeSettingsPermission.DISABLE
}

fun CodeSettingsPermission.toCore(): CoreCodeSettingsPermission = when (this) {
    CodeSettingsPermission.RENAME -> CoreCodeSettingsPermission.RENAME
    CodeSettingsPermission.EDIT_POLICIES -> CoreCodeSettingsPermission.EDIT_POLICIES
    CodeSettingsPermission.DISABLE -> CoreCodeSettingsPermission.DISABLE
}

fun CoreCodeSettingFlag.toModel(): CodeSettingFlag = when (this) {
    CoreCodeSettingFlag.TEMPLATE -> CodeSettingFlag.TEMPLATE
    CoreCodeSettingFlag.ISSUES -> CodeSettingFlag.ISSUES
    CoreCodeSettingFlag.PROJECTS -> CodeSettingFlag.PROJECTS
    CoreCodeSettingFlag.WIKI -> CodeSettingFlag.WIKI
    CoreCodeSettingFlag.DISCUSSIONS -> CodeSettingFlag.DISCUSSIONS
    CoreCodeSettingFlag.AUTO_MERGE -> CodeSettingFlag.AUTO_MERGE
    CoreCodeSettingFlag.DELETE_BRANCH_ON_MERGE -> CodeSettingFlag.DELETE_BRANCH_ON_MERGE
    CoreCodeSettingFlag.SUGGEST_UPDATE_BRANCH -> CodeSettingFlag.SUGGEST_UPDATE_BRANCH
    CoreCodeSettingFlag.FORKING -> CodeSettingFlag.FORKING
    CoreCodeSettingFlag.WEB_COMMIT_SIGNOFF -> CodeSettingFlag.WEB_COMMIT_SIGNOFF
    CoreCodeSettingFlag.DEPENDABOT_ALERTS -> CodeSettingFlag.DEPENDABOT_ALERTS
    CoreCodeSettingFlag.SECRET_SCANNING -> CodeSettingFlag.SECRET_SCANNING
    CoreCodeSettingFlag.PUSH_PROTECTION -> CodeSettingFlag.PUSH_PROTECTION
    CoreCodeSettingFlag.PIPELINE_MUST_SUCCEED -> CodeSettingFlag.PIPELINE_MUST_SUCCEED
    CoreCodeSettingFlag.SKIPPED_PIPELINE_SUCCEEDS -> CodeSettingFlag.SKIPPED_PIPELINE_SUCCEEDS
    CoreCodeSettingFlag.ALL_THREADS_RESOLVED -> CodeSettingFlag.ALL_THREADS_RESOLVED
    CoreCodeSettingFlag.REMOVE_SOURCE_BRANCH -> CodeSettingFlag.REMOVE_SOURCE_BRANCH
    CoreCodeSettingFlag.AUTOCLOSE_ISSUES -> CodeSettingFlag.AUTOCLOSE_ISSUES
    CoreCodeSettingFlag.CASE_ENFORCEMENT -> CodeSettingFlag.CASE_ENFORCEMENT
}

fun CodeSettingFlag.toCore(): CoreCodeSettingFlag = when (this) {
    CodeSettingFlag.TEMPLATE -> CoreCodeSettingFlag.TEMPLATE
    CodeSettingFlag.ISSUES -> CoreCodeSettingFlag.ISSUES
    CodeSettingFlag.PROJECTS -> CoreCodeSettingFlag.PROJECTS
    CodeSettingFlag.WIKI -> CoreCodeSettingFlag.WIKI
    CodeSettingFlag.DISCUSSIONS -> CoreCodeSettingFlag.DISCUSSIONS
    CodeSettingFlag.AUTO_MERGE -> CoreCodeSettingFlag.AUTO_MERGE
    CodeSettingFlag.DELETE_BRANCH_ON_MERGE -> CoreCodeSettingFlag.DELETE_BRANCH_ON_MERGE
    CodeSettingFlag.SUGGEST_UPDATE_BRANCH -> CoreCodeSettingFlag.SUGGEST_UPDATE_BRANCH
    CodeSettingFlag.FORKING -> CoreCodeSettingFlag.FORKING
    CodeSettingFlag.WEB_COMMIT_SIGNOFF -> CoreCodeSettingFlag.WEB_COMMIT_SIGNOFF
    CodeSettingFlag.DEPENDABOT_ALERTS -> CoreCodeSettingFlag.DEPENDABOT_ALERTS
    CodeSettingFlag.SECRET_SCANNING -> CoreCodeSettingFlag.SECRET_SCANNING
    CodeSettingFlag.PUSH_PROTECTION -> CoreCodeSettingFlag.PUSH_PROTECTION
    CodeSettingFlag.PIPELINE_MUST_SUCCEED -> CoreCodeSettingFlag.PIPELINE_MUST_SUCCEED
    CodeSettingFlag.SKIPPED_PIPELINE_SUCCEEDS -> CoreCodeSettingFlag.SKIPPED_PIPELINE_SUCCEEDS
    CodeSettingFlag.ALL_THREADS_RESOLVED -> CoreCodeSettingFlag.ALL_THREADS_RESOLVED
    CodeSettingFlag.REMOVE_SOURCE_BRANCH -> CoreCodeSettingFlag.REMOVE_SOURCE_BRANCH
    CodeSettingFlag.AUTOCLOSE_ISSUES -> CoreCodeSettingFlag.AUTOCLOSE_ISSUES
    CodeSettingFlag.CASE_ENFORCEMENT -> CoreCodeSettingFlag.CASE_ENFORCEMENT
}

fun CoreCodeSettingFlagValue.toModel() = CodeSettingFlagValue(flag.toModel(), isOn)

fun CodeSettingFlagValue.toCore() = CoreCodeSettingFlagValue(flag.toCore(), isOn)

fun CoreCodeRepositorySettings.toModel() = CodeRepositorySettings(
    name = name,
    description = description,
    homepage = homepage,
    topics = topics,
    defaultBranch = defaultBranch,
    visibility = visibility?.toModel(),
    isArchived = isArchived,
    roleName = roleName,
    access = access.toModel(),
    deniedPermissions = deniedPermissions.map { it.toModel() },
    canArchive = canArchive,
    flags = flags.map { it.toModel() },
    hostSettings = hostSettings.toModel(),
)

fun CodeRepositorySettings.toCore() = CoreCodeRepositorySettings(
    name = name,
    description = description,
    homepage = homepage,
    topics = topics,
    defaultBranch = defaultBranch,
    visibility = visibility?.toCore(),
    isArchived = isArchived,
    roleName = roleName,
    access = access.toCore(),
    deniedPermissions = deniedPermissions.map { it.toCore() },
    canArchive = canArchive,
    flags = flags.map { it.toCore() },
    hostSettings = hostSettings.toCore(),
)

fun CoreCodeHostSettings.toModel(): CodeHostSettings = when (this) {
    is CoreCodeHostSettings.GitHub -> CodeHostSettings.GitHub(settings.toModel())
    is CoreCodeHostSettings.GitLab -> CodeHostSettings.GitLab(settings.toModel())
    is CoreCodeHostSettings.AzureDevOps -> CodeHostSettings.AzureDevOps(settings.toModel())
}

fun CodeHostSettings.toCore(): CoreCodeHostSettings = when (this) {
    is CodeHostSettings.GitHub -> CoreCodeHostSettings.GitHub(settings.toCore())
    is CodeHostSettings.GitLab -> CoreCodeHostSettings.GitLab(settings.toCore())
    is CodeHostSettings.AzureDevOps -> CoreCodeHostSettings.AzureDevOps(settings.toCore())
}

fun CoreGitHubSettings.toModel() = GitHubSettings(
    merge = merge.toModel(),
    isOrganizationOwned = isOrganizationOwned,
    activeRulesets = activeRulesets?.toInt(),
    defaultBranchProtection = defaultBranchProtection?.toModel(),
    protectionNeedsPaidPlan = protectionNeedsPaidPlan,
)

fun GitHubSettings.toCore() = CoreGitHubSettings(
    merge = merge.toCore(),
    isOrganizationOwned = isOrganizationOwned,
    activeRulesets = activeRulesets?.toUInt(),
    defaultBranchProtection = defaultBranchProtection?.toCore(),
    protectionNeedsPaidPlan = protectionNeedsPaidPlan,
)

fun CoreGitHubMergeSettings.toModel() = GitHubMergeSettings(
    allowMergeCommit = allowMergeCommit,
    allowSquashMerge = allowSquashMerge,
    allowRebaseMerge = allowRebaseMerge,
    squashTitle = squashTitle.toModel(),
    squashMessage = squashMessage.toModel(),
    mergeTitle = mergeTitle.toModel(),
    mergeMessage = mergeMessage.toModel(),
)

fun GitHubMergeSettings.toCore() = CoreGitHubMergeSettings(
    allowMergeCommit = allowMergeCommit,
    allowSquashMerge = allowSquashMerge,
    allowRebaseMerge = allowRebaseMerge,
    squashTitle = squashTitle.toCore(),
    squashMessage = squashMessage.toCore(),
    mergeTitle = mergeTitle.toCore(),
    mergeMessage = mergeMessage.toCore(),
)

fun CoreGitHubBranchProtection.toModel() = GitHubBranchProtection(
    branch = branch,
    requirePullRequest = requirePullRequest,
    requiredApprovals = requiredApprovals.toInt(),
    dismissStaleReviews = dismissStaleReviews,
    requireCodeOwnerReviews = requireCodeOwnerReviews,
    requireStatusChecks = requireStatusChecks,
    statusChecks = statusChecks,
    requireUpToDate = requireUpToDate,
    requireConversationResolution = requireConversationResolution,
    requireLinearHistory = requireLinearHistory,
    allowForcePushes = allowForcePushes,
    allowDeletions = allowDeletions,
    enforceAdmins = enforceAdmins,
    restrictions = restrictions?.toModel(),
)

fun GitHubBranchProtection.toCore() = CoreGitHubBranchProtection(
    branch = branch,
    requirePullRequest = requirePullRequest,
    requiredApprovals = requiredApprovals.toUInt(),
    dismissStaleReviews = dismissStaleReviews,
    requireCodeOwnerReviews = requireCodeOwnerReviews,
    requireStatusChecks = requireStatusChecks,
    statusChecks = statusChecks,
    requireUpToDate = requireUpToDate,
    requireConversationResolution = requireConversationResolution,
    requireLinearHistory = requireLinearHistory,
    allowForcePushes = allowForcePushes,
    allowDeletions = allowDeletions,
    enforceAdmins = enforceAdmins,
    restrictions = restrictions?.toCore(),
)

fun CoreGitHubPushRestrictions.toModel() = GitHubPushRestrictions(users, teams, apps)

fun GitHubPushRestrictions.toCore() = CoreGitHubPushRestrictions(users, teams, apps)

fun CoreCodeBranchRules.toModel(): CodeBranchRules = when (this) {
    is CoreCodeBranchRules.GitHub -> CodeBranchRules.GitHub(protection.toModel())
    is CoreCodeBranchRules.GitLab -> CodeBranchRules.GitLab(branch.toModel())
    is CoreCodeBranchRules.AzureDevOps -> CodeBranchRules.AzureDevOps(policies.toModel())
}

fun CodeBranchRules.toCore(): CoreCodeBranchRules = when (this) {
    is CodeBranchRules.GitHub -> CoreCodeBranchRules.GitHub(protection.toCore())
    is CodeBranchRules.GitLab -> CoreCodeBranchRules.GitLab(branch.toCore())
    is CodeBranchRules.AzureDevOps -> CoreCodeBranchRules.AzureDevOps(policies.toCore())
}

fun CodeSettingChange.toCore(): CoreCodeSettingChange = when (this) {
    is CodeSettingChange.Name -> CoreCodeSettingChange.Name(value)
    is CodeSettingChange.Description -> CoreCodeSettingChange.Description(value)
    is CodeSettingChange.Homepage -> CoreCodeSettingChange.Homepage(value)
    is CodeSettingChange.Topics -> CoreCodeSettingChange.Topics(values)
    is CodeSettingChange.DefaultBranch -> CoreCodeSettingChange.DefaultBranch(value)
    is CodeSettingChange.Visibility -> CoreCodeSettingChange.Visibility(value.toCore())
    is CodeSettingChange.Archived -> CoreCodeSettingChange.Archived(value)
    is CodeSettingChange.Flag -> CoreCodeSettingChange.Flag(flag.toCore(), isOn)
    is CodeSettingChange.GitHubMerge -> CoreCodeSettingChange.GitHubMerge(settings.toCore())
    is CodeSettingChange.GitLabAccess -> CoreCodeSettingChange.GitLabAccess(feature.toCore(), level.toCore())
    is CodeSettingChange.GitLabMerge -> CoreCodeSettingChange.GitLabMergeMethod(method.toCore())
    is CodeSettingChange.GitLabSquash -> CoreCodeSettingChange.GitLabSquash(option.toCore())
}

fun CoreGitHubSquashTitle.toModel(): GitHubSquashTitle = when (this) {
    CoreGitHubSquashTitle.PULL_REQUEST_TITLE -> GitHubSquashTitle.PULL_REQUEST_TITLE
    CoreGitHubSquashTitle.COMMIT_OR_PULL_REQUEST_TITLE -> GitHubSquashTitle.COMMIT_OR_PULL_REQUEST_TITLE
}

fun GitHubSquashTitle.toCore(): CoreGitHubSquashTitle = when (this) {
    GitHubSquashTitle.PULL_REQUEST_TITLE -> CoreGitHubSquashTitle.PULL_REQUEST_TITLE
    GitHubSquashTitle.COMMIT_OR_PULL_REQUEST_TITLE -> CoreGitHubSquashTitle.COMMIT_OR_PULL_REQUEST_TITLE
}

fun CoreGitHubSquashMessage.toModel(): GitHubSquashMessage = when (this) {
    CoreGitHubSquashMessage.PULL_REQUEST_BODY -> GitHubSquashMessage.PULL_REQUEST_BODY
    CoreGitHubSquashMessage.COMMIT_MESSAGES -> GitHubSquashMessage.COMMIT_MESSAGES
    CoreGitHubSquashMessage.BLANK -> GitHubSquashMessage.BLANK
}

fun GitHubSquashMessage.toCore(): CoreGitHubSquashMessage = when (this) {
    GitHubSquashMessage.PULL_REQUEST_BODY -> CoreGitHubSquashMessage.PULL_REQUEST_BODY
    GitHubSquashMessage.COMMIT_MESSAGES -> CoreGitHubSquashMessage.COMMIT_MESSAGES
    GitHubSquashMessage.BLANK -> CoreGitHubSquashMessage.BLANK
}

fun CoreGitHubMergeTitle.toModel(): GitHubMergeTitle = when (this) {
    CoreGitHubMergeTitle.PULL_REQUEST_TITLE -> GitHubMergeTitle.PULL_REQUEST_TITLE
    CoreGitHubMergeTitle.MERGE_MESSAGE -> GitHubMergeTitle.MERGE_MESSAGE
}

fun GitHubMergeTitle.toCore(): CoreGitHubMergeTitle = when (this) {
    GitHubMergeTitle.PULL_REQUEST_TITLE -> CoreGitHubMergeTitle.PULL_REQUEST_TITLE
    GitHubMergeTitle.MERGE_MESSAGE -> CoreGitHubMergeTitle.MERGE_MESSAGE
}

fun CoreGitHubMergeMessage.toModel(): GitHubMergeMessage = when (this) {
    CoreGitHubMergeMessage.PULL_REQUEST_BODY -> GitHubMergeMessage.PULL_REQUEST_BODY
    CoreGitHubMergeMessage.PULL_REQUEST_TITLE -> GitHubMergeMessage.PULL_REQUEST_TITLE
    CoreGitHubMergeMessage.BLANK -> GitHubMergeMessage.BLANK
}

fun GitHubMergeMessage.toCore(): CoreGitHubMergeMessage = when (this) {
    GitHubMergeMessage.PULL_REQUEST_BODY -> CoreGitHubMergeMessage.PULL_REQUEST_BODY
    GitHubMergeMessage.PULL_REQUEST_TITLE -> CoreGitHubMergeMessage.PULL_REQUEST_TITLE
    GitHubMergeMessage.BLANK -> CoreGitHubMergeMessage.BLANK
}
