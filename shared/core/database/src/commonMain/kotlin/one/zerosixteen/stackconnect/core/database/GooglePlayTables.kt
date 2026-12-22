package one.zerosixteen.stackconnect.core.database

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import one.zerosixteen.stackconnect.core.model.GooglePlayAppItem

@Entity(
    tableName = "play_app",
    primaryKeys = ["account_id", "package_name"],
    foreignKeys = [
        ForeignKey(AccountEntity::class, parentColumns = ["id"], childColumns = ["account_id"], onDelete = ForeignKey.CASCADE),
    ],
)
data class PlayAppEntity(
    @ColumnInfo(name = "account_id") val accountId: String,
    @ColumnInfo(name = "package_name") val packageName: String,
    @ColumnInfo(name = "title") val title: String?,
    @ColumnInfo(name = "is_manually_added") val isManuallyAdded: Boolean,
    @ColumnInfo(name = "icon_url") val iconUrl: String?,
)

fun GooglePlayAppItem.toEntity(accountId: String): PlayAppEntity = PlayAppEntity(
    accountId = accountId,
    packageName = packageName,
    title = title,
    isManuallyAdded = isManuallyAdded,
    iconUrl = iconUrl,
)

fun PlayAppEntity.toModel(): GooglePlayAppItem = GooglePlayAppItem(
    id = packageName,
    packageName = packageName,
    title = title,
    isManuallyAdded = isManuallyAdded,
    iconUrl = iconUrl,
)
