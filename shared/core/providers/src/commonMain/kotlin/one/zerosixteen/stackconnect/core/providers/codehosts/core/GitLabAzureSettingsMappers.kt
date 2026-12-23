package one.zerosixteen.stackconnect.core.providers.codehosts.core

import io.github.r1b2ns.stackcore.AzureBranchPolicyCount
import io.github.r1b2ns.stackcore.AzureSettings
import one.zerosixteen.stackconnect.core.model.AzureBranchPolicies
import one.zerosixteen.stackconnect.core.model.AzureBuildPolicy
import one.zerosixteen.stackconnect.core.model.AzureDevOpsSettings
import one.zerosixteen.stackconnect.core.model.AzureMergeType
import one.zerosixteen.stackconnect.core.model.GitLabAccessLevel
import one.zerosixteen.stackconnect.core.model.GitLabBranchAccess
import one.zerosixteen.stackconnect.core.model.GitLabFeature
import one.zerosixteen.stackconnect.core.model.GitLabFeatureAccess
import one.zerosixteen.stackconnect.core.model.GitLabMergeMethod
import one.zerosixteen.stackconnect.core.model.GitLabProtectedBranch
import one.zerosixteen.stackconnect.core.model.GitLabSettings
import one.zerosixteen.stackconnect.core.model.GitLabSquashOption
import io.github.r1b2ns.stackcore.AzureBranchPolicies as CoreAzureBranchPolicies
import io.github.r1b2ns.stackcore.AzureBuildPolicy as CoreAzureBuildPolicy
import io.github.r1b2ns.stackcore.GitLabAccessLevel as CoreGitLabAccessLevel
import io.github.r1b2ns.stackcore.GitLabBranchAccess as CoreGitLabBranchAccess
import io.github.r1b2ns.stackcore.GitLabFeature as CoreGitLabFeature
import io.github.r1b2ns.stackcore.GitLabFeatureAccess as CoreGitLabFeatureAccess
import io.github.r1b2ns.stackcore.GitLabMergeMethod as CoreGitLabMergeMethod
import io.github.r1b2ns.stackcore.GitLabProtectedBranch as CoreGitLabProtectedBranch
import io.github.r1b2ns.stackcore.GitLabSettings as CoreGitLabSettings
import io.github.r1b2ns.stackcore.GitLabSquashOption as CoreGitLabSquashOption

fun CoreGitLabSettings.toModel() = GitLabSettings(
    features = features.map { it.toModel() },
    mergeMethod = mergeMethod.toModel(),
    squashOption = squashOption.toModel(),
    protectedBranches = protectedBranches?.map { it.toModel() },
    approvalRules = approvalRules?.toInt(),
    approvalsNeedPaidPlan = approvalsNeedPaidPlan,
)

fun GitLabSettings.toCore() = CoreGitLabSettings(
    features = features.map { it.toCore() },
    mergeMethod = mergeMethod.toCore(),
    squashOption = squashOption.toCore(),
    protectedBranches = protectedBranches?.map { it.toCore() },
    approvalRules = approvalRules?.toUInt(),
    approvalsNeedPaidPlan = approvalsNeedPaidPlan,
)

fun CoreGitLabFeatureAccess.toModel() = GitLabFeatureAccess(feature.toModel(), level.toModel())

fun GitLabFeatureAccess.toCore() = CoreGitLabFeatureAccess(feature.toCore(), level.toCore())

fun CoreGitLabProtectedBranch.toModel() =
    GitLabProtectedBranch(name, pushAccess.toModel(), mergeAccess.toModel(), allowForcePush)

fun GitLabProtectedBranch.toCore() =
    CoreGitLabProtectedBranch(name, pushAccess.toCore(), mergeAccess.toCore(), allowForcePush)

fun AzureSettings.toModel() = AzureDevOpsSettings(
    branchPolicyCounts = branchPolicies?.associate { it.branch to it.count.toInt() },
    maximumFileSize = maximumFileSizeBytes,
)

