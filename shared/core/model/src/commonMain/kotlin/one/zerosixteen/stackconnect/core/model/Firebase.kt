package one.zerosixteen.stackconnect.core.model

import kotlinx.serialization.Serializable
import kotlin.time.Instant

@Serializable
data class FirebaseProjectMenuOrder(
    val projectId: String,
    val orderedItems: List<String> = emptyList(),
)

/** What the app keeps of a Firebase project, to show it before Google answers and without a connection. */
@Serializable
data class FirebaseProjectModel(
    val projectId: String,
    val displayName: String,
    val state: FirebaseProjectStatus = FirebaseProjectStatus.UNKNOWN,
    val projectNumber: String? = null,
    val locationId: String? = null,
    val storageBucket: String? = null,
)

@Serializable(with = FirebaseProjectStatus.Serializer::class)
enum class FirebaseProjectStatus(override val raw: String) : RawValued {
    ACTIVE("ACTIVE"),
    DELETED("DELETED"),
    UNKNOWN("unknown"),
    ;

    internal object Serializer : RawEnumSerializer<FirebaseProjectStatus>("FirebaseProjectStatus", entries, UNKNOWN)
}

/** The projects of an account as last read, whatever the account may see of them. */
@Serializable
data class FirebaseProjectsCache(val projects: List<FirebaseProjectModel> = emptyList())

/** @param identifier the bundle id or the package name; the web has none. */
@Serializable
data class FirebaseAppModel(
    val appId: String,
    val platform: FirebaseAppPlatform,
    val displayName: String,
    val identifier: String? = null,
)

/** In the order they are shown. */
@Serializable(with = FirebaseAppPlatform.Serializer::class)
enum class FirebaseAppPlatform(override val raw: String) : RawValued {
    IOS("ios"),
    ANDROID("android"),
    WEB("web"),
    UNKNOWN("unknown"),
    ;

    internal object Serializer : RawEnumSerializer<FirebaseAppPlatform>("FirebaseAppPlatform", entries, UNKNOWN)
}

@Serializable
data class FirebaseAppsCache(val apps: List<FirebaseAppModel> = emptyList())

@Serializable(with = CampaignTarget.Serializer::class)
enum class CampaignTarget(override val raw: String) : RawValued {
    TOPIC("Topic"),
    CONDITION("Condition"),
    USER_SEGMENT("User Segment"),
    UNKNOWN("unknown"),
    ;

    internal object Serializer : RawEnumSerializer<CampaignTarget>("CampaignTarget", entries, UNKNOWN)

    companion object {
        fun fromRaw(raw: String?): CampaignTarget = Serializer.fromRaw(raw)
    }
}

@Serializable
data class CampaignRecord(
    val id: String,
    val title: String,
    val body: String,
    val imageUrl: String? = null,
    val targetType: CampaignTarget,
    val targetValue: String,
    val analyticsLabel: String? = null,
    val messageIds: List<String> = emptyList(),
    val sentAt: Instant,
    val status: CampaignStatus,
    val sentCount: Int,
    val failedCount: Int,
)

@Serializable(with = CampaignStatus.Serializer::class)
enum class CampaignStatus(override val raw: String) : RawValued {
    SENT("sent"),
    PARTIALLY_FAILED("partiallyFailed"),
    FAILED("failed"),
    UNKNOWN("unknown"),
    ;

    internal object Serializer : RawEnumSerializer<CampaignStatus>("CampaignStatus", entries, UNKNOWN)

    companion object {
        fun fromRaw(raw: String?): CampaignStatus = Serializer.fromRaw(raw)
    }
}
