package one.zerosixteen.stackconnect.core.database

import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {
    @Query("SELECT * FROM account ORDER BY created_at, id")
    fun observeAll(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM account ORDER BY created_at, id")
    suspend fun all(): List<AccountEntity>

    @Query("SELECT * FROM account WHERE id = :id")
    fun observe(id: String): Flow<AccountEntity?>

    @Query("SELECT * FROM account WHERE id = :id")
    suspend fun find(id: String): AccountEntity?

    /** Never writes `play_release_alerts`, which is set on its own. */
    @Transaction
    suspend fun save(account: AccountEntity) {
        val alerts = find(account.id)?.playReleaseAlerts ?: account.playReleaseAlerts
        upsert(account.copy(playReleaseAlerts = alerts))
    }

    @Upsert
    suspend fun upsert(account: AccountEntity)

    @Query("UPDATE account SET play_release_alerts = :isOn WHERE id = :id")
    suspend fun setPlayReleaseAlerts(id: String, isOn: Boolean)

    /** [detectedAt] only counts the first time, so the "since" date stays stable. */
    @Query(
        "UPDATE account SET has_pending_agreements = 1, " +
            "pending_agreements_detected_at = COALESCE(pending_agreements_detected_at, :detectedAt) WHERE id = :id",
    )
    suspend fun markPendingAgreements(id: String, detectedAt: Long)

    @Query("UPDATE account SET has_pending_agreements = 0, pending_agreements_detected_at = NULL WHERE id = :id")
    suspend fun clearPendingAgreements(id: String)

    /** Takes every row of the account with it, in all tables. Its items leave every project. */
    @Query("DELETE FROM account WHERE id = :id")
    suspend fun delete(id: String)

    @Upsert
    suspend fun saveSyncMetadata(metadata: SyncMetadataEntity)

    @Query("SELECT * FROM sync_metadata WHERE account_id = :accountId")
    suspend fun syncMetadata(accountId: String): SyncMetadataEntity?

    @Query("SELECT * FROM sync_metadata")
    fun observeSyncMetadata(): Flow<List<SyncMetadataEntity>>

    @Query("SELECT provider_type AS providerType, COUNT(*) AS count FROM account GROUP BY provider_type")
    fun observeCounts(): Flow<List<ProviderCount>>
}

data class ProviderCount(
    @ColumnInfo(name = "providerType") val providerType: String,
    @ColumnInfo(name = "count") val count: Int,
)

@Dao
interface ReplyTemplateDao {
    @Query("SELECT * FROM reply_template WHERE account_id = :accountId ORDER BY updated_at DESC, id")
    fun observe(accountId: String): Flow<List<ReplyTemplateEntity>>

    @Query("SELECT * FROM reply_template ORDER BY account_id, updated_at DESC, id")
    suspend fun all(): List<ReplyTemplateEntity>

    @Upsert
    suspend fun save(template: ReplyTemplateEntity)

    @Query("DELETE FROM reply_template WHERE id = :id")
    suspend fun delete(id: String)
}
