package one.zerosixteen.stackconnect.core.sync.code

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.map
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.database.CodeRepositoryDao
import one.zerosixteen.stackconnect.core.database.CodeRepositoryEntity
import one.zerosixteen.stackconnect.core.database.toEntity
import one.zerosixteen.stackconnect.core.database.toModel
import one.zerosixteen.stackconnect.core.database.unlessAccountIsGone
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeRepositoryListState
import one.zerosixteen.stackconnect.core.model.CodeRepositorySummary
import one.zerosixteen.stackconnect.core.model.allowsApp
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostConnection
import one.zerosixteen.stackconnect.core.providers.codehosts.codeRepositoryIdsMatch
import kotlin.time.Clock
import kotlin.time.Instant

/** The stored repositories of the accounts and what their rows show. The sync and the screens change them here only. */
class CodeRepositoryList(private val dao: CodeRepositoryDao, private val caches: CacheStore, private val clock: Clock) {
    // Rows load their extras side by side, and all of them are in one record.
    private val changes = Mutex()

    suspend fun stored(accountId: String): List<CodeRepository> = dao.observe(accountId).first().map(CodeRepositoryEntity::toModel)

    /** `null` until the list was read once. */
    suspend fun fetchedAt(accountId: String): Instant? =
        caches.find(CacheTypes.codeRepositoryList, CacheIds.codeRepositoryList(accountId))?.fetchedAt

    /** Reads the list of the host and keeps what the account may show. */
    suspend fun refresh(account: AccountModel, connection: CodeHostConnection): Outcome<List<CodeRepository>> =
        connection.repositories.list().map { all ->
            all.filter { account.allowsApp(it.fullPath) }.also { save(account.id, it) }
        }

    private suspend fun save(accountId: String, repositories: List<CodeRepository>) = changes.withLock {
        val isSaved = replace(accountId, repositories)
        if (!isSaved) return@withLock
        val ids = repositories.mapTo(mutableSetOf()) { it.id }
        val summaries = summaries(accountId)
        if (!ids.containsAll(summaries.keys)) saveSummaries(accountId, summaries.filterKeys { it in ids })
        val id = CacheIds.codeRepositoryList(accountId)
        caches.save(CacheTypes.codeRepositoryList, id, CodeRepositoryListState(clock.now()), accountId)
    }

    private suspend fun replace(accountId: String, repositories: List<CodeRepository>): Boolean = unlessAccountIsGone {
        dao.replace(accountId, repositories.distinctBy { it.id }.mapIndexed { index, entry -> entry.toEntity(accountId, entry.id, index) })
    }

    suspend fun add(accountId: String, repository: CodeRepository) = changes.withLock {
        val stored = stored(accountId)
        if (stored.none { codeRepositoryIdsMatch(it.id, repository.id) }) replace(accountId, stored + repository)
    }

    suspend fun remove(accountId: String, repositoryId: String) = changes.withLock {
        replace(accountId, stored(accountId).filterNot { codeRepositoryIdsMatch(it.id, repositoryId) })
        saveSummaries(accountId, summaries(accountId) - repositoryId)
    }

    /** The repository was renamed, or its settings changed what a row shows. */
    suspend fun change(accountId: String, repositoryId: String, repository: CodeRepository) = changes.withLock {
        replace(accountId, stored(accountId).map { if (codeRepositoryIdsMatch(it.id, repositoryId)) repository else it })
        val summaries = summaries(accountId)
        if (repository.id != repositoryId) {
            summaries[repositoryId]?.let { saveSummaries(accountId, summaries - repositoryId + (repository.id to it)) }
        }
    }

    suspend fun summary(accountId: String, repositoryId: String): CodeRepositorySummary? = summaries(accountId)[repositoryId]

    suspend fun changeSummary(accountId: String, repositoryId: String, change: (CodeRepositorySummary?) -> CodeRepositorySummary?) =
        changes.withLock {
            val summaries = summaries(accountId)
            val changed = change(summaries[repositoryId])
            saveSummaries(accountId, if (changed == null) summaries - repositoryId else summaries + (repositoryId to changed))
        }

    private suspend fun summaries(accountId: String): Map<String, CodeRepositorySummary> =
        caches.find(CacheTypes.codeRepositorySummaries, CacheIds.codeRepositorySummaries(accountId)).orEmpty()

    private suspend fun saveSummaries(accountId: String, summaries: Map<String, CodeRepositorySummary>) =
        caches.save(CacheTypes.codeRepositorySummaries, CacheIds.codeRepositorySummaries(accountId), summaries, accountId)
}
