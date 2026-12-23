package one.zerosixteen.stackconnect.feature.push.common

import one.zerosixteen.stackconnect.core.analytics.AnalyticsValue
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.push.approval.PermissionMessage
import one.zerosixteen.stackconnect.core.push.hooks.PushFailure
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.app_store_connect_api_key_request
import one.zerosixteen.stackconnect.core.resources.apps_104c
import one.zerosixteen.stackconnect.core.resources.click_enable
import one.zerosixteen.stackconnect.core.resources.click_generate_api_key_or_the_button
import one.zerosixteen.stackconnect.core.resources.click_generate_then_download_api_key_to
import one.zerosixteen.stackconnect.core.resources.click_grant_access
import one.zerosixteen.stackconnect.core.resources.click_manage_policy_choose_override
import one.zerosixteen.stackconnect.core.resources.click_save
import one.zerosixteen.stackconnect.core.resources.click_save_changes
import one.zerosixteen.stackconnect.core.resources.click_send_test_notification
import one.zerosixteen.stackconnect.core.resources.click_set_policy
import one.zerosixteen.stackconnect.core.resources.download_stackconnect
import one.zerosixteen.stackconnect.core.resources.go_to_monetize_with_play_monetization
import one.zerosixteen.stackconnect.core.resources.google_cloud_access_request
import one.zerosixteen.stackconnect.core.resources.google_cloud_organization_policy_request
import one.zerosixteen.stackconnect.core.resources.google_play_console_setup_request
import one.zerosixteen.stackconnect.core.resources.hi_could_you_allow_google_play_in_our
import one.zerosixteen.stackconnect.core.resources.hi_could_you_create_an_app_store_connect
import one.zerosixteen.stackconnect.core.resources.hi_could_you_create_an_app_store_connect_137a
import one.zerosixteen.stackconnect.core.resources.hi_could_you_finish_a_setting_in_google
import one.zerosixteen.stackconnect.core.resources.hi_could_you_give_a_service_account_the
import one.zerosixteen.stackconnect.core.resources.hi_could_you_turn_on_the_cloud_pub_sub
import one.zerosixteen.stackconnect.core.resources.ill_reconnect_the_account_in
import one.zerosixteen.stackconnect.core.resources.in_app_store_connect_go_to_users_and
import one.zerosixteen.stackconnect.core.resources.in_new_principals_enter
import one.zerosixteen.stackconnect.core.resources.in_new_principals_enter_the_service
import one.zerosixteen.stackconnect.core.resources.in_select_a_role_choose_pub_sub_admin
import one.zerosixteen.stackconnect.core.resources.in_topic_name_paste
import one.zerosixteen.stackconnect.core.resources.it_can_take_a_few_minutes_to_apply
import one.zerosixteen.stackconnect.core.resources.let_me_know_when_its_done
import one.zerosixteen.stackconnect.core.resources.let_me_know_when_its_done_and_ill_try
import one.zerosixteen.stackconnect.core.resources.name_it_for_example_stackconnect_and
import one.zerosixteen.stackconnect.core.resources.once_it_works_you_can_restore_the_policy
import one.zerosixteen.stackconnect.core.resources.open_google_play_console_and_select_the
import one.zerosixteen.stackconnect.core.resources.open_iam_for_the_project
import one.zerosixteen.stackconnect.core.resources.open_the_cloud_pub_sub_api_in_apis
import one.zerosixteen.stackconnect.core.resources.open_the_policy_for_the_project
import one.zerosixteen.stackconnect.core.resources.policy_domain_restricted_sharing
import one.zerosixteen.stackconnect.core.resources.principal_to_allow
import one.zerosixteen.stackconnect.core.resources.project_ca0d
import one.zerosixteen.stackconnect.core.resources.repeat_these_steps_for_each_app_above
import one.zerosixteen.stackconnect.core.resources.resolve
import one.zerosixteen.stackconnect.core.resources.send_me_the_issuer_id_shown_above_the
import one.zerosixteen.stackconnect.core.resources.service_account_34d3
import one.zerosixteen.stackconnect.core.resources.thanks
import one.zerosixteen.stackconnect.core.resources.topic_name
import one.zerosixteen.stackconnect.core.resources.turn_on_notifications_for_one_time
import one.zerosixteen.stackconnect.core.resources.turn_on_real_time_developer
import org.jetbrains.compose.resources.StringResource

