package one.zerosixteen.stackconnect.feature.code.settings

import androidx.compose.runtime.Composable
import one.zerosixteen.stackconnect.core.model.AzureBuildPolicy
import one.zerosixteen.stackconnect.core.model.AzureMergeType
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeSettingFlag
import one.zerosixteen.stackconnect.core.model.GitHubBranchProtection
import one.zerosixteen.stackconnect.core.model.GitLabAccessLevel
import one.zerosixteen.stackconnect.core.model.GitLabBranchAccess
import one.zerosixteen.stackconnect.core.model.GitLabFeature
import one.zerosixteen.stackconnect.core.model.GitLabMergeMethod
import one.zerosixteen.stackconnect.core.model.GitLabSquashOption
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_azure_merge_semi_linear
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_archive
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_archive_message
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_archive_project
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_azure_case
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_azure_expires
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_azure_never_expires
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_azure_optional
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_azure_required
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_azure_type_merge
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_azure_type_merge_help
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_azure_type_rebase
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_azure_type_rebase_help
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_azure_type_semi_linear
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_azure_type_semi_linear_help
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_azure_type_squash
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_azure_type_squash_help
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_danger_footer_azure
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_danger_footer_github
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_danger_footer_gitlab
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_delete_branch_on_merge
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_dependabot
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_disable
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_disable_message
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_enable
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_forking
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_gitlab_access_enabled
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_gitlab_access_private
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_gitlab_autoclose
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_gitlab_level_developers
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_gitlab_level_no_one
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_gitlab_merge_merge
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_gitlab_merge_semi_linear
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_gitlab_packages
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_gitlab_pipeline
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_gitlab_remove_source
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_gitlab_skipped
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_gitlab_squash_allow
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_gitlab_squash_always
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_gitlab_squash_encourage
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_gitlab_squash_never
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_gitlab_threads
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_none
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_not_protected
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_off
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_push_protection
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_signoff
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_suggest_update
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_summary_approvals
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_summary_checks
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_summary_conversations
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_summary_protected
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_template
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_topics_summary
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_unarchive
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_unarchive_project
import one.zerosixteen.stackconnect.feature.code.home.shown
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

// Names the hosts do not translate stay in English.
private const val ISSUES = "Issues"
private const val PROJECTS = "Projects"
private const val WIKI = "Wiki"
private const val DISCUSSIONS = "Discussions"
private const val AUTO_MERGE = "Auto-merge"
private const val SECRET_SCANNING = "Secret scanning"
private const val MERGE_REQUESTS = "Merge requests"
private const val CI_CD = "CI/CD"
private const val CONTAINER_REGISTRY = "Container registry"
private const val FAST_FORWARD = "Fast-forward"
internal const val SQUASH = "Squash"
internal const val RULESETS = "Rulesets"

@Composable
@Suppress("CyclomaticComplexMethod")
internal fun CodeSettingFlag.title(): String = when (this) {
    CodeSettingFlag.TEMPLATE -> stringResource(Res.string.code_repo_settings_template)
    CodeSettingFlag.ISSUES -> ISSUES
    CodeSettingFlag.PROJECTS -> PROJECTS
    CodeSettingFlag.WIKI -> WIKI
    CodeSettingFlag.DISCUSSIONS -> DISCUSSIONS
    CodeSettingFlag.AUTO_MERGE -> AUTO_MERGE
    CodeSettingFlag.DELETE_BRANCH_ON_MERGE -> stringResource(Res.string.code_repo_settings_delete_branch_on_merge)
    CodeSettingFlag.SUGGEST_UPDATE_BRANCH -> stringResource(Res.string.code_repo_settings_suggest_update)
    CodeSettingFlag.FORKING -> stringResource(Res.string.code_repo_settings_forking)
    CodeSettingFlag.WEB_COMMIT_SIGNOFF -> stringResource(Res.string.code_repo_settings_signoff)
    CodeSettingFlag.DEPENDABOT_ALERTS -> stringResource(Res.string.code_repo_settings_dependabot)
    CodeSettingFlag.SECRET_SCANNING -> SECRET_SCANNING
    CodeSettingFlag.PUSH_PROTECTION -> stringResource(Res.string.code_repo_settings_push_protection)
    CodeSettingFlag.PIPELINE_MUST_SUCCEED -> stringResource(Res.string.code_repo_settings_gitlab_pipeline)
    CodeSettingFlag.SKIPPED_PIPELINE_SUCCEEDS -> stringResource(Res.string.code_repo_settings_gitlab_skipped)
    CodeSettingFlag.ALL_THREADS_RESOLVED -> stringResource(Res.string.code_repo_settings_gitlab_threads)
    CodeSettingFlag.REMOVE_SOURCE_BRANCH -> stringResource(Res.string.code_repo_settings_gitlab_remove_source)
    CodeSettingFlag.AUTOCLOSE_ISSUES -> stringResource(Res.string.code_repo_settings_gitlab_autoclose)
    CodeSettingFlag.CASE_ENFORCEMENT -> stringResource(Res.string.code_repo_settings_azure_case)
}

