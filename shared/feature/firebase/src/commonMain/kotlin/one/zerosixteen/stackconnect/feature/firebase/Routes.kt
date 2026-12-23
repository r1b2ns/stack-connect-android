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
