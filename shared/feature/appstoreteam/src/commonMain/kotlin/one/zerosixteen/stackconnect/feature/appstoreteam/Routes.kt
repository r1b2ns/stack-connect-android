package one.zerosixteen.stackconnect.feature.appstoreteam

import kotlinx.serialization.Serializable
import one.zerosixteen.stackconnect.core.navigation.Route

// Screens only this area opens. The others are in core/navigation.

@Serializable
internal data class UserRoute(val accountId: String, val userId: String) : Route

@Serializable
internal data class BetaGroupRoute(val accountId: String, val appId: String, val groupId: String) : Route

@Serializable
internal data class TestersRoute(val accountId: String, val appId: String, val groupId: String) : Route

@Serializable
internal data class TestInformationRoute(val accountId: String, val appId: String) : Route

/** Every build of an app. @param platform the one the filter starts with. */
@Serializable
internal data class BuildsRoute(val accountId: String, val appId: String, val platform: String? = null) : Route

@Serializable
internal data class BuildRoute(val accountId: String, val appId: String, val buildId: String) : Route

/** What testers sent. @param areCrashes crashes, or else screenshots. */
@Serializable
internal data class FeedbackRoute(val accountId: String, val appId: String, val areCrashes: Boolean) : Route

@Serializable
internal data class FeedbackDetailRoute(val accountId: String, val appId: String, val areCrashes: Boolean, val feedbackId: String) : Route
