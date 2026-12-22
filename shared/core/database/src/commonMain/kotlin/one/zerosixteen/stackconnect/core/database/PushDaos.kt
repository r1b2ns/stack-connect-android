package one.zerosixteen.stackconnect.core.database

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface PushDao {
    @Query("SELECT * FROM ci_push_subscription ORDER BY enabled_at, repository_id")
    fun observeSubscriptions(): Flow<List<CiPushSubscriptionEntity>>

    @Upsert
    suspend fun saveSubscription(subscription: CiPushSubscriptionEntity)

    @Query("DELETE FROM ci_push_subscription WHERE account_id = :accountId AND repository_id = :repositoryId")
    suspend fun deleteSubscription(accountId: String, repositoryId: String)

    @Query("SELECT * FROM azure_project_hook WHERE project_id = :projectId")
    suspend fun azureProjectHook(projectId: String): AzureProjectHookEntity?

    @Upsert
    suspend fun saveAzureProjectHook(hook: AzureProjectHookEntity)

    @Query("DELETE FROM azure_project_hook WHERE project_id = :projectId")
    suspend fun deleteAzureProjectHook(projectId: String)

    @Query("SELECT * FROM push_hook ORDER BY enabled_at, hook_id")
    fun observeHooks(): Flow<List<PushHookEntity>>

    /** Names the app of a message that carries only the hook id. */
    @Query("SELECT * FROM push_hook WHERE hook_id = :hookId")
    suspend fun hook(hookId: String): PushHookEntity?

    @Query("SELECT * FROM push_hook WHERE account_id = :accountId")
    suspend fun hooks(accountId: String): List<PushHookEntity>

    @Upsert
    suspend fun saveHook(hook: PushHookEntity)

    @Query("DELETE FROM push_hook WHERE hook_id = :hookId")
    suspend fun deleteHook(hookId: String)
}

@Dao
interface RevenueEventDao {
    @Query("SELECT * FROM revenue_event WHERE date >= :since ORDER BY date DESC, id")
    fun observeSince(since: Long): Flow<List<RevenueEventEntity>>

    /** The same alert can arrive twice: the first one stays. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun add(events: List<RevenueEventEntity>)

    @Query("DELETE FROM revenue_event WHERE account_id = :accountId")
    suspend fun deleteOfAccount(accountId: String)
}
