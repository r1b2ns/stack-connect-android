package one.zerosixteen.stackconnect.feature.appstore

import kotlinx.serialization.Serializable
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.navigation.Route

// Screens only this area opens. The others are in core/navigation.

/** Every version of one platform. */
@Serializable
internal data class VersionListRoute(val accountId: String, val appId: String, private val platformName: String) : Route {
    constructor(accountId: String, appId: String, platform: AppPlatform) : this(accountId, appId, platform.raw)

    val platform: AppPlatform get() = AppPlatform.fromRaw(platformName)
}

/** The screenshots of a version in one language. */
@Serializable
internal data class ScreenshotsRoute(val accountId: String, val appId: String, val versionId: String, val localizationId: String) : Route

@Serializable
internal data class SubmissionRoute(val accountId: String, val appId: String, val submissionId: String) : Route

@Serializable
internal data class AppInformationRoute(val accountId: String, val appId: String) : Route

@Serializable
internal data class LocalizationsRoute(val accountId: String, val appId: String) : Route

@Serializable
internal data class AppPrivacyRoute(val accountId: String, val appId: String) : Route

@Serializable
internal data class AppAccessibilityRoute(val accountId: String, val appId: String) : Route

@Serializable
internal data class AppHistoryRoute(val accountId: String, val appId: String) : Route
