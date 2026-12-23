package one.zerosixteen.stackconnect.feature.code.common

import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeRepositoryVisibility
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostWrite
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.code_actions_read_only_azure
import one.zerosixteen.stackconnect.core.resources.code_actions_read_only_github
import one.zerosixteen.stackconnect.core.resources.code_actions_read_only_gitlab
import one.zerosixteen.stackconnect.core.resources.code_feed_read_only_github
import one.zerosixteen.stackconnect.core.resources.code_feed_read_only_gitlab
import one.zerosixteen.stackconnect.core.resources.code_issues_read_only_azure
import one.zerosixteen.stackconnect.core.resources.code_issues_read_only_github
import one.zerosixteen.stackconnect.core.resources.code_issues_read_only_gitlab
import one.zerosixteen.stackconnect.core.resources.code_issues_title
import one.zerosixteen.stackconnect.core.resources.code_issues_title_azure
import one.zerosixteen.stackconnect.core.resources.code_menu_runs_actions
import one.zerosixteen.stackconnect.core.resources.code_merge_read_only_azure
import one.zerosixteen.stackconnect.core.resources.code_merge_read_only_github
import one.zerosixteen.stackconnect.core.resources.code_merge_read_only_gitlab
import one.zerosixteen.stackconnect.core.resources.code_new_tag_read_only_azure
import one.zerosixteen.stackconnect.core.resources.code_new_tag_read_only_github
import one.zerosixteen.stackconnect.core.resources.code_new_tag_read_only_gitlab
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_read_only_azure
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_read_only_github
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_read_only_gitlab
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_visibility_internal
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_visibility_private
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_visibility_public
import one.zerosixteen.stackconnect.core.resources.code_review_read_only_azure
import one.zerosixteen.stackconnect.core.resources.code_review_read_only_github
import one.zerosixteen.stackconnect.core.resources.code_review_read_only_gitlab
import one.zerosixteen.stackconnect.core.resources.code_runs_title_pipelines
import one.zerosixteen.stackconnect.core.resources.code_write_read_only_azure
import one.zerosixteen.stackconnect.core.resources.code_write_read_only_github
import one.zerosixteen.stackconnect.core.resources.code_write_read_only_gitlab
import one.zerosixteen.stackconnect.core.resources.merge_requests
import one.zerosixteen.stackconnect.core.resources.pull_requests
import one.zerosixteen.stackconnect.core.resources.your_github_account_cant_review_this
import one.zerosixteen.stackconnect.core.resources.your_gitlab_account_cant_approve_this
import org.jetbrains.compose.resources.StringResource

// What each host calls the same thing.

internal val CodeHostKind.pullRequestsTitle: StringResource
    get() = if (this == CodeHostKind.GITLAB) Res.string.merge_requests else Res.string.pull_requests

internal val CodeHostKind.issuesTitle: StringResource
    get() = if (this == CodeHostKind.AZURE_DEV_OPS) Res.string.code_issues_title_azure else Res.string.code_issues_title

/** GitHub names them after its product. */
internal val CodeHostKind.runsTitle: StringResource
    get() = if (this == CodeHostKind.GITHUB) Res.string.code_menu_runs_actions else Res.string.code_runs_title_pipelines

/** Azure DevOps runs the failed stages again, the others the failed jobs. */
internal val CodeHostKind.restartsStages: Boolean get() = this == CodeHostKind.AZURE_DEV_OPS

internal val CodeRepositoryVisibility.label: StringResource
    get() = when (this) {
        CodeRepositoryVisibility.PUBLIC -> Res.string.code_repo_settings_visibility_public
        CodeRepositoryVisibility.PRIVATE -> Res.string.code_repo_settings_visibility_private
        CodeRepositoryVisibility.INTERNAL -> Res.string.code_repo_settings_visibility_internal
    }

