package one.zerosixteen.stackconnect.feature.firebase

import kotlinx.serialization.Serializable
import one.zerosixteen.stackconnect.core.navigation.Route

// Screens only this area opens. The ones a link or another area opens are in `core/navigation`.

@Serializable
internal data class FirebaseAppsRoute(val accountId: String, val projectId: String) : Route

@Serializable
internal data class FirebaseAppRoute(val accountId: String, val projectId: String, val appId: String) : Route

@Serializable
internal data class NewFirebaseAppRoute(val accountId: String, val projectId: String) : Route

@Serializable
internal data class RemoteConfigParameterRoute(val accountId: String, val projectId: String, val name: String) : Route

@Serializable
internal data class RemoteConfigConditionsRoute(val accountId: String, val projectId: String) : Route

@Serializable
internal data class MessagingRoute(val accountId: String, val projectId: String) : Route

// The published versions of Remote Config

@Serializable
internal data class RemoteConfigHistoryRoute(val accountId: String, val projectId: String) : Route

@Serializable
internal data class RemoteConfigVersionRoute(val accountId: String, val projectId: String, val number: String) : Route

@Serializable
internal data class RemoteConfigComparisonRoute(val accountId: String, val projectId: String, val from: String, val to: String) : Route

/**
 * @param from `null` to show the value of one version.
 * @param parameter `null` for the whole template.
 * @param condition `null` for the default value.
 */
@Serializable
internal data class RemoteConfigValueRoute(
    val accountId: String,
    val projectId: String,
    val from: String?,
    val to: String,
    val parameter: String? = null,
    val condition: String? = null,
) : Route

@Serializable
internal data class RemoteConfigContentsRoute(val accountId: String, val projectId: String, val number: String) : Route

@Serializable
internal data class RemoteConfigVersionParameterRoute(
    val accountId: String,
    val projectId: String,
    val number: String,
    val name: String,
) : Route
