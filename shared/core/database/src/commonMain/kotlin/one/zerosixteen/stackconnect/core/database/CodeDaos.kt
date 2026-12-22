package one.zerosixteen.stackconnect.core.database

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CodeRepositoryDao {
    @Query("SELECT * FROM code_repository WHERE account_id = :accountId ORDER BY position")
    fun observe(accountId: String): Flow<List<CodeRepositoryEntity>>

    @Query("SELECT * FROM code_repository ORDER BY account_id, position")
    fun observeAll(): Flow<List<CodeRepositoryEntity>>

    @Upsert
    suspend fun save(repositories: List<CodeRepositoryEntity>)

    @Query("DELETE FROM code_repository WHERE account_id = :accountId")
    suspend fun deleteAll(accountId: String)

    @Transaction
    suspend fun replace(accountId: String, repositories: List<CodeRepositoryEntity>) {
        deleteAll(accountId)
        save(repositories)
    }
}

/** Pending reviews and viewed files: what the user did and has not sent. */
@Dao
interface CodeReviewDao {
    @Query("SELECT * FROM code_review_draft WHERE account_id = :accountId AND repository_id = :repositoryId AND number = :number")
    fun observeDraft(accountId: String, repositoryId: String, number: Int): Flow<CodeReviewDraftEntity?>

    @Upsert
    suspend fun upsertDraft(draft: CodeReviewDraftEntity)

    @Query("DELETE FROM code_review_draft WHERE account_id = :accountId AND repository_id = :repositoryId AND number = :number")
    suspend fun deleteDraft(accountId: String, repositoryId: String, number: Int)

    @Query(
        "DELETE FROM code_review_draft WHERE rowid NOT IN " +
            "(SELECT rowid FROM code_review_draft ORDER BY updated_at DESC LIMIT :limit)",
    )
    suspend fun trimDrafts(limit: Int)

    @Transaction
    suspend fun saveDraft(draft: CodeReviewDraftEntity) {
        upsertDraft(draft)
        trimDrafts(MAX_DRAFTS)
    }

    @Query("SELECT * FROM code_review_viewed WHERE account_id = :accountId AND repository_id = :repositoryId AND number = :number")
    fun observeViewed(accountId: String, repositoryId: String, number: Int): Flow<CodeReviewViewedEntity?>

    @Query("SELECT * FROM code_review_viewed WHERE account_id = :accountId AND repository_id = :repositoryId AND number = :number")
    suspend fun viewed(accountId: String, repositoryId: String, number: Int): CodeReviewViewedEntity?

    @Upsert
    suspend fun upsertViewed(viewed: CodeReviewViewedEntity)

    @Query("DELETE FROM code_review_viewed WHERE account_id = :accountId AND repository_id = :repositoryId AND number = :number")
    suspend fun deleteViewed(accountId: String, repositoryId: String, number: Int)

    @Query(
        "DELETE FROM code_review_viewed WHERE rowid NOT IN " +
            "(SELECT rowid FROM code_review_viewed ORDER BY updated_at DESC LIMIT :limit)",
    )
    suspend fun trimViewed(limit: Int)

    /** Marks counted for the head they were made at: another [headSha] starts over. */
    @Transaction
    suspend fun setViewed(
        accountId: String,
        repositoryId: String,
        number: Int,
        headSha: String?,
        path: String,
        isViewed: Boolean,
        now: Long,
    ) {
        val current = viewed(accountId, repositoryId, number)?.takeIf { it.headSha == headSha }?.viewedPaths().orEmpty()
        val paths = if (isViewed) current + path else current - path
        if (paths.isEmpty()) {
            deleteViewed(accountId, repositoryId, number)
        } else {
            upsertViewed(CodeReviewViewedEntity(accountId, repositoryId, number, headSha, toJson(paths.sorted()), now))
            trimViewed(MAX_VIEWED)
        }
    }

    companion object {
        const val MAX_DRAFTS = 100
        const val MAX_VIEWED = 200
    }
}

fun CodeReviewViewedEntity.viewedPaths(): Set<String> = fromJson(paths)
