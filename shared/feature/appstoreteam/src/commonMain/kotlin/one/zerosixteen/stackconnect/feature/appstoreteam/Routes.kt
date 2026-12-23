package one.zerosixteen.stackconnect.feature.appstoreteam

import kotlinx.serialization.Serializable
import one.zerosixteen.stackconnect.core.navigation.Route

// Screens only this area opens. The others are in core/navigation.

@Serializable
internal data class UserRoute(val accountId: String, val userId: String) : Route
