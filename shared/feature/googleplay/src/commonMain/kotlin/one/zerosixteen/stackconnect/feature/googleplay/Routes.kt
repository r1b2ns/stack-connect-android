package one.zerosixteen.stackconnect.feature.googleplay

import kotlinx.serialization.Serializable
import one.zerosixteen.stackconnect.core.navigation.Route

@Serializable
internal data class AppInfoRoute(val accountId: String, val packageName: String) : Route

@Serializable
internal data class StoreListingsRoute(val accountId: String, val packageName: String) : Route

@Serializable
internal data class StoreListingRoute(val accountId: String, val packageName: String, val language: String) : Route

@Serializable
internal data class PlayUserRoute(val accountId: String, val email: String) : Route
