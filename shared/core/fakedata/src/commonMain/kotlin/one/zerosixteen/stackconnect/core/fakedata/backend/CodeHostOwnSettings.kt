package one.zerosixteen.stackconnect.core.fakedata.backend

import io.github.r1b2ns.stackcore.AzureBranchPolicies
import io.github.r1b2ns.stackcore.AzureBranchPolicyCount
import io.github.r1b2ns.stackcore.AzureBuildPolicy
import io.github.r1b2ns.stackcore.AzureSettings
import io.github.r1b2ns.stackcore.CodeBranchRules
import io.github.r1b2ns.stackcore.CodeHostKind
import io.github.r1b2ns.stackcore.CodeHostSettings
import io.github.r1b2ns.stackcore.CodeRepositorySettings
import io.github.r1b2ns.stackcore.CodeSettingFlag
import io.github.r1b2ns.stackcore.CodeSettingFlagValue
import io.github.r1b2ns.stackcore.CodeSettingsAccess
import io.github.r1b2ns.stackcore.CodeSettingsPermission
import io.github.r1b2ns.stackcore.GitLabAccessLevel
import io.github.r1b2ns.stackcore.GitLabBranchAccess
import io.github.r1b2ns.stackcore.GitLabFeature
import io.github.r1b2ns.stackcore.GitLabFeatureAccess
import io.github.r1b2ns.stackcore.GitLabMergeMethod
import io.github.r1b2ns.stackcore.GitLabProtectedBranch
import io.github.r1b2ns.stackcore.GitLabSettings
import io.github.r1b2ns.stackcore.GitLabSquashOption

/** The settings of GitLab and Azure DevOps list the rules of the branches too: both always say the same. */
internal fun CodeRepositoryState.withRules(settings: CodeRepositorySettings): CodeRepositorySettings = settings.copy(
    hostSettings = when (val own = settings.hostSettings) {
        is CodeHostSettings.GitHub -> {
            own
        }

        is CodeHostSettings.GitLab -> {
            val branches = rules.values.filterIsInstance<CodeBranchRules.GitLab>().map { it.branch }
            CodeHostSettings.GitLab(own.settings.copy(protectedBranches = branches))
        }

        is CodeHostSettings.AzureDevOps -> {
            val policies = rules.values.filterIsInstance<CodeBranchRules.AzureDevOps>().map { it.policies }
            CodeHostSettings.AzureDevOps(own.settings.copy(branchPolicies = policies.map { AzureBranchPolicyCount(it.branch, it.count) }))
        }
    },
)

/** The policies that are on. */
private val AzureBranchPolicies.count: UInt
    get() = (
        builds.count { it.isEnabled } +
            listOf(requireMinimumReviewers, requireLinkedWorkItems, requireCommentResolution, limitMergeTypes).count { it }
    ).toUInt()

/** A star stands for any text. */
internal fun String.isCoveredBy(pattern: String): Boolean = Regex(pattern.split('*').joinToString(".*") { Regex.escape(it) }).matches(this)

internal fun CodeRepositoryState.addOwnSettings() {
    if (record.host == CodeHostKind.GIT_LAB) addGitLabSettings() else addAzureSettings()
}

/** One project is of an owner on a paid plan, the others of a maintainer on the free one. */
private fun CodeRepositoryState.addGitLabSettings() {
    val isPaid = record.fullPath.endsWith("api-gateway")
    val flags = listOf(
        CodeSettingFlag.PIPELINE_MUST_SUCCEED to true,
        CodeSettingFlag.SKIPPED_PIPELINE_SUCCEEDS to false,
        CodeSettingFlag.ALL_THREADS_RESOLVED to true,
        CodeSettingFlag.REMOVE_SOURCE_BRANCH to true,
        CodeSettingFlag.AUTOCLOSE_ISSUES to true,
    )
    val features = GitLabFeature.entries.map {
        GitLabFeatureAccess(it, if (it == GitLabFeature.WIKI) GitLabAccessLevel.DISABLED else GitLabAccessLevel.ENABLED)
    }
    val own = GitLabSettings(
        features = features,
        mergeMethod = GitLabMergeMethod.MERGE,
        squashOption = GitLabSquashOption.DEFAULT_OFF,
        protectedBranches = null,
        approvalRules = if (isPaid) 2u else null,
        approvalsNeedPaidPlan = !isPaid,
    )
    settings = CodeRepositorySettings(
        name = record.name,
        description = record.summary,
        homepage = null,
        topics = listOf("maps", "offline", "hiking"),
        defaultBranch = defaultBranch,
        visibility = record.visibility,
        isArchived = false,
        roleName = if (isPaid) "Owner" else "Maintainer",
        access = CodeSettingsAccess.CAN_EDIT,
        deniedPermissions = emptyList(),
        canArchive = isPaid,
        flags = flags.map { (flag, isOn) -> CodeSettingFlagValue(flag, isOn) },
        hostSettings = CodeHostSettings.GitLab(own),
    )
    val maintainers = GitLabBranchAccess.MAINTAINERS
    rules[defaultBranch] = CodeBranchRules.GitLab(GitLabProtectedBranch(defaultBranch, maintainers, maintainers))
}

/** One repository misses a permission, as many of large organizations do. */
private fun CodeRepositoryState.addAzureSettings() {
    val isLimited = !record.fullPath.endsWith("Trailhead")
    val policies = AzureBranchPolicies(
        branch = defaultBranch,
        requireMinimumReviewers = true,
        minimumReviewers = 2u,
        resetOnSourcePush = true,
        requireLinkedWorkItems = true,
        builds = listOf(AzureBuildPolicy(id = 31, displayName = "CI", isEnabled = true, isBlocking = true, validMinutes = HALF_DAY)),
    )
    settings = CodeRepositorySettings(
        name = record.name,
        description = null,
        homepage = null,
        topics = null,
        defaultBranch = defaultBranch,
        visibility = null,
        isArchived = false,
        roleName = null,
        access = CodeSettingsAccess.CAN_EDIT,
        deniedPermissions = if (isLimited) listOf(CodeSettingsPermission.RENAME, CodeSettingsPermission.DISABLE) else emptyList(),
        canArchive = !isLimited,
        flags = listOf(CodeSettingFlagValue(CodeSettingFlag.CASE_ENFORCEMENT, isOn = true)),
        hostSettings = CodeHostSettings.AzureDevOps(AzureSettings(branchPolicies = null, maximumFileSizeBytes = FILE_LIMIT)),
    )
    rules[defaultBranch] = CodeBranchRules.AzureDevOps(policies)
}

private const val HALF_DAY = 720u
private const val FILE_LIMIT = 10L * 1024 * 1024
