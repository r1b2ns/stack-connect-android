package one.zerosixteen.stackconnect.core.push.approval

import kotlinx.serialization.Serializable
import one.zerosixteen.stackconnect.core.analytics.AnalyticsValue
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.providers.codehosts.displayName
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.download_stackconnect
import one.zerosixteen.stackconnect.core.resources.environment_28b3
import one.zerosixteen.stackconnect.core.resources.group
import one.zerosixteen.stackconnect.core.resources.hi_could_you_grant_me_a_permission_in
import one.zerosixteen.stackconnect.core.resources.organization_8b37
import one.zerosixteen.stackconnect.core.resources.owner
import one.zerosixteen.stackconnect.core.resources.permission_request
import one.zerosixteen.stackconnect.core.resources.pipelines_environments_the_environment
import one.zerosixteen.stackconnect.core.resources.pipelines_the_pipeline_more_actions
import one.zerosixteen.stackconnect.core.resources.project_ca0d
import one.zerosixteen.stackconnect.core.resources.project_settings_repositories_the
import one.zerosixteen.stackconnect.core.resources.project_settings_service_hooks_security
import one.zerosixteen.stackconnect.core.resources.repository_5429
import one.zerosixteen.stackconnect.core.resources.resolve
import one.zerosixteen.stackconnect.core.resources.thanks
import one.zerosixteen.stackconnect.core.resources.the_admin_role_on_this_repository_so_i
import one.zerosixteen.stackconnect.core.resources.the_contribute_and_contribute_to_pull
import one.zerosixteen.stackconnect.core.resources.the_contribute_to_pull_requests
import one.zerosixteen.stackconnect.core.resources.the_developer_or_maintainer_role_in_this
import one.zerosixteen.stackconnect.core.resources.the_developer_role_in_this_project_so_i
import one.zerosixteen.stackconnect.core.resources.the_developer_role_in_this_project_so_i_5965
import one.zerosixteen.stackconnect.core.resources.the_maintainer_role_in_this_project_so_i
import one.zerosixteen.stackconnect.core.resources.the_projects_manage_members
import one.zerosixteen.stackconnect.core.resources.the_projects_manage_members_and_settings
import one.zerosixteen.stackconnect.core.resources.the_projects_settings_ci_cd_protected
import one.zerosixteen.stackconnect.core.resources.the_queue_builds_and_stop_builds
import one.zerosixteen.stackconnect.core.resources.the_repositorys_settings_collaborators
import one.zerosixteen.stackconnect.core.resources.the_repositorys_settings_collaborators_2861
import one.zerosixteen.stackconnect.core.resources.the_repositorys_settings_environments
import one.zerosixteen.stackconnect.core.resources.the_view_subscriptions_edit
import one.zerosixteen.stackconnect.core.resources.the_write_role_on_this_repository_and_to
import one.zerosixteen.stackconnect.core.resources.the_write_role_on_this_repository_so_i
import one.zerosixteen.stackconnect.core.resources.the_write_role_on_this_repository_so_i_04a9
import one.zerosixteen.stackconnect.core.resources.to_be_a_required_reviewer_of_this
import one.zerosixteen.stackconnect.core.resources.to_be_an_approver_in_the_approval_rules
import one.zerosixteen.stackconnect.core.resources.to_be_an_approver_in_the_approvals_of
import one.zerosixteen.stackconnect.core.resources.what_i_need
import one.zerosixteen.stackconnect.core.resources.where_to_set_it
import one.zerosixteen.stackconnect.core.resources.why_to_follow_ci_runs_and_get_alerts_on
import org.jetbrains.compose.resources.StringResource

