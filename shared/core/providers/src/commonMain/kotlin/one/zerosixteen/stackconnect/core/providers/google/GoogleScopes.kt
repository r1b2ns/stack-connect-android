package one.zerosixteen.stackconnect.core.providers.google

import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.analytics
import one.zerosixteen.stackconnect.core.resources.cloud_messaging
import one.zerosixteen.stackconnect.core.resources.firebase_projects_and_apps
import one.zerosixteen.stackconnect.core.resources.google_play_app_list
import one.zerosixteen.stackconnect.core.resources.google_play_releases_reviews_and_users
import one.zerosixteen.stackconnect.core.resources.remote_config
import org.jetbrains.compose.resources.StringResource

/** What the app asks Google for. */
object GoogleScopes {
    private const val PREFIX = "https://www.googleapis.com/auth/"

    /** Who signed in. They have no checkbox, and Google can spell them in another way: they never count as missing. */
    val identity: Set<String> = setOf("openid", "${PREFIX}userinfo.email")

    const val FIREBASE = "${PREFIX}firebase"
    const val FIREBASE_MESSAGING = "${PREFIX}firebase.messaging"
    const val ANDROID_PUBLISHER = "${PREFIX}androidpublisher"
    const val PLAY_REPORTING = "${PREFIX}playdeveloperreporting"

    /** Sensitive: Remote Config accepts no smaller one. */
    const val CLOUD_PLATFORM = "${PREFIX}cloud-platform"

    /** Sensitive. */
    const val ANALYTICS_READ_ONLY = "${PREFIX}analytics.readonly"

    /** For both services at once, so that one login can serve accounts of either. */
    val signIn: Set<String> = identity + GoogleFeature.entries.map { it.scope }
}

/** What stops working when the checkbox of its scope is left empty on the page of Google. */
enum class GoogleFeature(val scope: String, val provider: ProviderType, val isRequired: Boolean, val title: StringResource) {
    FIREBASE_PROJECTS(GoogleScopes.FIREBASE, ProviderType.FIREBASE, isRequired = true, Res.string.firebase_projects_and_apps),
    CLOUD_MESSAGING(GoogleScopes.FIREBASE_MESSAGING, ProviderType.FIREBASE, isRequired = false, Res.string.cloud_messaging),
    PLAY_APPS(GoogleScopes.PLAY_REPORTING, ProviderType.GOOGLE_PLAY, isRequired = true, Res.string.google_play_app_list),
    PLAY_CONTENT(
        GoogleScopes.ANDROID_PUBLISHER,
        ProviderType.GOOGLE_PLAY,
        isRequired = false,
        Res.string.google_play_releases_reviews_and_users,
    ),
}

/** A screen whose scope is sensitive: it is asked for when the screen opens, never at the sign-in. */
enum class GoogleSensitiveAccess(val scope: String, val title: StringResource) {
    REMOTE_CONFIG(GoogleScopes.CLOUD_PLATFORM, Res.string.remote_config),
    ANALYTICS(GoogleScopes.ANALYTICS_READ_ONLY, Res.string.analytics),
}
