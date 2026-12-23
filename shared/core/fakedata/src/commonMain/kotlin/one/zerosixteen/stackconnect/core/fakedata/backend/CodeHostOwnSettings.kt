package one.zerosixteen.stackconnect.core.fakedata.backend

import io.github.r1b2ns.stackcore.CodeHostException
import io.github.r1b2ns.stackcore.CodeHostKind
import io.github.r1b2ns.stackcore.CodeHostRepositorySettings
import io.github.r1b2ns.stackcore.NoHandle
import one.zerosixteen.stackconnect.core.model.AzureBranchPolicies
import one.zerosixteen.stackconnect.core.model.AzureBuildPolicy
import one.zerosixteen.stackconnect.core.model.AzureDevOpsSettings
import one.zerosixteen.stackconnect.core.model.CodeBranchRules
import one.zerosixteen.stackconnect.core.model.CodeHostSettings
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeRepositorySettings
import one.zerosixteen.stackconnect.core.model.CodeSettingChange
import one.zerosixteen.stackconnect.core.model.CodeSettingFlag
import one.zerosixteen.stackconnect.core.model.CodeSettingFlagValue
import one.zerosixteen.stackconnect.core.model.CodeSettingsAccess
import one.zerosixteen.stackconnect.core.model.CodeSettingsPermission
import one.zerosixteen.stackconnect.core.model.GitLabAccessLevel
import one.zerosixteen.stackconnect.core.model.GitLabFeature
import one.zerosixteen.stackconnect.core.model.GitLabFeatureAccess
import one.zerosixteen.stackconnect.core.model.GitLabMergeMethod
import one.zerosixteen.stackconnect.core.model.GitLabProtectedBranch
import one.zerosixteen.stackconnect.core.model.GitLabSettings
import one.zerosixteen.stackconnect.core.model.GitLabSquashOption
import one.zerosixteen.stackconnect.core.model.branchName
import one.zerosixteen.stackconnect.core.providers.codehosts.applying
import one.zerosixteen.stackconnect.core.providers.codehosts.core.OwnRepositorySettings
import one.zerosixteen.stackconnect.core.providers.codehosts.core.toCore
import one.zerosixteen.stackconnect.core.providers.codehosts.core.toModel

/** The settings of a repository of GitLab or Azure DevOps and the rules of its branches, by name or pattern. */
internal class OwnSettings(var settings: CodeRepositorySettings, val rules: LinkedHashMap<String, CodeBranchRules>) {
    /** The settings list the rules too: both always say the same. */
    fun current(): CodeRepositorySettings = settings.copy(
        hostSettings = when (val own = settings.hostSettings) {
            is CodeHostSettings.GitLab -> {
                val branches = rules.values.filterIsInstance<CodeBranchRules.GitLab>().map { it.branch }
                CodeHostSettings.GitLab(own.settings.copy(protectedBranches = branches))
            }

            is CodeHostSettings.AzureDevOps -> {
                val policies = rules.values.filterIsInstance<CodeBranchRules.AzureDevOps>().map { it.policies }
                CodeHostSettings.AzureDevOps(own.settings.copy(branchPolicyCounts = policies.associate { it.branch to it.count }))
            }

            is CodeHostSettings.GitHub -> {
                own
            }
        },
    )
}

