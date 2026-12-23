package one.zerosixteen.stackconnect.core.networkaudit

import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.accessibility
import one.zerosixteen.stackconnect.core.resources.account
import one.zerosixteen.stackconnect.core.resources.account_check_credentials
import one.zerosixteen.stackconnect.core.resources.account_load_apps
import one.zerosixteen.stackconnect.core.resources.activity
import one.zerosixteen.stackconnect.core.resources.analytics_reports
import one.zerosixteen.stackconnect.core.resources.app_details
import one.zerosixteen.stackconnect.core.resources.app_icons
import one.zerosixteen.stackconnect.core.resources.app_information
import one.zerosixteen.stackconnect.core.resources.app_store_server_notifications_read_urls
import one.zerosixteen.stackconnect.core.resources.app_store_server_notifications_set_urls
import one.zerosixteen.stackconnect.core.resources.app_store_versions
import one.zerosixteen.stackconnect.core.resources.apple_id_session_developer_portal_team
import one.zerosixteen.stackconnect.core.resources.apple_id_session_switch_team
import one.zerosixteen.stackconnect.core.resources.apple_id_sign_in
import one.zerosixteen.stackconnect.core.resources.apple_id_sign_in_text_the_code
import one.zerosixteen.stackconnect.core.resources.apple_id_sign_in_verify_the_code
import one.zerosixteen.stackconnect.core.resources.ask_apple_to_text_the_two_factor_code
import one.zerosixteen.stackconnect.core.resources.builds_6a3f
import one.zerosixteen.stackconnect.core.resources.certificates
import one.zerosixteen.stackconnect.core.resources.check_that_the_accounts_credentials_work
import one.zerosixteen.stackconnect.core.resources.code_issues_title
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_menu
import one.zerosixteen.stackconnect.core.resources.code_runs_title_pipelines
import one.zerosixteen.stackconnect.core.resources.deployments
import one.zerosixteen.stackconnect.core.resources.devices
import one.zerosixteen.stackconnect.core.resources.exchange_the_service_account_key_for_a
import one.zerosixteen.stackconnect.core.resources.files
import one.zerosixteen.stackconnect.core.resources.google_play_releases
import one.zerosixteen.stackconnect.core.resources.google_play_users
import one.zerosixteen.stackconnect.core.resources.google_service_account_token
import one.zerosixteen.stackconnect.core.resources.history
import one.zerosixteen.stackconnect.core.resources.identifiers
import one.zerosixteen.stackconnect.core.resources.load_the_accounts_app_list
import one.zerosixteen.stackconnect.core.resources.profiles
import one.zerosixteen.stackconnect.core.resources.pull_requests
import one.zerosixteen.stackconnect.core.resources.ratings_and_reviews
import one.zerosixteen.stackconnect.core.resources.releases_1a6f
import one.zerosixteen.stackconnect.core.resources.repositories_1e32
import one.zerosixteen.stackconnect.core.resources.send_the_two_factor_code_to_finish
import one.zerosixteen.stackconnect.core.resources.sign_in_with_the_apple_id_secure
import one.zerosixteen.stackconnect.core.resources.store_listings
import one.zerosixteen.stackconnect.core.resources.switch_the_apple_id_session_to_the
import one.zerosixteen.stackconnect.core.resources.sync_apps
import one.zerosixteen.stackconnect.core.resources.testflight
import one.zerosixteen.stackconnect.core.resources.text_ce12
import one.zerosixteen.stackconnect.core.resources.unlisted_core_call
import one.zerosixteen.stackconnect.core.resources.users_and_access
import org.jetbrains.compose.resources.StringResource

/** Readable names for the operations the Rust core reports (`reviews.fetch_customer_reviews`). */
object AuditOperationCatalog {
    private val titles: Map<String, StringResource> = mapOf(
        "provider.validate" to Res.string.account_check_credentials,
        "provider.fetch_apps" to Res.string.account_load_apps,
        "sync.sync_apps" to Res.string.sync_apps,
        "apple_id.start" to Res.string.apple_id_sign_in,
        "apple_id.request_sms" to Res.string.apple_id_sign_in_text_the_code,
        "apple_id.submit_code" to Res.string.apple_id_sign_in_verify_the_code,
        "google.oauth.token" to Res.string.google_service_account_token,
        "apple_session.select_team" to Res.string.apple_id_session_switch_team,
        "apple_session.portal_team" to Res.string.apple_id_session_developer_portal_team,
        "webhooks.fetch_server_notification_urls" to Res.string.app_store_server_notifications_read_urls,
        "webhooks.update_server_notification_urls" to Res.string.app_store_server_notifications_set_urls,
        "unknown" to Res.string.unlisted_core_call,
    )

