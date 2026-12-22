package one.zerosixteen.stackconnect.core.model

import kotlinx.serialization.Serializable
import kotlin.time.Instant

@Serializable
data class FirebaseProjectMenuOrder(
    val projectId: String,
    val orderedItems: List<String> = emptyList(),
)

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