/**
 * A message for who can give a permission or finish a step. It never names an account, a key or the push service.
 *
 * @param details what the analytics learns when it is sent: the provider and the step
 */
class AdminRequest(val subject: UiText, val details: Map<String, AnalyticsValue>, private val content: suspend () -> String) {
    suspend fun text(): String = content()
}

/** @param storeLink where the app is had */
class AdminRequests(private val storeLink: String) {
    fun ofRepository(repositoryId: String): AdminRequest {
        val message = PermissionMessage(PermissionMessage.Permission.MANAGE_WEBHOOKS, repositoryId)
        return AdminRequest(message.subject, message.details) { message.text(storeLink) }
    }

    /** @param isRevenue the key cannot change the address of the server notifications; otherwise it cannot manage webhooks */
    fun ofAppStoreKey(isRevenue: Boolean): AdminRequest = steps(
        if (isRevenue) Step.APP_STORE_REVENUE_KEY else Step.APP_STORE_WEBHOOKS_KEY,
        subject = UiText.of(Res.string.app_store_connect_api_key_request),
        greeting = if (isRevenue) {
            Res.string.hi_could_you_create_an_app_store_connect
        } else {
            Res.string.hi_could_you_create_an_app_store_connect_137a
        },
        steps = listOf(
            UiText.of(Res.string.in_app_store_connect_go_to_users_and, KEYS_PAGE),
            UiText.of(Res.string.click_generate_api_key_or_the_button),
            UiText.of(Res.string.name_it_for_example_stackconnect_and),
            UiText.of(Res.string.click_generate_then_download_api_key_to),
            UiText.of(Res.string.send_me_the_issuer_id_shown_above_the),
        ),
        closing = listOf(Res.string.ill_reconnect_the_account_in, Res.string.thanks),
    )

    /** `null` for a failure nobody else can solve. */
    fun ofGoogleCloud(failure: PushFailure): AdminRequest? {
        val projectId = failure.projectId ?: return null
        return when (failure.kind) {
            PushFailure.Kind.PUB_SUB_ROLE -> role(projectId, failure.serviceAccount)
            PushFailure.Kind.PUB_SUB_API -> api(projectId)
            PushFailure.Kind.PUB_SUB_POLICY -> policy(projectId)
            else -> null
        }
    }

    private fun role(projectId: String, serviceAccount: String?) = steps(
        Step.PUB_SUB_ROLE,
        subject = UiText.of(Res.string.google_cloud_access_request, projectId),
        greeting = Res.string.hi_could_you_give_a_service_account_the,
        values = listOfNotNull(
            UiText.of(Res.string.project_ca0d, projectId),
            serviceAccount?.let { UiText.of(Res.string.service_account_34d3, it) },
        ),
        steps = listOf(
            UiText.of(Res.string.open_iam_for_the_project, "$CLOUD/iam-admin/iam?project=$projectId"),
            UiText.of(Res.string.click_grant_access),
            serviceAccount?.let { UiText.of(Res.string.in_new_principals_enter, it) }
                ?: UiText.of(Res.string.in_new_principals_enter_the_service),
            UiText.of(Res.string.in_select_a_role_choose_pub_sub_admin),
            UiText.of(Res.string.click_save),
        ),
        closing = listOf(Res.string.let_me_know_when_its_done_and_ill_try, Res.string.thanks),
    )

    private fun api(projectId: String) = steps(
        Step.PUB_SUB_API,
        subject = UiText.of(Res.string.google_cloud_access_request, projectId),
        greeting = Res.string.hi_could_you_turn_on_the_cloud_pub_sub,
        values = listOf(UiText.of(Res.string.project_ca0d, projectId)),
        steps = listOf(
            UiText.of(
                Res.string.open_the_cloud_pub_sub_api_in_apis,
                "$CLOUD/apis/library/pubsub.googleapis.com?project=$projectId",
            ),
            UiText.of(Res.string.click_enable),
        ),
        closing = listOf(
            Res.string.it_can_take_a_few_minutes_to_apply,
            Res.string.let_me_know_when_its_done_and_ill_try,
            Res.string.thanks,
        ),
    )