fun AzureDevOpsSettings.toCore() = AzureSettings(
    branchPolicies = branchPolicyCounts?.map { (branch, count) -> AzureBranchPolicyCount(branch, count.toUInt()) },
    maximumFileSizeBytes = maximumFileSize,
)

fun CoreAzureBranchPolicies.toModel() = AzureBranchPolicies(
    branch = branch,
    requireMinimumReviewers = requireMinimumReviewers,
    minimumReviewers = minimumReviewers.toInt(),
    creatorVoteCounts = creatorVoteCounts,
    resetOnSourcePush = resetOnSourcePush,
    requireLinkedWorkItems = requireLinkedWorkItems,
    requireCommentResolution = requireCommentResolution,
    mergeTypes = if (limitMergeTypes) allowedMergeTypes else null,
    builds = builds.map { it.toModel() },
)

private val CoreAzureBranchPolicies.allowedMergeTypes: Set<AzureMergeType>
    get() = setOfNotNull(
        AzureMergeType.NO_FAST_FORWARD.takeIf { allowNoFastForward },
        AzureMergeType.SQUASH.takeIf { allowSquash },
        AzureMergeType.REBASE.takeIf { allowRebase },
        AzureMergeType.REBASE_MERGE.takeIf { allowRebaseMerge },
    )

/** Without a limit every way to merge is left. */
fun AzureBranchPolicies.toCore(): CoreAzureBranchPolicies {
    val allowed = mergeTypes ?: AzureMergeType.entries.toSet()
    return CoreAzureBranchPolicies(
        branch = branch,
        requireMinimumReviewers = requireMinimumReviewers,
        minimumReviewers = minimumReviewers.toUInt(),
        creatorVoteCounts = creatorVoteCounts,
        resetOnSourcePush = resetOnSourcePush,
        requireLinkedWorkItems = requireLinkedWorkItems,
        requireCommentResolution = requireCommentResolution,
        limitMergeTypes = mergeTypes != null,
        allowNoFastForward = AzureMergeType.NO_FAST_FORWARD in allowed,
        allowSquash = AzureMergeType.SQUASH in allowed,
        allowRebase = AzureMergeType.REBASE in allowed,
        allowRebaseMerge = AzureMergeType.REBASE_MERGE in allowed,
        builds = builds.map { it.toCore() },
    )
}

fun CoreAzureBuildPolicy.toModel() = AzureBuildPolicy(id, displayName, isEnabled, isBlocking, validMinutes?.toInt())

fun AzureBuildPolicy.toCore() = CoreAzureBuildPolicy(id, name, isEnabled, isRequired, validMinutes?.toUInt())

fun CoreGitLabFeature.toModel(): GitLabFeature = when (this) {
    CoreGitLabFeature.ISSUES -> GitLabFeature.ISSUES
    CoreGitLabFeature.MERGE_REQUESTS -> GitLabFeature.MERGE_REQUESTS
    CoreGitLabFeature.WIKI -> GitLabFeature.WIKI
    CoreGitLabFeature.BUILDS -> GitLabFeature.BUILDS
    CoreGitLabFeature.CONTAINER_REGISTRY -> GitLabFeature.CONTAINER_REGISTRY
    CoreGitLabFeature.PACKAGE_REGISTRY -> GitLabFeature.PACKAGE_REGISTRY
}

fun GitLabFeature.toCore(): CoreGitLabFeature = when (this) {
    GitLabFeature.ISSUES -> CoreGitLabFeature.ISSUES
    GitLabFeature.MERGE_REQUESTS -> CoreGitLabFeature.MERGE_REQUESTS
    GitLabFeature.WIKI -> CoreGitLabFeature.WIKI
    GitLabFeature.BUILDS -> CoreGitLabFeature.BUILDS
    GitLabFeature.CONTAINER_REGISTRY -> CoreGitLabFeature.CONTAINER_REGISTRY
    GitLabFeature.PACKAGE_REGISTRY -> CoreGitLabFeature.PACKAGE_REGISTRY
}

