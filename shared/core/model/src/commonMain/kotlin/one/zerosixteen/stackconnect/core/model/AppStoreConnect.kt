package one.zerosixteen.stackconnect.core.model

import kotlinx.serialization.Serializable
import kotlin.time.Instant

@Serializable(with = AppPlatform.Serializer::class)
enum class AppPlatform(override val raw: String) : RawValued {
    IOS("IOS"),
    MAC_OS("MAC_OS"),
    TV_OS("TV_OS"),
    VISION_OS("VISION_OS"),
    UNKNOWN("unknown"),
    ;

    internal object Serializer : RawEnumSerializer<AppPlatform>("AppPlatform", entries, UNKNOWN)

    companion object {
        fun fromRaw(raw: String?): AppPlatform = Serializer.fromRaw(raw)
    }
}

@Serializable(with = AppStoreState.Serializer::class)
enum class AppStoreState(override val raw: String) : RawValued {
    ACCEPTED("ACCEPTED"),
    DEVELOPER_REMOVED_FROM_SALE("DEVELOPER_REMOVED_FROM_SALE"),
    DEVELOPER_REJECTED("DEVELOPER_REJECTED"),
    IN_REVIEW("IN_REVIEW"),
    INVALID_BINARY("INVALID_BINARY"),
    METADATA_REJECTED("METADATA_REJECTED"),
    PENDING_APPLE_RELEASE("PENDING_APPLE_RELEASE"),
    PENDING_CONTRACT("PENDING_CONTRACT"),
    PENDING_DEVELOPER_RELEASE("PENDING_DEVELOPER_RELEASE"),
    PREPARE_FOR_SUBMISSION("PREPARE_FOR_SUBMISSION"),
    PREORDER_READY_FOR_SALE("PREORDER_READY_FOR_SALE"),
    PROCESSING_FOR_APP_STORE("PROCESSING_FOR_APP_STORE"),
    READY_FOR_REVIEW("READY_FOR_REVIEW"),
    READY_FOR_SALE("READY_FOR_SALE"),
    REJECTED("REJECTED"),
    REMOVED_FROM_SALE("REMOVED_FROM_SALE"),
    WAITING_FOR_EXPORT_COMPLIANCE("WAITING_FOR_EXPORT_COMPLIANCE"),
    WAITING_FOR_REVIEW("WAITING_FOR_REVIEW"),
    REPLACED_WITH_NEW_VERSION("REPLACED_WITH_NEW_VERSION"),
    NOT_APPLICABLE("NOT_APPLICABLE"),
    UNKNOWN("unknown"),
    ;

    internal object Serializer : RawEnumSerializer<AppStoreState>("AppStoreState", entries, UNKNOWN)

    companion object {
        fun fromRaw(raw: String?): AppStoreState = Serializer.fromRaw(raw)
    }
}

@Serializable
data class AppPlatformVersion(
    val platform: String,
    val appStoreState: AppStoreState? = null,
    val versionString: String? = null,
    val id: String? = null,
    val iconUrl: String? = null,
)

@Serializable
data class AppModel(
    val id: String,
    val name: String,
    val bundleId: String,
    val platform: String? = null,
    val accountId: String,
    val iconUrl: String? = null,
    val appStoreState: AppStoreState? = null,
    val versionString: String? = null,
    val lastModifiedDate: Instant? = null,
    val isArchived: Boolean = false,
    val isFavorite: Boolean = false,
    val hasReviewPending: Boolean = false,
    /** Latest version state per platform (an App Store app can ship iOS, tvOS, macOS, etc. under one record). */
    val platformVersions: List<AppPlatformVersion>? = null,
    /**
     * Versions eligible for the "Awaiting Release" bucket (state `pendingDeveloperRelease`, `accepted` or
     * `readyForSale`), each with its version id.
     */
    val awaitingVersions: List<AppPlatformVersion>? = null,
)