/** The settings of GitLab and Azure DevOps, in the models of the app. */
internal class FakeOwnSettings(private val store: FakeStore<CodeHostState>, private val access: FakeTokenAccess) :
    CodeHostRepositorySettings(NoHandle),
    OwnRepositorySettings {
    private fun CodeHostState.own(repository: CodeRepository): Pair<CodeRepositoryState, OwnSettings> {
        val state = repository(repository.toCore())
        return state to (state.ownSettings ?: throw CodeHostException.MissingScope())
    }

    override suspend fun readSettings(repository: CodeRepository): CodeRepositorySettings = store.reading(access) {
        val settings = own(repository).second.current()
        if (access == FakeTokenAccess.READ_ONLY) settings.copy(access = CodeSettingsAccess.READ_ONLY_TOKEN) else settings
    }

    override suspend fun applyChange(repository: CodeRepository, change: CodeSettingChange) = store.writing(access) {
        val (state, own) = own(repository)
        if (change is CodeSettingChange.DefaultBranch) {
            if (state.branches.none { it.name == change.value }) throw CodeHostException.Rejected("The branch ${change.value} was not found.")
            state.branches.replaceAll { it.copy(isDefault = it.name == change.value) }
        }
        own.settings = own.settings.applying(change)
        // Only the name that shows changes: the address stays.
        state.record = state.record.copy(
            name = own.settings.name,
            summary = own.settings.description ?: state.record.summary,
            defaultBranch = own.settings.defaultBranch,
            visibility = own.settings.visibility?.toCore() ?: state.record.visibility,
        )
    }

    override suspend fun rulesOf(repository: CodeRepository, branch: String): CodeBranchRules? = store.reading(access) {
        own(repository).second.rules[branch]
    }

    override suspend fun saveRules(repository: CodeRepository, rules: CodeBranchRules): CodeBranchRules = store.writing(access) {
        val (state, own) = own(repository)
        own.rules[rules.branchName] = rules
        state.showProtected(own)
        rules
    }

    override suspend fun removeRules(repository: CodeRepository, branch: String) = store.writing(access) {
        val (state, own) = own(repository)
        own.rules -= branch
        state.showProtected(own)
    }

    private fun CodeRepositoryState.showProtected(own: OwnSettings) {
        branches.replaceAll { branch -> branch.copy(isProtected = own.rules.keys.any { branch.name.isCoveredBy(it) }) }
    }

    override fun close() = Unit
}

/** A star stands for any text. */
private fun String.isCoveredBy(pattern: String): Boolean = Regex(pattern.split('*').joinToString(".*") { Regex.escape(it) }).matches(this)

internal fun CodeRepositoryState.addOwnSettings() {
    ownSettings = if (record.host == CodeHostKind.GIT_LAB) gitLabSettings() else azureSettings()
}

/** One project is of an owner on a paid plan, the others of a maintainer on the free one. */
private fun CodeRepositoryState.gitLabSettings(): OwnSettings {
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
    val settings = GitLabSettings(
        features = features,
        mergeMethod = GitLabMergeMethod.MERGE,
        squashOption = GitLabSquashOption.DEFAULT_OFF,
        approvalRules = if (isPaid) 2 else null,
        approvalsNeedPaidPlan = !isPaid,
    )
    val general = CodeRepositorySettings(
        name = record.name,
        description = record.summary,
        topics = listOf("maps", "offline", "hiking"),
        defaultBranch = defaultBranch,
        visibility = record.visibility.toModel(),
        roleName = if (isPaid) "Owner" else "Maintainer",
        access = CodeSettingsAccess.CAN_EDIT,
        canArchive = isPaid,
        flags = flags.map { (flag, isOn) -> CodeSettingFlagValue(flag, isOn) },
        hostSettings = CodeHostSettings.GitLab(settings),
    )
    return OwnSettings(general, linkedMapOf(defaultBranch to CodeBranchRules.GitLab(GitLabProtectedBranch(defaultBranch))))
}

/** One repository misses a permission, as many of large organizations do. */
private fun CodeRepositoryState.azureSettings(): OwnSettings {
    val isLimited = !record.fullPath.endsWith("Trailhead")
    val policies = AzureBranchPolicies(
        branch = defaultBranch,
        requireMinimumReviewers = true,
        minimumReviewers = 2,
        resetOnSourcePush = true,
        requireLinkedWorkItems = true,
        builds = listOf(AzureBuildPolicy(id = 31, name = "CI", isEnabled = true, isRequired = true, validMinutes = HALF_DAY)),
    )
    val general = CodeRepositorySettings(
        name = record.name,
        defaultBranch = defaultBranch,
        access = CodeSettingsAccess.CAN_EDIT,
        deniedPermissions = if (isLimited) listOf(CodeSettingsPermission.RENAME, CodeSettingsPermission.DISABLE) else emptyList(),
        canArchive = !isLimited,
        flags = listOf(CodeSettingFlagValue(CodeSettingFlag.CASE_ENFORCEMENT, isOn = true)),
        hostSettings = CodeHostSettings.AzureDevOps(AzureDevOpsSettings(maximumFileSize = FILE_LIMIT)),
    )
    return OwnSettings(general, linkedMapOf(defaultBranch to CodeBranchRules.AzureDevOps(policies)))
}

private const val HALF_DAY = 720
private const val FILE_LIMIT = 10L * 1024 * 1024
