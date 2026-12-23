package one.zerosixteen.stackconnect.core.sync.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.database.AccountDao
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.database.CodeRepositoryDao
import one.zerosixteen.stackconnect.core.database.CodeRepositoryEntity
import one.zerosixteen.stackconnect.core.database.toEntity
import one.zerosixteen.stackconnect.core.database.toModel
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.CodeHostRepositorySnapshot
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeRepositorySummary
import one.zerosixteen.stackconnect.core.model.RecordAnnotation
import one.zerosixteen.stackconnect.core.model.RecordStorageKey
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostConnections
import one.zerosixteen.stackconnect.core.sync.code.CodeHostSyncRules
import one.zerosixteen.stackconnect.core.sync.code.CodeRepositoryList
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** A repository, the account it was read with, what its row shows and what the user marked. */
data class CodeRepositoryItem(
    val accountId: String,
    val repository: CodeRepository,
    /** `null` until [CodeRepositoryRepository.loadSummary]. */
    val summary: CodeRepositorySummary? = null,
    val isFavorite: Boolean = false,
    val isArchived: Boolean = false,
)

/** What a feature created on the host for one repository, like its push webhook. Bind one per kind. */
fun interface CodeRepositoryHooks {
    /** The user stopped importing it. Best effort: never throws. */
    suspend fun remove(account: AccountModel, repository: CodeRepository)
}

class CodeRepositoryDependencies(
    val dao: CodeRepositoryDao,
    val accounts: AccountDao,
    val list: CodeRepositoryList,
    val caches: CacheStore,
    val connections: CodeHostConnections,
    val annotations: AppAnnotations,
    val hooks: List<CodeRepositoryHooks>,
    /** The sync after a change of what is imported: the watched repositories are others. */
    val syncAgain: () -> Unit,
    val clock: Clock,
)

/** The repositories of the code host accounts, as last read. Observe first, then refresh. */
@Suppress("TooManyFunctions")
class CodeRepositoryRepository(private val dependencies: CodeRepositoryDependencies) {
    private val dao = dependencies.dao
    private val caches = dependencies.caches
    private val list = dependencies.list
    private val summaryPermits = Semaphore(SUMMARIES_AT_ONCE)
    private val pauses = ConcurrentHashMap<String, Instant>()

    /** In the order of the host, the most recently active first. Archived ones included. */
    fun observe(accountId: String): Flow<List<CodeRepositoryItem>> = combine(
        dao.observe(accountId),
        caches.observe(CacheTypes.codeRepositorySummaries, CacheIds.codeRepositorySummaries(accountId)),
        dependencies.annotations.observe(RecordStorageKey.CODE_REPOSITORY),
    ) { rows, summaries, own -> rows.map { it.toItem(summaries.orEmpty(), own) } }

    /** Every account. */
    fun observeAll(): Flow<List<CodeRepositoryItem>> = combine(
        dao.observeAll(),
        caches.observeAll(CacheTypes.codeRepositorySummaries),
        dependencies.annotations.observe(RecordStorageKey.CODE_REPOSITORY),
    ) { rows, summaries, own ->
        // Two accounts can have the same repository: whoever read it last knows best.
        val newest = summaries.flatMap { it.entries }.sortedBy { it.value.loadedAt }.associate { it.key to it.value }
        rows.map { it.toItem(newest, own) }
    }

    /** What the user marked, by repository id: also of repositories that are not imported, which [observe] leaves out. */
    fun observeMarks(accountId: String): Flow<Map<String, RecordAnnotation>> =
        dependencies.annotations.observe(RecordStorageKey.CODE_REPOSITORY).map { all ->
            all.values.filter { it.accountId == accountId }.associateBy { it.recordId.removePrefix(AppAnnotations.recordId(accountId, "")) }
        }

    /** What the sync keeps of the repositories it watches, for Now and the widgets. */
    fun observeSnapshots(): Flow<List<CodeHostRepositorySnapshot>> = caches.observeAll(CacheTypes.codeHostRepository)

    /** `null` until the list was read once: an empty list then is not an empty account. */
    suspend fun fetchedAt(accountId: String): Instant? = list.fetchedAt(accountId)

    suspend fun refresh(account: AccountModel): Outcome<List<CodeRepository>> = storageOutcome {
        list.refresh(account, dependencies.connections.codeHost(account.id).getOrThrow()).getOrThrow()
    }

    /**
     * The latest run and the open pull requests of a row, a few rows at a time. What was read in the last ten minutes is
     * answered as it is, unless [isForced]. After a rate limit the host is not asked again before it allows it.
     */
    suspend fun loadSummary(accountId: String, repository: CodeRepository, isForced: Boolean = false): Outcome<CodeRepositorySummary> =
        storageOutcome {
            val stored = list.summary(accountId, repository.id)
            if (stored != null && !isForced && dependencies.clock.now() - stored.loadedAt < summaryMaxAge) return@storageOutcome stored
            summaryPermits.withPermit { readSummary(accountId, repository, stored) }
        }

    private suspend fun readSummary(accountId: String, repository: CodeRepository, stored: CodeRepositorySummary?): CodeRepositorySummary {
        val now = dependencies.clock.now()
        pauses[accountId]?.let { until -> if (until > now) throw AppError.RateLimited(until - now) }
        val connection = dependencies.connections.codeHost(accountId).getOrThrow()
        val run = part(accountId) { connection.pipelines.latestRun(repository) }
        val count = part(accountId) { connection.pullRequests.openCount(repository) }.getOrNull()
        val summary = CodeRepositorySummary(
            latestRun = if (run is Outcome.Success) run.value else stored?.latestRun,
            openPullRequestCount = count?.count ?: stored?.openPullRequestCount,
            loadedAt = now,
            openPullRequestCountIsLowerBound = count?.isLowerBound ?: stored?.openPullRequestCountIsLowerBound,
        )
        list.changeSummary(accountId, repository.id) { summary }
        return summary
    }

