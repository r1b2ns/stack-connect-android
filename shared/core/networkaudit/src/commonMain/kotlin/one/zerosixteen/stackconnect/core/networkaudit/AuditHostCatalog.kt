package one.zerosixteen.stackconnect.core.networkaudit

import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.a_destination_outside_the_services_above
import one.zerosixteen.stackconnect.core.resources.a_google_service
import one.zerosixteen.stackconnect.core.resources.an_apple_service
import one.zerosixteen.stackconnect.core.resources.app_icons_and_images_served_by_google
import one.zerosixteen.stackconnect.core.resources.app_icons_and_screenshots_served_by
import one.zerosixteen.stackconnect.core.resources.app_store_connect_api_apps_versions
import one.zerosixteen.stackconnect.core.resources.apple_id_session_for_features_the_public
import one.zerosixteen.stackconnect.core.resources.azure_devops_api_your_repositories
import one.zerosixteen.stackconnect.core.resources.crashlytics_settings_and_crash_reports
import one.zerosixteen.stackconnect.core.resources.firebase_installation_id_used_by
import one.zerosixteen.stackconnect.core.resources.firebase_management_projects_and_apps_of
import one.zerosixteen.stackconnect.core.resources.firebase_sdk_diagnostics_delivery_of
import one.zerosixteen.stackconnect.core.resources.github_api_your_repositories_actions
import one.zerosixteen.stackconnect.core.resources.gitlab_api_your_projects_pipelines_and
import one.zerosixteen.stackconnect.core.resources.google_play_developer_api_apps_tracks
import one.zerosixteen.stackconnect.core.resources.google_sign_in_and_service_account_token
import one.zerosixteen.stackconnect.core.resources.public_app_store_lookup_ratings_summary
import one.zerosixteen.stackconnect.core.resources.remote_config_of_your_firebase_projects
import one.zerosixteen.stackconnect.core.resources.remote_configuration_turns_app_features
import one.zerosixteen.stackconnect.core.resources.stackconnect_analytics_screens_visited
import one.zerosixteen.stackconnect.core.resources.stackconnect_push_service_shows_your_ci
import org.jetbrains.compose.resources.StringResource

/** Who is behind a host and why the app talks to it. */
object AuditHostCatalog {
    data class Entry(val category: AuditCategory, val purpose: StringResource)

    val relay = Entry(AuditCategory.CODE, Res.string.stackconnect_push_service_shows_your_ci)

    private val gitHub = Entry(AuditCategory.CODE, Res.string.github_api_your_repositories_actions)
    private val gitLab = Entry(AuditCategory.CODE, Res.string.gitlab_api_your_projects_pipelines_and)
    private val azureDevOps = Entry(AuditCategory.CODE, Res.string.azure_devops_api_your_repositories)
    private val analytics = Entry(AuditCategory.TELEMETRY, Res.string.stackconnect_analytics_screens_visited)
    private val appRemoteConfig = Entry(AuditCategory.TELEMETRY, Res.string.remote_configuration_turns_app_features)
    private val appleSession = Entry(AuditCategory.APPLE, Res.string.apple_id_session_for_features_the_public)
    private val googleSignIn = Entry(AuditCategory.GOOGLE, Res.string.google_sign_in_and_service_account_token)
    private val firebaseLogging = Entry(AuditCategory.TELEMETRY, Res.string.firebase_sdk_diagnostics_delivery_of)
    private val crashlytics = Entry(AuditCategory.TELEMETRY, Res.string.crashlytics_settings_and_crash_reports)
    private val userRemoteConfig = Entry(AuditCategory.GOOGLE, Res.string.remote_config_of_your_firebase_projects)

    private val hosts: Map<String, Entry> = mapOf(
        "api.appstoreconnect.apple.com" to Entry(AuditCategory.APPLE, Res.string.app_store_connect_api_apps_versions),
        "appstoreconnect.apple.com" to appleSession,
        "idmsa.apple.com" to appleSession,
        "gsa.apple.com" to appleSession,
        "itunes.apple.com" to Entry(AuditCategory.APPLE, Res.string.public_app_store_lookup_ratings_summary),
        "androidpublisher.googleapis.com" to Entry(AuditCategory.GOOGLE, Res.string.google_play_developer_api_apps_tracks),
        "firebase.googleapis.com" to Entry(AuditCategory.GOOGLE, Res.string.firebase_management_projects_and_apps_of),
        "oauth2.googleapis.com" to googleSignIn,
        "accounts.google.com" to googleSignIn,
        "www.googleapis.com" to googleSignIn,
        "openidconnect.googleapis.com" to googleSignIn,
        "firebaselogging-pa.googleapis.com" to firebaseLogging,
        "firebaselogging.googleapis.com" to firebaseLogging,
        "firebase-settings.crashlytics.com" to crashlytics,
        "crashlyticsreports-pa.googleapis.com" to crashlytics,
        "reports.crashlytics.com" to crashlytics,
        "update.crashlytics.com" to crashlytics,
        "firebaseinstallations.googleapis.com" to Entry(AuditCategory.TELEMETRY, Res.string.firebase_installation_id_used_by),
        "firebaseremoteconfigrealtime.googleapis.com" to appRemoteConfig,
        "api.github.com" to gitHub,
        "uploads.github.com" to gitHub,
        "gitlab.com" to gitLab,
        "dev.azure.com" to azureDevOps,
    )

    // In this order: the first match wins.
    private val domains: List<Pair<String, Entry>> = listOf(
        ".visualstudio.com" to azureDevOps,
        ".app-measurement.com" to analytics,
        ".app-analytics-services.com" to analytics,
        ".mzstatic.com" to Entry(AuditCategory.APPLE, Res.string.app_icons_and_screenshots_served_by),
        ".googleusercontent.com" to Entry(AuditCategory.GOOGLE, Res.string.app_icons_and_images_served_by_google),
        ".ggpht.com" to Entry(AuditCategory.GOOGLE, Res.string.app_icons_and_images_served_by_google),
        ".apple.com" to Entry(AuditCategory.APPLE, Res.string.an_apple_service),
        ".googleapis.com" to Entry(AuditCategory.GOOGLE, Res.string.a_google_service),
        ".google.com" to Entry(AuditCategory.GOOGLE, Res.string.a_google_service),
    )

    fun entry(host: String, path: String = ""): Entry {
        val name = host.lowercase()
        return when {
            // The app's own flags and the Remote Config of the user's projects share a host.
            name == "firebaseremoteconfig.googleapis.com" -> {
                if ("namespaces/firebase:fetch" in path) appRemoteConfig else userRemoteConfig
            }

            name in hosts -> {
                hosts.getValue(name)
            }

            // Any server that answers the GitLab API is a GitLab.
            "/api/v4/" in path && !name.endsWith(".visualstudio.com") -> {
                gitLab
            }

            // GitHub on a server of its own.
            "/api/v3/" in path || path.endsWith("/api/graphql") -> {
                gitHub
            }

            else -> {
                domains.firstOrNull { (domain, _) -> ".$name".endsWith(domain) }?.second
                    ?: Entry(AuditCategory.OTHER, Res.string.a_destination_outside_the_services_above)
            }
        }
    }

    /** The name of the code host behind an address, `null` for storage it redirects to and for any other service. */
    fun codeHostName(host: String, path: String): String? = when (entry(host, path)) {
        gitHub -> "GitHub"
        gitLab -> "GitLab"
        azureDevOps -> "Azure DevOps"
        else -> null
    }
}
