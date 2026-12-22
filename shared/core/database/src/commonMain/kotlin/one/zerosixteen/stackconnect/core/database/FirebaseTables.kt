package one.zerosixteen.stackconnect.core.database

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey
import one.zerosixteen.stackconnect.core.model.CampaignRecord
import one.zerosixteen.stackconnect.core.model.CampaignStatus
import one.zerosixteen.stackconnect.core.model.CampaignTarget
import kotlin.time.Instant

/** User data: the history of sent messages exists only on this device. */
@Entity(
    tableName = "fcm_campaign",
    indices = [Index("project_id")],
)
data class FcmCampaignEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "project_id") val projectId: String,
    @ColumnInfo(name = "title") val title: String,
    @ColumnInfo(name = "body") val body: String,
    @ColumnInfo(name = "image_url") val imageUrl: String?,
    @ColumnInfo(name = "target_type") val targetType: String,
    @ColumnInfo(name = "target_value") val targetValue: String,
    @ColumnInfo(name = "analytics_label") val analyticsLabel: String?,
    @ColumnInfo(name = "message_ids") val messageIds: String,
    @ColumnInfo(name = "sent_at") val sentAt: Long,
    @ColumnInfo(name = "status") val status: String,
    @ColumnInfo(name = "sent_count") val sentCount: Int,
    @ColumnInfo(name = "failed_count") val failedCount: Int,
)

fun CampaignRecord.toEntity(projectId: String): FcmCampaignEntity = FcmCampaignEntity(
    id = id,
    projectId = projectId,
    title = title,
    body = body,
    imageUrl = imageUrl,
    targetType = targetType.raw,
    targetValue = targetValue,
    analyticsLabel = analyticsLabel,
    messageIds = toJson(messageIds),
    sentAt = sentAt.toEpochMilliseconds(),
    status = status.raw,
    sentCount = sentCount,
    failedCount = failedCount,
)

fun FcmCampaignEntity.toModel(): CampaignRecord = CampaignRecord(
    id = id,
    title = title,
    body = body,
    imageUrl = imageUrl,
    targetType = CampaignTarget.fromRaw(targetType),
    targetValue = targetValue,
    analyticsLabel = analyticsLabel,
    messageIds = fromJson(messageIds),
    sentAt = Instant.fromEpochMilliseconds(sentAt),
    status = CampaignStatus.fromRaw(status),
    sentCount = sentCount,
    failedCount = failedCount,
)
