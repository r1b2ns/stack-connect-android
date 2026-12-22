package one.zerosixteen.stackconnect.core.database

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index

/** The last answer of a call, as JSON. [fetchedAt] and [updatedAt] are epoch milliseconds. */
@Entity(
    tableName = "cache_blob",
    primaryKeys = ["type_name", "identifier"],
    foreignKeys = [
        ForeignKey(AccountEntity::class, parentColumns = ["id"], childColumns = ["account_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("account_id")],
)
data class CacheBlobEntity(
    @ColumnInfo(name = "type_name") val typeName: String,
    @ColumnInfo(name = "identifier") val identifier: String,
    @ColumnInfo(name = "account_id") val accountId: String?,
    @ColumnInfo(name = "schema_version") val schemaVersion: Int?,
    @ColumnInfo(name = "payload") val payload: String,
    @ColumnInfo(name = "fetched_at") val fetchedAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)