    private fun policy(projectId: String) = steps(
        Step.PUB_SUB_POLICY,
        subject = UiText.of(Res.string.google_cloud_organization_policy_request, projectId),
        greeting = Res.string.hi_could_you_allow_google_play_in_our,
        values = listOf(
            UiText.of(Res.string.project_ca0d, projectId),
            UiText.of(Res.string.principal_to_allow, PUBLISHER),
            UiText.of(Res.string.policy_domain_restricted_sharing, "constraints/iam.allowedPolicyMemberDomains"),
        ),
        steps = listOf(
            UiText.of(
                Res.string.open_the_policy_for_the_project,
                "$CLOUD/iam-admin/orgpolicies/iam-allowedPolicyMemberDomains?project=$projectId",
            ),
            UiText.of(Res.string.click_manage_policy_choose_override),
            UiText.of(Res.string.click_set_policy),
        ),
        closing = listOf(
            Res.string.once_it_works_you_can_restore_the_policy,
            Res.string.let_me_know_when_its_done_and_ill_try,
            Res.string.thanks,
        ),
    )

    fun ofPlayConsole(topic: String, apps: List<String>): AdminRequest = steps(
        Step.PLAY_CONSOLE,
        subject = UiText.of(Res.string.google_play_console_setup_request),
        greeting = Res.string.hi_could_you_finish_a_setting_in_google,
        values = listOfNotNull(
            UiText.of(Res.string.topic_name, topic),
            apps.takeIf { it.isNotEmpty() }?.let { UiText.of(Res.string.apps_104c, it.joinToString(", ")) },
        ),
        steps = listOf(
            UiText.of(Res.string.open_google_play_console_and_select_the, PLAY_CONSOLE),
            UiText.of(Res.string.go_to_monetize_with_play_monetization),
            UiText.of(Res.string.turn_on_real_time_developer),
            UiText.of(Res.string.in_topic_name_paste, topic),
            UiText.of(Res.string.turn_on_notifications_for_one_time),
            UiText.of(Res.string.click_save_changes),
            UiText.of(Res.string.click_send_test_notification),
        ),
        closing = listOfNotNull(
            Res.string.repeat_these_steps_for_each_app_above.takeIf { apps.size > 1 },
            Res.string.let_me_know_when_its_done,
            Res.string.thanks,
        ),
    )

    private fun steps(
        about: Step,
        subject: UiText,
        greeting: StringResource,
        steps: List<UiText>,
        closing: List<StringResource>,
        values: List<UiText> = emptyList(),
    ) = AdminRequest(subject, about.details) {
        listOf(
            UiText.of(greeting).resolve(),
            values.map { it.resolve() }.joinToString("\n"),
            steps.mapIndexed { index, step -> "${index + 1}. ${step.resolve()}" }.joinToString("\n"),
            closing.map { UiText.of(it).resolve() }.joinToString("\n"),
            UiText.of(Res.string.download_stackconnect, storeLink).resolve(),
        ).filter { it.isNotEmpty() }.joinToString("\n\n")
    }

    /** @param raw how the analytics calls what is asked for */
    private enum class Step(provider: ProviderType, raw: String) {
        PUB_SUB_ROLE(ProviderType.GOOGLE_PLAY, "pubsub_admin"),
        PUB_SUB_API(ProviderType.GOOGLE_PLAY, "enable_pubsub_api"),
        PUB_SUB_POLICY(ProviderType.GOOGLE_PLAY, "allow_google_play_publisher"),
        PLAY_CONSOLE(ProviderType.GOOGLE_PLAY, "play_console_notifications"),
        APP_STORE_WEBHOOKS_KEY(ProviderType.APPLE, "asc_webhooks_key"),
        APP_STORE_REVENUE_KEY(ProviderType.APPLE, "asc_server_notifications_key"),
        ;

        val details: Map<String, AnalyticsValue> =
            mapOf(AnalyticsParameterKey.KIND to provider.raw.analytics, AnalyticsParameterKey.PERMISSION to raw.analytics)
    }

    companion object {
        const val PLAY_CONSOLE = "https://play.google.com/console"
        private const val CLOUD = "https://console.cloud.google.com"
        private const val KEYS_PAGE = "https://appstoreconnect.apple.com/access/integrations/api"
        private const val PUBLISHER = "google-play-developer-notifications@system.gserviceaccount.com"
    }
}
