package one.zerosixteen.stackconnect.core.sync.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.database.CodeReviewDao
import one.zerosixteen.stackconnect.core.database.toEntity
import one.zerosixteen.stackconnect.core.database.toModel
import one.zerosixteen.stackconnect.core.database.unlessAccountIsGone
import one.zerosixteen.stackconnect.core.database.viewedPaths
import one.zerosixteen.stackconnect.core.model.CodeReviewDraft
import one.zerosixteen.stackconnect.core.model.CodeReviewDraftComment
import one.zerosixteen.stackconnect.core.model.CodeReviewLinePosition
import one.zerosixteen.stackconnect.core.model.PullRequestCommentsReadState
import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/** One pull request of one account. [repositoryId] is `CodeRepository.id`. */
data class CodePullRequestKey(val accountId: String, val repositoryId: String, val number: Int)

/** What the user did on a pull request and the host does not know: the pending review, the files viewed, the last visit. */
class CodeReviewRepository(private val dao: CodeReviewDao, private val caches: CacheStore, private val clock: Clock) {
    // A comment and the summary can change at the same time, and both are in one row.
    private val changes = Mutex()

    /** Without comments and with an empty summary there is no pending review. */
    fun observeDraft(key: CodePullRequestKey): Flow<CodeReviewDraft> =
        dao.observeDraft(key.accountId, key.repositoryId, key.number).map { it?.toModel() ?: CodeReviewDraft(summary = "") }

    /** @return the comment, to scroll to it or to change it. */
    @OptIn(ExperimentalUuidApi::class)
    suspend fun addComment(key: CodePullRequestKey, position: CodeReviewLinePosition, body: String): Outcome<CodeReviewDraftComment> =
        storageOutcome {
            CodeReviewDraftComment(Uuid.random().toString(), position, body, clock.now()).also { comment ->
                change(key) { it.copy(comments = it.comments + comment) }
            }
        }

    suspend fun updateComment(key: CodePullRequestKey, id: String, body: String): Outcome<Unit> = storageOutcome {
        change(key) { draft -> draft.copy(comments = draft.comments.map { if (it.id == id) it.copy(body = body) else it }) }
    }

    suspend fun removeComment(key: CodePullRequestKey, id: String): Outcome<Unit> = storageOutcome {
        change(key) { draft -> draft.copy(comments = draft.comments.filterNot { it.id == id }) }
    }

    suspend fun setSummary(key: CodePullRequestKey, summary: String): Outcome<Unit> = storageOutcome {
        change(key) { it.copy(summary = summary) }
    }

    /** After the review was sent, or when the user drops it. */
    suspend fun clearDraft(key: CodePullRequestKey): Outcome<Unit> = storageOutcome { change(key) { CodeReviewDraft(summary = "") } }

    private suspend fun change(key: CodePullRequestKey, change: (CodeReviewDraft) -> CodeReviewDraft) = changes.withLock {
        val draft = change(observeDraft(key).first())
        if (draft.comments.isEmpty() && draft.summary.isEmpty()) {
            dao.deleteDraft(key.accountId, key.repositoryId, key.number)
        } else {
            val row = draft.copy(updatedAt = clock.now()).toEntity(key.accountId, key.repositoryId, key.number)
            unlessAccountIsGone { dao.saveDraft(row) }
        }
    }

    /** Marks belong to the commit they were made at: a new push starts over. */
    fun observeViewed(key: CodePullRequestKey, headSha: String?): Flow<Set<String>> =
        dao.observeViewed(key.accountId, key.repositoryId, key.number).map { row ->
            row?.takeIf { it.headSha == headSha }?.viewedPaths().orEmpty()
        }

    suspend fun setViewed(key: CodePullRequestKey, headSha: String?, path: String, isViewed: Boolean): Outcome<Unit> = storageOutcome {
        val now = clock.now().toEpochMilliseconds()
        unlessAccountIsGone { dao.setViewed(key.accountId, key.repositoryId, key.number, headSha, path, isViewed, now) }
    }

    /** When the user last opened the conversation: what is newer is new. */
    suspend fun lastVisit(key: CodePullRequestKey): Outcome<Instant?> = storageOutcome { visits(key.accountId)[key.visitKey] }

    suspend fun recordVisit(key: CodePullRequestKey): Outcome<Unit> = storageOutcome {
        changes.withLock {
            val visits = visits(key.accountId) + (key.visitKey to clock.now())
            val newest = visits.entries
                .sortedByDescending { it.value }
                .take(MAX_VISITS)
                .associate { it.key to it.value }
            val id = CacheIds.pullRequestCommentsRead(key.accountId)
            caches.save(CacheTypes.pullRequestCommentsRead, id, PullRequestCommentsReadState(newest), key.accountId)
        }
    }

    private suspend fun visits(accountId: String): Map<String, Instant> =
        caches.find(CacheTypes.pullRequestCommentsRead, CacheIds.pullRequestCommentsRead(accountId))?.lastOpenedAt.orEmpty()

    private val CodePullRequestKey.visitKey: String get() = "$accountId.$repositoryId.$number"

    private companion object {
        const val MAX_VISITS = 200
    }
}