@Composable
internal fun GitLabFeature.title(): String = when (this) {
    GitLabFeature.ISSUES -> ISSUES
    GitLabFeature.MERGE_REQUESTS -> MERGE_REQUESTS
    GitLabFeature.WIKI -> WIKI
    GitLabFeature.BUILDS -> CI_CD
    GitLabFeature.CONTAINER_REGISTRY -> CONTAINER_REGISTRY
    GitLabFeature.PACKAGE_REGISTRY -> stringResource(Res.string.code_repo_settings_gitlab_packages)
}

@Composable
internal fun GitLabAccessLevel.title(): String = when (this) {
    GitLabAccessLevel.ENABLED -> stringResource(Res.string.code_repo_settings_gitlab_access_enabled)
    GitLabAccessLevel.PRIVATE -> stringResource(Res.string.code_repo_settings_gitlab_access_private)
    GitLabAccessLevel.DISABLED -> stringResource(Res.string.code_repo_settings_off)
}

@Composable
internal fun GitLabMergeMethod.title(): String = when (this) {
    GitLabMergeMethod.MERGE -> stringResource(Res.string.code_repo_settings_gitlab_merge_merge)
    GitLabMergeMethod.REBASE_MERGE -> stringResource(Res.string.code_repo_settings_gitlab_merge_semi_linear)
    GitLabMergeMethod.FAST_FORWARD -> FAST_FORWARD
}

@Composable
internal fun GitLabSquashOption.title(): String = when (this) {
    GitLabSquashOption.NEVER -> stringResource(Res.string.code_repo_settings_gitlab_squash_never)
    GitLabSquashOption.DEFAULT_OFF -> stringResource(Res.string.code_repo_settings_gitlab_squash_allow)
    GitLabSquashOption.DEFAULT_ON -> stringResource(Res.string.code_repo_settings_gitlab_squash_encourage)
    GitLabSquashOption.ALWAYS -> stringResource(Res.string.code_repo_settings_gitlab_squash_always)
}

@Composable
internal fun GitLabBranchAccess.title(): String = when (this) {
    GitLabBranchAccess.NO_ONE -> stringResource(Res.string.code_repo_settings_gitlab_level_no_one)
    GitLabBranchAccess.DEVELOPERS -> stringResource(Res.string.code_repo_settings_gitlab_level_developers)
    GitLabBranchAccess.MAINTAINERS -> "Maintainers"
    GitLabBranchAccess.ADMINS -> "Admins"
}

/** As the list and the summary name them. */
internal val GitHubMethod.shortName: String
    get() = when (this) {
        GitHubMethod.MERGE -> "Merge"
        GitHubMethod.SQUASH -> SQUASH
        GitHubMethod.REBASE -> "Rebase"
    }

