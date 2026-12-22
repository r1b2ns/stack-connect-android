package one.zerosixteen.stackconnect.core.database

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.PrimaryKey

/** Cards of Now the user opened or dismissed. */
@Entity(
    tableName = "now_card_state",
)
data class NowCardStateEntity(
    @PrimaryKey
    @ColumnInfo(name = "card_id") val cardId: String,
    @ColumnInfo(name = "seen_at") val seenAt: Long?,
    @ColumnInfo(name = "dismissed_at") val dismissedAt: Long?,
)
