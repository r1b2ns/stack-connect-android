package one.zerosixteen.stackconnect.core.database

import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

/** What the Rust core knows of an app. The rest of the row belongs to the sync and is left alone. */
data class AppBaseFields(
    @ColumnInfo(name = "account_id") val accountId: String,
    @ColumnInfo(name = "app_id") val appId: String,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "bundle_id") val bundleId: String,
    @ColumnInfo(name = "platform") val platform: String?,
)

@Dao
interface AppStoreDao {
    @Query("SELECT * FROM app ORDER BY name COLLATE NOCASE, account_id, app_id")
    fun observeApps(): Flow<List<AppEntity>>

    @Query("SELECT * FROM app WHERE account_id = :accountId ORDER BY name COLLATE NOCASE, app_id")
    fun observeApps(accountId: String): Flow<List<AppEntity>>

    @Query("SELECT * FROM app WHERE account_id = :accountId AND app_id = :appId")
    fun observeApp(accountId: String, appId: String): Flow<AppEntity?>

    @Query("SELECT * FROM app WHERE account_id = :accountId ORDER BY name COLLATE NOCASE, app_id")
    suspend fun apps(accountId: String): List<AppEntity>

    @Upsert
    suspend fun saveApps(apps: List<AppEntity>)

    @Upsert(entity = AppEntity::class)
    suspend fun saveBaseFields(apps: List<AppBaseFields>)

    @Query("DELETE FROM app WHERE account_id = :accountId AND app_id NOT IN (:appIds)")
    suspend fun deleteAppsExcept(accountId: String, appIds: List<String>)

    @Query("SELECT * FROM app_store_version WHERE account_id = :accountId AND app_id = :appId ORDER BY created_date DESC, version_id")
    fun observeVersions(accountId: String, appId: String): Flow<List<AppStoreVersionEntity>>

    @Query("SELECT * FROM app_store_version WHERE account_id = :accountId AND app_id = :appId ORDER BY created_date DESC, version_id")
    suspend fun versions(accountId: String, appId: String): List<AppStoreVersionEntity>

    @Upsert
    suspend fun saveVersions(versions: List<AppStoreVersionEntity>)

    @Query("DELETE FROM app_store_version WHERE account_id = :accountId AND app_id = :appId")
    suspend fun deleteVersions(accountId: String, appId: String)

    /** The versions of one app as the last sync read them. */
    @Transaction
    suspend fun replaceVersions(accountId: String, appId: String, versions: List<AppStoreVersionEntity>) {
        deleteVersions(accountId, appId)
        saveVersions(versions)
    }

    @Query("SELECT * FROM version_build WHERE account_id = :accountId AND version_id = :versionId")
    fun observeBuild(accountId: String, versionId: String): Flow<VersionBuildEntity?>

    @Upsert
    suspend fun saveBuilds(builds: List<VersionBuildEntity>)

    @Query("SELECT * FROM phased_release WHERE account_id = :accountId AND version_id = :versionId")
    fun observePhasedRelease(accountId: String, versionId: String): Flow<PhasedReleaseEntity?>

    @Query("SELECT * FROM phased_release")
    fun observePhasedReleases(): Flow<List<PhasedReleaseEntity>>

    @Upsert
    suspend fun savePhasedReleases(releases: List<PhasedReleaseEntity>)

    @Query("DELETE FROM phased_release WHERE account_id = :accountId AND version_id = :versionId")
    suspend fun deletePhasedRelease(accountId: String, versionId: String)
}

@Dao
interface CustomerReviewDao {
    /** The inbox of both stores, newest first. */
    @Query("SELECT * FROM customer_review ORDER BY created_date DESC, review_id LIMIT :limit")
    fun observeNewest(limit: Int): Flow<List<CustomerReviewEntity>>

    @Query(
        "SELECT * FROM customer_review WHERE account_id = :accountId AND app_ref = :appRef " +
            "ORDER BY created_date DESC, review_id",
    )
    fun observe(accountId: String, appRef: String): Flow<List<CustomerReviewEntity>>

    @Query("SELECT review_id FROM customer_review WHERE account_id = :accountId AND app_ref = :appRef")
    suspend fun ids(accountId: String, appRef: String): List<String>

    @Query("SELECT * FROM customer_review WHERE account_id = :accountId AND app_ref = :appRef AND review_id = :reviewId")
    suspend fun find(accountId: String, appRef: String, reviewId: String): CustomerReviewEntity?

    @Upsert
    suspend fun save(reviews: List<CustomerReviewEntity>)

    @Query("DELETE FROM customer_review WHERE account_id = :accountId AND app_ref = :appRef")
    suspend fun delete(accountId: String, appRef: String)

    @Transaction
    suspend fun replace(accountId: String, appRef: String, reviews: List<CustomerReviewEntity>) {
        delete(accountId, appRef)
        save(reviews)
    }
}

@Dao
interface PlayAppDao {
    @Query("SELECT * FROM play_app ORDER BY COALESCE(title, package_name) COLLATE NOCASE, account_id")
    fun observeAll(): Flow<List<PlayAppEntity>>

    @Query("SELECT * FROM play_app WHERE account_id = :accountId ORDER BY COALESCE(title, package_name) COLLATE NOCASE")
    fun observe(accountId: String): Flow<List<PlayAppEntity>>

    @Query("SELECT * FROM play_app WHERE account_id = :accountId ORDER BY package_name")
    suspend fun apps(accountId: String): List<PlayAppEntity>

    @Upsert
    suspend fun save(apps: List<PlayAppEntity>)

    /** Apps the user added by hand are never removed by a sync. */
    @Query("DELETE FROM play_app WHERE account_id = :accountId AND is_manually_added = 0 AND package_name NOT IN (:packageNames)")
    suspend fun deleteListedExcept(accountId: String, packageNames: List<String>)

    @Query("DELETE FROM play_app WHERE account_id = :accountId AND package_name = :packageName")
    suspend fun delete(accountId: String, packageName: String)
}

@Dao
interface CampaignDao {
    @Query("SELECT * FROM fcm_campaign WHERE project_id = :projectId ORDER BY sent_at DESC, id")
    fun observe(projectId: String): Flow<List<FcmCampaignEntity>>

    @Upsert
    suspend fun save(campaign: FcmCampaignEntity)

    @Query("DELETE FROM fcm_campaign WHERE id = :id")
    suspend fun delete(id: String)
}