@Composable
internal fun AzureMergeType.shortName(): String = when (this) {
    AzureMergeType.NO_FAST_FORWARD -> "Merge"
    AzureMergeType.SQUASH -> SQUASH
    AzureMergeType.REBASE -> "Rebase"
    AzureMergeType.REBASE_MERGE -> stringResource(Res.string.android_azure_merge_semi_linear)
}

internal val AzureMergeType.words: Pair<StringResource, StringResource>
    get() = when (this) {
        AzureMergeType.NO_FAST_FORWARD -> {
            Res.string.code_repo_settings_azure_type_merge to
                Res.string.code_repo_settings_azure_type_merge_help
        }

        AzureMergeType.SQUASH -> {
            Res.string.code_repo_settings_azure_type_squash to Res.string.code_repo_settings_azure_type_squash_help
        }

        AzureMergeType.REBASE -> {
            Res.string.code_repo_settings_azure_type_rebase to Res.string.code_repo_settings_azure_type_rebase_help
        }

        AzureMergeType.REBASE_MERGE -> {
            Res.string.code_repo_settings_azure_type_semi_linear to Res.string.code_repo_settings_azure_type_semi_linear_help
        }
    }

/** "2 approvals · checks · conversations resolved". */
@Composable
internal fun GitHubBranchProtection?.summary(): String {
    if (this == null) return stringResource(Res.string.code_repo_settings_not_protected)
    val parts = listOfNotNull(
        if (requirePullRequest) {
            pluralStringResource(Res.plurals.code_repo_settings_summary_approvals, requiredApprovals, requiredApprovals)
        } else {
            null
        },
        if (requireStatusChecks) stringResource(Res.string.code_repo_settings_summary_checks) else null,
        if (requireConversationResolution) stringResource(Res.string.code_repo_settings_summary_conversations) else null,
    )
    return parts.joinToString(" · ").ifEmpty { stringResource(Res.string.code_repo_settings_summary_protected) }
}

@Composable
internal fun List<String>?.topicsSummary(): String {
    if (isNullOrEmpty()) return stringResource(Res.string.code_repo_settings_none)
    val shown = take(SHOWN_TOPICS).joinToString(", ")
    return if (size > SHOWN_TOPICS) stringResource(Res.string.code_repo_settings_topics_summary, shown, size - SHOWN_TOPICS) else shown
}

/** "Required · expires in 12h". */
@Composable
internal fun AzureBuildPolicy.summary(): String = listOfNotNull(
    stringResource(if (isRequired) Res.string.code_repo_settings_azure_required else Res.string.code_repo_settings_azure_optional),
    validMinutes?.let {
        if (it <= 0) {
            stringResource(Res.string.code_repo_settings_azure_never_expires)
        } else {
            stringResource(Res.string.code_repo_settings_azure_expires, validity(it))
        }
    },
).joinToString(" · ")

/** What archiving is called on each host, and what it does. */
internal class ArchiveWords(
    val archive: StringResource,
    val restore: StringResource,
    val message: StringResource,
    val footer: StringResource,
)

internal val CodeHostKind.archiveWords: ArchiveWords
    get() = when (this) {
        CodeHostKind.GITLAB -> ArchiveWords(
            Res.string.code_repo_settings_archive_project,
            Res.string.code_repo_settings_unarchive_project,
            Res.string.code_repo_settings_archive_message,
            Res.string.code_repo_settings_danger_footer_gitlab,
        )

        CodeHostKind.AZURE_DEV_OPS -> ArchiveWords(
            Res.string.code_repo_settings_disable,
            Res.string.code_repo_settings_enable,
            Res.string.code_repo_settings_disable_message,
            Res.string.code_repo_settings_danger_footer_azure,
        )

        else -> ArchiveWords(
            Res.string.code_repo_settings_archive,
            Res.string.code_repo_settings_unarchive,
            Res.string.code_repo_settings_archive_message,
            Res.string.code_repo_settings_danger_footer_github,
        )
    }

private const val SHOWN_TOPICS = 2