@Serializable
data class AppStoreVersionModel(
    val id: String,
    val platform: AppPlatform? = null,
    val appStoreState: AppStoreState? = null,
    val appVersionState: String? = null,
    val versionString: String? = null,
    val copyright: String? = null,
    val releaseType: String? = null,
    /** When a scheduled version goes on sale at the earliest. */
    val earliestReleaseDate: Instant? = null,
    val createdDate: Instant? = null,
    val appId: String,
)

@Serializable
data class BuildModel(
    val id: String,
    val version: String? = null,
    val marketingVersion: String? = null,
    val processingState: String? = null,
    val uploadedDate: Instant? = null,
    val iconUrl: String? = null,
    val platform: String? = null,
    val externalBuildState: String? = null,
    val betaReviewState: String? = null,
    val submittedDate: Instant? = null,
    val expirationDate: Instant? = null,
    val isExpired: Boolean = false,
    val minOsVersion: String? = null,
    val computedMinMacOsVersion: String? = null,
    val computedMinVisionOsVersion: String? = null,
    val buildAudienceType: String? = null,
    val usesNonExemptEncryption: Boolean? = null,
    val internalBuildState: String? = null,
    val autoNotifyEnabled: Boolean? = null,
)

@Serializable(with = PhasedReleaseStatus.Serializer::class)
enum class PhasedReleaseStatus(override val raw: String) : RawValued {
    INACTIVE("INACTIVE"),
    ACTIVE("ACTIVE"),
    PAUSED("PAUSED"),
    COMPLETE("COMPLETE"),
    UNKNOWN("unknown"),
    ;

    internal object Serializer : RawEnumSerializer<PhasedReleaseStatus>("PhasedReleaseStatus", entries, UNKNOWN)

    companion object {
        fun fromRaw(raw: String?): PhasedReleaseStatus = Serializer.fromRaw(raw)
    }
}

@Serializable
data class PhasedReleaseModel(
    val id: String,
    val state: PhasedReleaseStatus? = null,
    val startDate: Instant? = null,
    val totalPauseDuration: Int? = null,
    val currentDayNumber: Int? = null,
)

@Serializable
data class CustomerReviewModel(
    val id: String,
    val rating: Int,
    val title: String? = null,
    val body: String? = null,
    val reviewerNickname: String? = null,
    val createdDate: Instant? = null,
    val territory: String? = null,
    val responseId: String? = null,
    val responseBody: String? = null,
    val responseState: String? = null,
    val responseDate: Instant? = null,
    /**
     * Set by SyncService when caching reviews so the Home dashboard can group by app. Not populated by the API
     * mapping itself.
     */
    val appId: String? = null,
)

@Serializable
data class CertificateModel(
    val id: String,
    val displayName: String,
    val name: String,
    val certificateType: String,
    val platform: String? = null,
    val serialNumber: String? = null,
    val expirationDate: Instant? = null,
    val isActivated: Boolean = false,
)

@Serializable
data class ProvisioningProfileModel(
    val id: String,
    val name: String,
    val profileType: String,
    val profileState: String,
    val platform: String? = null,
    val uuid: String? = null,
    val bundleId: String? = null,
    val createdDate: Instant? = null,
    val expirationDate: Instant? = null,
)

/**
 * What the sync stored of one App Store Connect account's signing assets for Today : its certificates and its
 * provisioning profiles, read at most every `AppleSigningAssetsSync.minimumInterval`. Saved through the database
 * under `today.signing.<accountId>`; removed with the account.
 */
@Serializable
data class AppleSigningAssetsSnapshot(
    val accountId: String,
    val certificates: List<CertificateModel> = emptyList(),
    val profiles: List<ProvisioningProfileModel> = emptyList(),
    /** The last read that succeeded; null until one did. */
    val fetchedAt: Instant? = null,
    /** The last read, successful or not (the throttle). */
    val attemptedAt: Instant,
)