    private suspend fun <T> part(accountId: String, read: suspend () -> Outcome<T>): Outcome<T> {
        val answer = read()
        if (answer is Outcome.Failure && CodeHostSyncRules.failsAccount(answer.error)) {
            (answer.error as? AppError.RateLimited)?.let {
                pauses[accountId] = dependencies.clock.now() + (it.retryAfter ?: defaultPause)
            }
            throw answer.error
        }
        return answer
    }

    /** One pull request less, without asking the host. "100+" stays: how many there are is not known. */
    suspend fun recordMerge(accountId: String, repositoryId: String): Outcome<Unit> = storageOutcome {
        list.changeSummary(accountId, repositoryId) { summary ->
            val count = summary?.openPullRequestCount?.takeIf { summary.openPullRequestCountIsLowerBound != true }
            count?.let { summary.copy(openPullRequestCount = (it - 1).coerceAtLeast(0)) } ?: summary
        }
    }

    suspend fun setFavorite(accountId: String, repositoryId: String, isFavorite: Boolean): Outcome<Boolean> = storageOutcome {
        dependencies.annotations.change(accountId, repositoryId, RecordStorageKey.CODE_REPOSITORY) { it.copy(isFavorite = isFavorite) }
    }

    suspend fun setArchived(accountId: String, repositoryId: String, isArchived: Boolean): Outcome<Boolean> = storageOutcome {
        dependencies.annotations.change(accountId, repositoryId, RecordStorageKey.CODE_REPOSITORY) { it.copy(isArchived = isArchived) }
    }

    /** Everything the token reaches, imported or not. Nothing is stored. */
    suspend fun reachable(accountId: String): Outcome<List<CodeRepository>> = storageOutcome {
        dependencies.connections
            .codeHost(accountId)
            .getOrThrow()
            .repositories
            .list()
            .getOrThrow()
    }

    /** [reachable] is what [reachable] answered. */
    suspend fun import(accountId: String, repository: CodeRepository, reachable: List<CodeRepository>): Outcome<Unit> = storageOutcome {
        val account = account(accountId)
        save(account.copy(appsBundles = CodeRepositoryScope.importing(repository.fullPath, account.appsBundles, reachable)))
        list.add(accountId, repository)
        dependencies.syncAgain()
    }

    /**
     * `Validation` with [LAST_REPOSITORY] when no other is imported. What the user marked stays, so importing it again
     * brings it back.
     */
    suspend fun stopImporting(accountId: String, repository: CodeRepository): Outcome<Unit> = storageOutcome {
        val account = account(accountId)
        val all = if (account.appsBundles.isNullOrEmpty()) allOf(accountId) else emptyList()
        val scope = CodeRepositoryScope.removing(repository.fullPath, account.appsBundles, all)
            ?: throw AppError.Validation(LAST_REPOSITORY)
        val changed = account.copy(appsBundles = scope)
        save(changed)
        list.remove(accountId, repository.id)
        deleteSnapshot(accountId, repository.id)
        dependencies.hooks.forEach { it.remove(changed, repository) }
        dependencies.syncAgain()
    }

    /** Without a connection the stored list stands for everything: with no scope, it is everything as last read. */
    private suspend fun allOf(accountId: String): List<CodeRepository> = when (val answer = reachable(accountId)) {
        is Outcome.Success -> answer.value
        is Outcome.Failure -> list.stored(accountId).ifEmpty { throw answer.error }
    }

    /**
     * The repository as the host has it after a change of its settings. After a rename everything kept under the old path
     * moves to the new one.
     */
    suspend fun repositoryChanged(accountId: String, previous: CodeRepository, current: CodeRepository): Outcome<Unit> = storageOutcome {
        list.change(accountId, previous.id, current)
        if (previous.id == current.id) return@storageOutcome
        val account = account(accountId)
        account.appsBundles?.let { scope ->
            save(account.copy(appsBundles = scope.map { if (it == previous.fullPath) current.fullPath else it }.sorted()))
        }
        val own = dependencies.annotations.all(RecordStorageKey.CODE_REPOSITORY)[AppAnnotations.recordId(accountId, previous.id)]
        if (own != null) {
            dependencies.annotations.change(accountId, current.id, RecordStorageKey.CODE_REPOSITORY) {
                it.copy(isFavorite = own.isFavorite, isArchived = own.isArchived)
            }
        }
        deleteSnapshot(accountId, previous.id)
        dependencies.syncAgain()
    }

    private suspend fun deleteSnapshot(accountId: String, repositoryId: String) =
        caches.delete(CacheTypes.codeHostRepository, CacheIds.codeHostRepository(accountId, repositoryId))

    private suspend fun account(id: String): AccountModel = dependencies.accounts.find(id)?.toModel() ?: throw AppError.NotFound()

    private suspend fun save(account: AccountModel) = dependencies.accounts.save(account.toEntity())

    companion object {
        /** The `field` of the failure of [stopImporting]. */
        const val LAST_REPOSITORY = "lastRepository"
        private const val SUMMARIES_AT_ONCE = 4
        private val summaryMaxAge = 10.minutes
        private val defaultPause = 15.minutes
    }
}

private fun CodeRepositoryEntity.toItem(
    summaries: Map<String, CodeRepositorySummary>,
    annotations: Map<String, RecordAnnotation>,
): CodeRepositoryItem {
    val own = annotations[AppAnnotations.recordId(accountId, repositoryId)]
    return CodeRepositoryItem(accountId, toModel(), summaries[repositoryId], own?.isFavorite == true, own?.isArchived == true)
}
