package one.zerosixteen.stackconnect.core.database

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import one.zerosixteen.stackconnect.core.model.StackProjectGroup
import kotlin.time.Instant

@Entity(
    tableName = "stack_project_group",
)
data class StackProjectGroupEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "sort_index") val sortIndex: Int,
)

@Entity(
    tableName = "stack_project",
    foreignKeys = [
        ForeignKey(StackProjectGroupEntity::class, parentColumns = ["id"], childColumns = ["group_id"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("group_id")],
)
data class StackProjectEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "sort_index") val sortIndex: Int,
    @ColumnInfo(name = "color") val color: String?,
    @ColumnInfo(name = "description") val description: String?,
    @ColumnInfo(name = "group_id") val groupId: String?,
    @ColumnInfo(name = "icon") val icon: String?,
)

/** [rawJson] is the source of truth of the item; the other columns are for queries. */
@Entity(
    tableName = "stack_project_item",
    primaryKeys = ["project_id", "position"],
    foreignKeys = [
        ForeignKey(StackProjectEntity::class, parentColumns = ["id"], childColumns = ["project_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(AccountEntity::class, parentColumns = ["id"], childColumns = ["account_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("account_id")],
)
data class StackProjectItemEntity(
    @ColumnInfo(name = "project_id") val projectId: String,
    @ColumnInfo(name = "position") val position: Int,
    @ColumnInfo(name = "type") val type: String?,
    @ColumnInfo(name = "account_id") val accountId: String?,
    @ColumnInfo(name = "external_ref") val externalRef: String?,
    @ColumnInfo(name = "is_favorite") val isFavorite: Boolean,
    @ColumnInfo(name = "favorite_position") val favoritePosition: Int?,
    @ColumnInfo(name = "raw_json") val rawJson: String,
)

fun StackProjectGroup.toEntity(): StackProjectGroupEntity = StackProjectGroupEntity(
    id = id,
    name = name,
    createdAt = createdAt.toEpochMilliseconds(),
    sortIndex = sortIndex,
)

fun StackProjectGroupEntity.toModel(): StackProjectGroup = StackProjectGroup(
    id = id,
    name = name,
    createdAt = Instant.fromEpochMilliseconds(createdAt),
    sortIndex = sortIndex,
)
