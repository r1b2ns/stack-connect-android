package one.zerosixteen.stackconnect.core.database

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Transaction

/**
 * What belongs to one account, removed step by step so the deletion can tell how far it is. Deleting the account's row
 * takes with it whatever is left.
 */
@Dao
interface AccountCleanupDao {
    @Query("SELECT COUNT(*) FROM app WHERE account_id = :accountId")
    suspend fun appCount(accountId: String): Int

    @Query("SELECT COUNT(*) FROM app_store_version WHERE account_id = :accountId")
    suspend fun versionCount(accountId: String): Int

    @Query("SELECT COUNT(*) FROM play_app WHERE account_id = :accountId")
    suspend fun playAppCount(accountId: String): Int

    @Query("SELECT * FROM code_repository WHERE account_id = :accountId ORDER BY position")
    suspend fun repositories(accountId: String): List<CodeRepositoryEntity>

    @Query("DELETE FROM app WHERE account_id = :accountId")
    suspend fun deleteApps(accountId: String)

    @Query("DELETE FROM app_store_version WHERE account_id = :accountId")
    suspend fun deleteVersions(accountId: String)

    @Query("DELETE FROM version_build WHERE account_id = :accountId")
    suspend fun deleteBuilds(accountId: String)

    @Query("DELETE FROM phased_release WHERE account_id = :accountId")
    suspend fun deletePhasedReleases(accountId: String)

    @Query("DELETE FROM play_app WHERE account_id = :accountId")
    suspend fun deletePlayApps(accountId: String)

    @Query("DELETE FROM code_repository WHERE account_id = :accountId")
    suspend fun deleteRepositories(accountId: String)

    @Transaction
    suspend fun deleteItems(accountId: String) {
        deletePhasedReleases(accountId)
        deleteBuilds(accountId)
        deleteVersions(accountId)
        deleteApps(accountId)
        deletePlayApps(accountId)
        deleteRepositories(accountId)
    }

    @Query("DELETE FROM reply_template WHERE account_id = :accountId")
    suspend fun deleteReplyTemplates(accountId: String)

    @Query("DELETE FROM customer_review WHERE account_id = :accountId")
    suspend fun deleteReviews(accountId: String)

    @Query("DELETE FROM cache_blob WHERE account_id = :accountId")
    suspend fun deleteCacheBlobs(accountId: String)

    @Query("DELETE FROM record_annotation WHERE account_id = :accountId")
    suspend fun deleteAnnotations(accountId: String)

    @Query("DELETE FROM code_review_draft WHERE account_id = :accountId")
    suspend fun deleteReviewDrafts(accountId: String)

    @Query("DELETE FROM code_review_viewed WHERE account_id = :accountId")
    suspend fun deleteViewedFiles(accountId: String)

    @Query("DELETE FROM revenue_event WHERE account_id = :accountId")
    suspend fun deleteRevenueEvents(accountId: String)

    @Transaction
    suspend fun deleteCaches(accountId: String) {
        deleteReplyTemplates(accountId)
        deleteReviews(accountId)
        deleteCacheBlobs(accountId)
        deleteAnnotations(accountId)
        deleteReviewDrafts(accountId)
        deleteViewedFiles(accountId)
        deleteRevenueEvents(accountId)
    }

    /** The projects stay, also those left empty. @return how many links went. */
    @Query("DELETE FROM stack_project_item WHERE account_id = :accountId")
    suspend fun unlinkFromProjects(accountId: String): Int
}
