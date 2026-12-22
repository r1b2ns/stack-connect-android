package one.zerosixteen.stackconnect.core.database

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CacheBlobDao {
    @Query("SELECT * FROM cache_blob WHERE type_name = :typeName AND identifier = :identifier")
    fun observe(typeName: String, identifier: String): Flow<CacheBlobEntity?>

    @Query("SELECT * FROM cache_blob WHERE type_name = :typeName AND identifier = :identifier")
    suspend fun find(typeName: String, identifier: String): CacheBlobEntity?

    @Query("SELECT * FROM cache_blob WHERE type_name = :typeName ORDER BY identifier")
    fun observeType(typeName: String): Flow<List<CacheBlobEntity>>

    @Query("SELECT * FROM cache_blob WHERE type_name = :typeName AND account_id = :accountId ORDER BY identifier")
    suspend fun ofAccount(typeName: String, accountId: String): List<CacheBlobEntity>

    @Upsert
    suspend fun save(blobs: List<CacheBlobEntity>)

    @Query("DELETE FROM cache_blob WHERE type_name = :typeName AND identifier = :identifier")
    suspend fun delete(typeName: String, identifier: String)

    @Query("DELETE FROM cache_blob WHERE type_name = :typeName AND account_id = :accountId")
    suspend fun deleteOfAccount(typeName: String, accountId: String)

    /** Atomic replacement of one slice. */
    @Transaction
    suspend fun replaceOfAccount(typeName: String, accountId: String, blobs: List<CacheBlobEntity>) {
        deleteOfAccount(typeName, accountId)
        save(blobs)
    }
}

/** User data about a record. A sync never writes here. */
@Dao
interface RecordAnnotationDao {
    @Query("SELECT * FROM record_annotation WHERE storage_key = :storageKey")
    fun observe(storageKey: String): Flow<List<RecordAnnotationEntity>>

    @Query("SELECT * FROM record_annotation WHERE storage_key = :storageKey AND record_id = :recordId")
    suspend fun find(storageKey: String, recordId: String): RecordAnnotationEntity?

    @Query("SELECT * FROM record_annotation ORDER BY storage_key, record_id")
    suspend fun all(): List<RecordAnnotationEntity>

    @Upsert
    suspend fun save(annotations: List<RecordAnnotationEntity>)
}

@Dao
interface MaintenanceDao {
    @Query("DELETE FROM account")
    suspend fun deleteAccounts()

    @Query("DELETE FROM cache_blob")
    suspend fun deleteCache()

    @Query("DELETE FROM fcm_campaign")
    suspend fun deleteCampaigns()

    @Query("DELETE FROM azure_project_hook")
    suspend fun deleteAzureHooks()

    @Query("DELETE FROM now_card_state")
    suspend fun deleteCards()

    @Query("DELETE FROM stack_project")
    suspend fun deleteProjects()

    @Query("DELETE FROM stack_project_group")
    suspend fun deleteGroups()

    /** Everything: the accounts take the rest of the tables with them. */
    @Transaction
    suspend fun deleteEverything() {
        deleteAccounts()
        deleteCache()
        deleteCampaigns()
        deleteAzureHooks()
        deleteCards()
        deleteProjects()
        deleteGroups()
    }
}
