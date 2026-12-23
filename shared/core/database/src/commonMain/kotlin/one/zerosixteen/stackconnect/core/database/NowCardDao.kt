package one.zerosixteen.stackconnect.core.database

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface NowCardDao {
    @Query("SELECT * FROM now_card_state")
    fun observeAll(): Flow<List<NowCardStateEntity>>

    @Query("INSERT INTO now_card_state(card_id, seen_at) VALUES(:cardId, :now) ON CONFLICT(card_id) DO UPDATE SET seen_at = :now")
    suspend fun upsertSeen(cardId: String, now: Long)

    @Query(
        "INSERT INTO now_card_state(card_id, dismissed_at) VALUES(:cardId, :now) " +
            "ON CONFLICT(card_id) DO UPDATE SET dismissed_at = :now",
    )
    suspend fun upsertDismissed(cardId: String, now: Long)

    @Query(
        "UPDATE now_card_state SET seen_at = NULL WHERE seen_at IS NOT NULL AND card_id NOT IN " +
            "(SELECT card_id FROM now_card_state WHERE seen_at IS NOT NULL ORDER BY seen_at DESC LIMIT :limit)",
    )
    suspend fun trimSeen(limit: Int)

    @Query(
        "UPDATE now_card_state SET dismissed_at = NULL WHERE dismissed_at IS NOT NULL AND card_id NOT IN " +
            "(SELECT card_id FROM now_card_state WHERE dismissed_at IS NOT NULL ORDER BY dismissed_at DESC LIMIT :limit)",
    )
    suspend fun trimDismissed(limit: Int)

    @Query("UPDATE now_card_state SET dismissed_at = NULL WHERE card_id = :cardId")
    suspend fun clearDismissed(cardId: String)

    @Query("DELETE FROM now_card_state WHERE seen_at IS NULL AND dismissed_at IS NULL")
    suspend fun deleteEmpty()

    @Transaction
    suspend fun markSeen(cardId: String, now: Long) {
        upsertSeen(cardId, now)
        trimSeen(MAX_SEEN)
        deleteEmpty()
    }

    /** A dismissed card never comes back: a new event has a new id. */
    @Transaction
    suspend fun dismiss(cardId: String, now: Long) {
        upsertDismissed(cardId, now)
        trimDismissed(MAX_DISMISSED)
        deleteEmpty()
    }

    /** Undoes [dismiss]. */
    @Transaction
    suspend fun restore(cardId: String) {
        clearDismissed(cardId)
        deleteEmpty()
    }

    companion object {
        const val MAX_SEEN = 500
        const val MAX_DISMISSED = 1000
    }
}