    private val purposes: Map<String, StringResource> = mapOf(
        "provider.validate" to Res.string.check_that_the_accounts_credentials_work,
        "provider.fetch_apps" to Res.string.load_the_accounts_app_list,
        "sync.sync_apps" to Res.string.load_the_accounts_app_list,
        "apple_id.start" to Res.string.sign_in_with_the_apple_id_secure,
        "apple_id.request_sms" to Res.string.ask_apple_to_text_the_two_factor_code,
        "apple_id.submit_code" to Res.string.send_the_two_factor_code_to_finish,
        "google.oauth.token" to Res.string.exchange_the_service_account_key_for_a,
        "apple_session.select_team" to Res.string.switch_the_apple_id_session_to_the,
        "apple_session.portal_team" to Res.string.switch_the_apple_id_session_to_the,
    )

    private val areas: Map<String, StringResource> = mapOf(
        "accessibility_declarations" to Res.string.accessibility,
        "analytics" to Res.string.analytics_reports,
        "app_details" to Res.string.app_details,
        "app_icons" to Res.string.app_icons,
        "app_metadata" to Res.string.app_information,
        "app_store_versions" to Res.string.app_store_versions,
        "beta_app_localizations" to Res.string.testflight,
        "beta_app_review_detail" to Res.string.testflight,
        "beta_build_localizations" to Res.string.testflight,
        "beta_feedback" to Res.string.testflight,
        "beta_groups" to Res.string.testflight,
        "builds" to Res.string.builds_6a3f,
        "bundle_ids" to Res.string.identifiers,
        "certificates" to Res.string.certificates,
        "code_contents" to Res.string.files,
        "code_deployments" to Res.string.deployments,
        "code_feed" to Res.string.activity,
        "code_history" to Res.string.history,
        "code_host" to Res.string.account,
        "code_issues" to Res.string.code_issues_title,
        "code_pipelines" to Res.string.code_runs_title_pipelines,
        "code_pull_requests" to Res.string.pull_requests,
        "code_releases" to Res.string.releases_1a6f,
        "code_repositories" to Res.string.repositories_1e32,
        "code_settings" to Res.string.code_repo_settings_menu,
        "devices" to Res.string.devices,
        "play_users" to Res.string.google_play_users,
        "profiles" to Res.string.profiles,
        "reviews" to Res.string.ratings_and_reviews,
        "store_listings" to Res.string.store_listings,
        "tracks" to Res.string.google_play_releases,
        "users" to Res.string.users_and_access,
    )

    /** The core reports the traffic of every code host as "other": only the operation tells. */
    fun isCodeHost(operation: String): Boolean = operation.startsWith(CODE_HOST_PREFIX)

    /** [codeHost] goes first, as the operations of all code hosts have the same names. */
    fun title(operation: String, codeHost: String? = null): UiText {
        val title = title(operation)
        return if (codeHost == null) title else UiText.of(Res.string.text_ce12, UiText.Plain(codeHost), title)
    }

    private fun title(operation: String): UiText {
        titles[operation]?.let { return UiText.of(it) }
        val area = operation.substringBefore('.')
        if (area == operation) return UiText.Plain(readable(operation))
        val areaTitle = areas[area]?.let { UiText.of(it) } ?: UiText.Plain(readable(area.removePrefix(CODE_HOST_PREFIX)).capitalizedWords())
        return UiText.of(Res.string.text_ce12, areaTitle, UiText.Plain(readable(operation.substringAfter('.'))))
    }

    fun purpose(operation: String): UiText? = purposes[operation]?.let { UiText.of(it) }

    private const val CODE_HOST_PREFIX = "code_"

    private fun readable(name: String) = name.replace('_', ' ').replace(".", " · ")

    private fun String.capitalizedWords() = split(' ').joinToString(" ") { it.replaceFirstChar(Char::titlecase) }
}
