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

/** What testers sent. @param areCrashes crashes, or else screenshots. */
@Serializable
internal data class FeedbackRoute(val accountId: String, val appId: String, val areCrashes: Boolean) : Route

// Offer codes

/** One offer of a subscription, with its codes. */
@Serializable
internal data class OfferCodeRoute(val accountId: String, val appId: String, val subscriptionId: String, val offerId: String) : Route

// Signing

@Serializable
internal data class CreateCertificateRoute(val accountId: String) : Route

@Serializable
internal data class IdentifierRoute(val accountId: String, val identifierId: String) : Route

@Serializable
internal data class DeviceRoute(val accountId: String, val deviceId: String) : Route

@Serializable
internal data class ImportDevicesRoute(val accountId: String) : Route

@Serializable
internal data class CreateProfileRoute(val accountId: String) : Route

// Analytics

/** @param name of the report, as Apple writes it */
@Serializable
internal data class ReportRoute(val accountId: String, val appId: String, val name: String) : Route

@Serializable
internal data class ReportFilesRoute(val accountId: String, val appId: String, val name: String) : Route
