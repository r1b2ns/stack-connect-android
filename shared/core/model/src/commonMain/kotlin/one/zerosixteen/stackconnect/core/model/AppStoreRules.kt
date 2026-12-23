package one.zerosixteen.stackconnect.core.model

import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

// Rules over the App Store Connect models, the same as on iOS.

/** One icon per platform: that of the newest build that has one. */
fun List<BuildModel>.platformIcons(): Map<AppPlatform, String> = sortedByDescending { it.uploadedDate ?: Instant.DISTANT_PAST }
    .mapNotNull { build ->
        val platform = AppPlatform.fromRaw(build.platform).takeIf { it != AppPlatform.UNKNOWN }
        val icon = build.iconUrl?.ifEmpty { null }
        if (platform == null || icon == null) null else platform to icon
    }.distinctBy { (platform, _) -> platform }
    .toMap()

/** The icons already known for the platforms of an app. */
val AppModel.platformIcons: Map<AppPlatform, String>
    get() = (platformVersions.orEmpty() + awaitingVersions.orEmpty())
        .mapNotNull { version ->
            val platform = AppPlatform.fromRaw(version.platform).takeIf { it != AppPlatform.UNKNOWN }
            val icon = version.iconUrl?.ifEmpty { null }
            if (platform == null || icon == null) null else platform to icon
        }.distinctBy { (platform, _) -> platform }
        .toMap()

/**
 * The profiles that stop working with [certificate]. Apple's list of a profile does not name its certificate, so it is the
 * one that ends on the same day, or the only one of the right kind.
 */
fun AppleSigningAssetsSnapshot.profilesSignedBy(certificate: CertificateModel, now: Instant): List<ProvisioningProfileModel> {
    val isExpired = certificate.expirationDate?.let { it <= now } ?: false
    return profiles.filter { profile ->
        signs(certificate, profile) &&
            (profile.profileState == "ACTIVE" || (isExpired && profile.profileState == "INVALID")) &&
            (endsWith(certificate, profile) || certificates.filter { signs(it, profile) }.singleOrNull()?.id == certificate.id)
    }
}

private fun signs(certificate: CertificateModel, profile: ProvisioningProfileModel): Boolean =
    profile.profileType in profileTypes[certificate.certificateType].orEmpty()

private fun endsWith(certificate: CertificateModel, profile: ProvisioningProfileModel): Boolean {
    val certificateEnd = certificate.expirationDate ?: return false
    val profileEnd = profile.expirationDate ?: return false
    return (certificateEnd - profileEnd).absoluteValue <= sameDay
}

private val sameDay = 36.hours

private val iosDistribution =
    setOf("IOS_APP_STORE", "IOS_APP_ADHOC", "IOS_APP_INHOUSE", "TVOS_APP_STORE", "TVOS_APP_ADHOC", "TVOS_APP_INHOUSE")
private val macDistribution = setOf("MAC_APP_STORE", "MAC_CATALYST_APP_STORE")
private val iosDevelopment = setOf("IOS_APP_DEVELOPMENT", "TVOS_APP_DEVELOPMENT")
private val macDevelopment = setOf("MAC_APP_DEVELOPMENT", "MAC_CATALYST_APP_DEVELOPMENT")
private val developerId = setOf("MAC_APP_DIRECT", "MAC_CATALYST_APP_DIRECT")

private val profileTypes = mapOf(
    "DISTRIBUTION" to iosDistribution + macDistribution,
    "IOS_DISTRIBUTION" to iosDistribution,
    "MAC_APP_DISTRIBUTION" to macDistribution,
    "DEVELOPMENT" to iosDevelopment + macDevelopment,
    "IOS_DEVELOPMENT" to iosDevelopment,
    "MAC_APP_DEVELOPMENT" to macDevelopment,
    "DEVELOPER_ID_APPLICATION" to developerId,
    "DEVELOPER_ID_APPLICATION_G2" to developerId,
)