/** What the token lacks, and the permission as the host writes it. */
internal fun MissingPermission.explanation(): Pair<StringResource, String> = when (write) {
    CodeHostWrite.TAGS_AND_RELEASES -> when (host) {
        CodeHostKind.GITLAB -> Res.string.code_new_tag_read_only_gitlab to API
        CodeHostKind.AZURE_DEV_OPS -> Res.string.code_new_tag_read_only_azure to AZURE_READ_WRITE
        else -> Res.string.code_new_tag_read_only_github to "Contents: Read and write"
    }

    CodeHostWrite.PIPELINES -> when (host) {
        CodeHostKind.GITLAB -> Res.string.code_write_read_only_gitlab to API
        CodeHostKind.AZURE_DEV_OPS -> Res.string.code_write_read_only_azure to "Build: Read & execute"
        else -> Res.string.code_write_read_only_github to "Actions: Read and write"
    }

    CodeHostWrite.REVIEWS -> when (host) {
        CodeHostKind.GITLAB -> Res.string.code_review_read_only_gitlab to API
        CodeHostKind.AZURE_DEV_OPS -> Res.string.code_review_read_only_azure to AZURE_READ_WRITE
        else -> Res.string.code_review_read_only_github to "Pull requests: Read and write"
    }

    CodeHostWrite.MERGE -> when (host) {
        CodeHostKind.GITLAB -> Res.string.code_merge_read_only_gitlab to API
        CodeHostKind.AZURE_DEV_OPS -> Res.string.code_merge_read_only_azure to AZURE_READ_WRITE
        else -> Res.string.code_merge_read_only_github to "Pull requests, Contents: Read and write"
    }

    CodeHostWrite.ISSUES -> when (host) {
        CodeHostKind.GITLAB -> Res.string.code_issues_read_only_gitlab to API
        CodeHostKind.AZURE_DEV_OPS -> Res.string.code_issues_read_only_azure to "Work Items: Read & write"
        else -> Res.string.code_issues_read_only_github to "Issues: Read and write"
    }

    CodeHostWrite.DEPLOYMENTS -> when (host) {
        CodeHostKind.GITLAB -> Res.string.your_gitlab_account_cant_approve_this to API
        else -> Res.string.your_github_account_cant_review_this to "Deployments: Read and write"
    }

    CodeHostWrite.SETTINGS -> when (host) {
        CodeHostKind.GITLAB -> Res.string.code_repo_settings_read_only_gitlab to API
        CodeHostKind.AZURE_DEV_OPS -> Res.string.code_repo_settings_read_only_azure to "Code: $AZURE_CODE"
        else -> Res.string.code_repo_settings_read_only_github to "Administration: Read and write"
    }

    CodeHostWrite.INBOX -> when (host) {
        CodeHostKind.GITLAB -> Res.string.code_feed_read_only_gitlab to API
        else -> Res.string.code_feed_read_only_github to "notifications"
    }

    else -> when (host) {
        CodeHostKind.GITLAB -> Res.string.code_actions_read_only_gitlab to API
        CodeHostKind.AZURE_DEV_OPS -> Res.string.code_actions_read_only_azure to "Code: $AZURE_CODE"
        else -> Res.string.code_actions_read_only_github to "Starring, Watching, Administration: Read and write"
    }
}

private const val API = "api"
private const val AZURE_READ_WRITE = "Code: Read & write"
private const val AZURE_CODE = "Read, write & manage"

/** The page of the repository that lists something. */
internal fun CodeRepository.page(gitHub: String, gitLab: String, azure: String?): String? {
    val page = webUrl?.trimEnd('/') ?: return null
    return when (host) {
        CodeHostKind.GITHUB -> "$page/$gitHub"
        CodeHostKind.GITLAB -> "$page/-/$gitLab"
        CodeHostKind.AZURE_DEV_OPS -> azure?.let { "$page/$it" }
        CodeHostKind.UNKNOWN -> null
    }
}
