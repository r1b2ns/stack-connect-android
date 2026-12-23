package one.zerosixteen.stackconnect.core.push.approval

import kotlinx.serialization.Serializable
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
import one.zerosixteen.stackconnect.core.resources.project_ca0d
import one.zerosixteen.stackconnect.core.resources.project_settings_service_hooks_security
import one.zerosixteen.stackconnect.core.resources.repository_5429
import one.zerosixteen.stackconnect.core.resources.resolve
import one.zerosixteen.stackconnect.core.resources.thanks
import one.zerosixteen.stackconnect.core.resources.the_admin_role_on_this_repository_so_i
import one.zerosixteen.stackconnect.core.resources.the_maintainer_role_in_this_project_so_i
import one.zerosixteen.stackconnect.core.resources.the_projects_manage_members
import one.zerosixteen.stackconnect.core.resources.the_projects_settings_ci_cd_protected
import one.zerosixteen.stackconnect.core.resources.the_repositorys_settings_collaborators_2861
import one.zerosixteen.stackconnect.core.resources.the_repositorys_settings_environments
import one.zerosixteen.stackconnect.core.resources.the_view_subscriptions_edit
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
    enum class Permission { MANAGE_WEBHOOKS, APPROVE_DEPLOYMENTS }

    private val host: CodeHostKind get() = CodeHostKind.fromRaw(repositoryId.substringBefore(':'))
    private val path: String get() = repositoryId.substringAfter(':')
    private val parts: List<String> get() = path.split('/').filter { it.isNotEmpty() }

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

    private fun need(): StringResource {
        val isWebhook = permission == Permission.MANAGE_WEBHOOKS
        return when (host) {
            CodeHostKind.GITLAB -> {
                if (isWebhook) Res.string.the_maintainer_role_in_this_project_so_i else Res.string.to_be_an_approver_in_the_approval_rules
            }

            CodeHostKind.AZURE_DEV_OPS -> {
                if (isWebhook) Res.string.the_view_subscriptions_edit else Res.string.to_be_an_approver_in_the_approvals_of
            }

            CodeHostKind.GITHUB, CodeHostKind.UNKNOWN -> {
                if (isWebhook) Res.string.the_admin_role_on_this_repository_so_i else Res.string.to_be_a_required_reviewer_of_this
            }
        }
    }

    private fun place(): StringResource {
        val isWebhook = permission == Permission.MANAGE_WEBHOOKS
        return when (host) {
            CodeHostKind.GITLAB -> {
                if (isWebhook) Res.string.the_projects_manage_members else Res.string.the_projects_settings_ci_cd_protected
            }

            CodeHostKind.AZURE_DEV_OPS -> {
                if (isWebhook) Res.string.project_settings_service_hooks_security else Res.string.pipelines_environments_the_environment
            }

            CodeHostKind.GITHUB, CodeHostKind.UNKNOWN -> {
                if (isWebhook) Res.string.the_repositorys_settings_collaborators_2861 else Res.string.the_repositorys_settings_environments
            }
        }
    }
}