fun CoreGitLabAccessLevel.toModel(): GitLabAccessLevel = when (this) {
    CoreGitLabAccessLevel.ENABLED -> GitLabAccessLevel.ENABLED
    CoreGitLabAccessLevel.PRIVATE -> GitLabAccessLevel.PRIVATE
    CoreGitLabAccessLevel.DISABLED -> GitLabAccessLevel.DISABLED
}

fun GitLabAccessLevel.toCore(): CoreGitLabAccessLevel = when (this) {
    GitLabAccessLevel.ENABLED -> CoreGitLabAccessLevel.ENABLED
    GitLabAccessLevel.PRIVATE -> CoreGitLabAccessLevel.PRIVATE
    GitLabAccessLevel.DISABLED -> CoreGitLabAccessLevel.DISABLED
}

fun CoreGitLabMergeMethod.toModel(): GitLabMergeMethod = when (this) {
    CoreGitLabMergeMethod.MERGE -> GitLabMergeMethod.MERGE
    CoreGitLabMergeMethod.REBASE_MERGE -> GitLabMergeMethod.REBASE_MERGE
    CoreGitLabMergeMethod.FAST_FORWARD -> GitLabMergeMethod.FAST_FORWARD
}

fun GitLabMergeMethod.toCore(): CoreGitLabMergeMethod = when (this) {
    GitLabMergeMethod.MERGE -> CoreGitLabMergeMethod.MERGE
    GitLabMergeMethod.REBASE_MERGE -> CoreGitLabMergeMethod.REBASE_MERGE
    GitLabMergeMethod.FAST_FORWARD -> CoreGitLabMergeMethod.FAST_FORWARD
}

fun CoreGitLabSquashOption.toModel(): GitLabSquashOption = when (this) {
    CoreGitLabSquashOption.NEVER -> GitLabSquashOption.NEVER
    CoreGitLabSquashOption.DEFAULT_OFF -> GitLabSquashOption.DEFAULT_OFF
    CoreGitLabSquashOption.DEFAULT_ON -> GitLabSquashOption.DEFAULT_ON
    CoreGitLabSquashOption.ALWAYS -> GitLabSquashOption.ALWAYS
}

fun GitLabSquashOption.toCore(): CoreGitLabSquashOption = when (this) {
    GitLabSquashOption.NEVER -> CoreGitLabSquashOption.NEVER
    GitLabSquashOption.DEFAULT_OFF -> CoreGitLabSquashOption.DEFAULT_OFF
    GitLabSquashOption.DEFAULT_ON -> CoreGitLabSquashOption.DEFAULT_ON
    GitLabSquashOption.ALWAYS -> CoreGitLabSquashOption.ALWAYS
}

fun CoreGitLabBranchAccess.toModel(): GitLabBranchAccess = when (this) {
    CoreGitLabBranchAccess.NO_ONE -> GitLabBranchAccess.NO_ONE
    CoreGitLabBranchAccess.DEVELOPERS -> GitLabBranchAccess.DEVELOPERS
    CoreGitLabBranchAccess.MAINTAINERS -> GitLabBranchAccess.MAINTAINERS
    CoreGitLabBranchAccess.ADMINS -> GitLabBranchAccess.ADMINS
}

fun GitLabBranchAccess.toCore(): CoreGitLabBranchAccess = when (this) {
    GitLabBranchAccess.NO_ONE -> CoreGitLabBranchAccess.NO_ONE
    GitLabBranchAccess.DEVELOPERS -> CoreGitLabBranchAccess.DEVELOPERS
    GitLabBranchAccess.MAINTAINERS -> CoreGitLabBranchAccess.MAINTAINERS
    GitLabBranchAccess.ADMINS -> CoreGitLabBranchAccess.ADMINS
}
