package one.zerosixteen.stackconnect.core.database

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import one.zerosixteen.stackconnect.core.model.RecordAnnotation
import kotlin.time.Instant

@Entity(
    tableName = "record_annotation",
    primaryKeys = ["storage_key", "record_id"],
    foreignKeys = [
        ForeignKey(AccountEntity::class, parentColumns = ["id"], childColumns = ["account_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("account_id")],
)
data class RecordAnnotationEntity(
    @ColumnInfo(name = "storage_key") val storageKey: String,
    @ColumnInfo(name = "record_id") val recordId: String,
    @ColumnInfo(name = "account_id") val accountId: String,
    @ColumnInfo(name = "is_favorite") val isFavorite: Boolean,
    @ColumnInfo(name = "is_archived") val isArchived: Boolean,
    @ColumnInfo(name = "sort_index") val sortIndex: Int?,
    @ColumnInfo(name = "menu_order") val menuOrder: String?,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

fun RecordAnnotation.toEntity(): RecordAnnotationEntity = RecordAnnotationEntity(
    storageKey = storageKey,
    recordId = recordId,
    accountId = accountId,
    isFavorite = isFavorite,
    isArchived = isArchived,
    sortIndex = sortIndex,
    menuOrder = menuOrder?.let(::toJson),
    updatedAt = updatedAt.toEpochMilliseconds(),
)

fun RecordAnnotationEntity.toModel(): RecordAnnotation = RecordAnnotation(
    storageKey = storageKey,
    recordId = recordId,
    accountId = accountId,
    isFavorite = isFavorite,
    isArchived = isArchived,
    sortIndex = sortIndex,
    menuOrder = menuOrder?.let { fromJson<List<String>>(it) },
    updatedAt = Instant.fromEpochMilliseconds(updatedAt),
)