/** What the user sends to who can give a permission of a code host. It names the repository, never an account or a token. */
@Serializable
data class PermissionMessage(
    val permission: Permission,
    val repositoryId: String,
    val environment: String? = null,
) {
    /** @param raw how the analytics calls it */
    enum class Permission(val raw: String) {
        MANAGE_WEBHOOKS("manage_webhooks"),
        APPROVE_DEPLOYMENTS("approve_deployments"),
        RUN_PIPELINES("run_pipelines"),
        REVIEW_PULL_REQUESTS("review_pull_requests"),
        MERGE_PULL_REQUESTS("merge_pull_requests"),
    }

    private val host: CodeHostKind get() = CodeHostKind.fromRaw(repositoryId.substringBefore(':'))
    private val path: String get() = repositoryId.substringAfter(':')
    private val parts: List<String> get() = path.split('/').filter { it.isNotEmpty() }

    /** What the analytics learns when it is sent: the host and the permission, and nothing of the repository. */
    val details: Map<String, AnalyticsValue>
        get() = mapOf(AnalyticsParameterKey.KIND to host.raw.analytics, AnalyticsParameterKey.PERMISSION to permission.raw.analytics)

    val subject: UiText get() = UiText.of(Res.string.permission_request, path)

    /** @param storeLink where the app is had; left out when empty */
    suspend fun text(storeLink: String): String {
        val request = listOf(
            UiText.of(Res.string.what_i_need, UiText.of(need())).resolve(),
            UiText.of(Res.string.where_to_set_it, UiText.of(place())).resolve(),
        )
        val sections = listOf(
            UiText.of(Res.string.hi_could_you_grant_me_a_permission_in, host.displayName).resolve(),
            context().map { it.resolve() }.joinToString("\n"),
            request.joinToString("\n"),
            UiText.of(Res.string.why_to_follow_ci_runs_and_get_alerts_on).resolve(),
            if (storeLink.isEmpty()) "" else UiText.of(Res.string.download_stackconnect, storeLink).resolve(),
            UiText.of(Res.string.thanks).resolve(),
        )
        return sections.filter { it.isNotEmpty() }.joinToString("\n\n")
    }

    private fun context(): List<UiText> = buildList {
        val isAzure = host == CodeHostKind.AZURE_DEV_OPS
        val owner = if (isAzure) parts.first() else parts.dropLast(1).joinToString("/")
        val title = when (host) {
            CodeHostKind.GITLAB -> Res.string.group
            CodeHostKind.AZURE_DEV_OPS -> Res.string.organization_8b37
            CodeHostKind.GITHUB, CodeHostKind.UNKNOWN -> Res.string.owner
        }
        if (owner.isNotEmpty() && parts.size > 1) add(UiText.of(title, owner))
        if (isAzure && parts.size > 2) add(UiText.of(Res.string.project_ca0d, parts[1]))
        add(UiText.of(Res.string.repository_5429, parts.lastOrNull() ?: path))
        environment?.takeIf { it.isNotBlank() }?.let { add(UiText.of(Res.string.environment_28b3, it)) }
    }

    private fun need(): StringResource = when (host) {
        CodeHostKind.GITLAB -> when (permission) {
            Permission.MANAGE_WEBHOOKS -> Res.string.the_maintainer_role_in_this_project_so_i
            Permission.APPROVE_DEPLOYMENTS -> Res.string.to_be_an_approver_in_the_approval_rules
            Permission.RUN_PIPELINES -> Res.string.the_developer_role_in_this_project_so_i_5965
            Permission.REVIEW_PULL_REQUESTS -> Res.string.the_developer_role_in_this_project_so_i
            Permission.MERGE_PULL_REQUESTS -> Res.string.the_developer_or_maintainer_role_in_this
        }

        CodeHostKind.AZURE_DEV_OPS -> when (permission) {
            Permission.MANAGE_WEBHOOKS -> Res.string.the_view_subscriptions_edit
            Permission.APPROVE_DEPLOYMENTS -> Res.string.to_be_an_approver_in_the_approvals_of
            Permission.RUN_PIPELINES -> Res.string.the_queue_builds_and_stop_builds
            Permission.REVIEW_PULL_REQUESTS -> Res.string.the_contribute_to_pull_requests
            Permission.MERGE_PULL_REQUESTS -> Res.string.the_contribute_and_contribute_to_pull
        }

        CodeHostKind.GITHUB, CodeHostKind.UNKNOWN -> when (permission) {
            Permission.MANAGE_WEBHOOKS -> Res.string.the_admin_role_on_this_repository_so_i
            Permission.APPROVE_DEPLOYMENTS -> Res.string.to_be_a_required_reviewer_of_this
            Permission.RUN_PIPELINES -> Res.string.the_write_role_on_this_repository_so_i_04a9
            Permission.REVIEW_PULL_REQUESTS -> Res.string.the_write_role_on_this_repository_so_i
            Permission.MERGE_PULL_REQUESTS -> Res.string.the_write_role_on_this_repository_and_to
        }
    }

    private fun place(): StringResource = when (host) {
        CodeHostKind.GITLAB -> when (permission) {
            Permission.APPROVE_DEPLOYMENTS -> Res.string.the_projects_settings_ci_cd_protected
            Permission.MERGE_PULL_REQUESTS -> Res.string.the_projects_manage_members_and_settings
            else -> Res.string.the_projects_manage_members
        }

        CodeHostKind.AZURE_DEV_OPS -> when (permission) {
            Permission.MANAGE_WEBHOOKS -> Res.string.project_settings_service_hooks_security
            Permission.APPROVE_DEPLOYMENTS -> Res.string.pipelines_environments_the_environment
            Permission.RUN_PIPELINES -> Res.string.pipelines_the_pipeline_more_actions
            else -> Res.string.project_settings_repositories_the
        }

        CodeHostKind.GITHUB, CodeHostKind.UNKNOWN -> when (permission) {
            Permission.APPROVE_DEPLOYMENTS -> Res.string.the_repositorys_settings_environments
            Permission.MERGE_PULL_REQUESTS -> Res.string.the_repositorys_settings_collaborators
            else -> Res.string.the_repositorys_settings_collaborators_2861
        }
    }
}
