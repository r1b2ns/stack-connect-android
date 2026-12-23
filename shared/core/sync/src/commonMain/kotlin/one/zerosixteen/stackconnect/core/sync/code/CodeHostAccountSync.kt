package one.zerosixteen.stackconnect.core.sync.code

import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.CodeHostAccountSnapshot
import one.zerosixteen.stackconnect.core.model.CodeHostRepositorySnapshot
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.RecordStorageKey
import one.zerosixteen.stackconnect.core.model.codeHost
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostConnection
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostConnections
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostRules
import one.zerosixteen.stackconnect.core.providers.errorCategory
import one.zerosixteen.stackconnect.core.sync.AccountRecords
import one.zerosixteen.stackconnect.core.sync.AccountSync
import one.zerosixteen.stackconnect.core.sync.SyncChange
import one.zerosixteen.stackconnect.core.sync.SyncMode
import one.zerosixteen.stackconnect.core.sync.data.AppAnnotations
import one.zerosixteen.stackconnect.core.sync.mapAtMost
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class CodeHostSyncDependencies(
    val connections: CodeHostConnections,
    val rules: CodeHostRules,
    val list: CodeRepositoryList,
    val annotations: AppAnnotations,
    val caches: CacheStore,
    val records: AccountRecords,
    val clock: Clock,
)

/**
 * What Now shows of a code host account: the runs of the last day, the open pull requests, the tags, the comments and the
 * activity of its favorite and most recently active repositories.
 *
 * What fails for one repository keeps what was stored. What fails for the whole account ends the sync and leaves the
 * snapshots as they were; when the host asks to slow down, nothing is asked until it allows it again.
 */
class CodeHostAccountSync(private val dependencies: CodeHostSyncDependencies) : AccountSync {
    override fun supports(provider: ProviderType) = provider.codeHost != null

    override suspend fun sync(account: AccountModel, mode: SyncMode): SyncChange {
        val caches = dependencies.caches
        val now = dependencies.clock.now()
        val id = CacheIds.codeHostAccount(account.id)
        val stored = caches.find(CacheTypes.codeHostAccount, id) ?: CodeHostAccountSnapshot(account.id)
        val pause = stored.rateLimitedUntil
        if (pause != null && pause > now) {
            // What the account says about its last sync, the limit, is still true.
            log.i { "A ${account.providerType.raw} account waits for its limit" }
            return SyncChange.failed(account.id, AppError.RateLimited().errorCategory)
        }
        return try {
            val connection = dependencies.connections.codeHost(account.id).getOrThrow()
            val snapshot = AccountRun(account, connection, now).run(stored)
            caches.save(CacheTypes.codeHostAccount, id, snapshot, account.id)
            dependencies.records.succeeded(account, snapshot.watchedRepositoryIds.size)
            SyncChange()
        } catch (error: AppError.RateLimited) {
            val until = now + (error.retryAfter ?: defaultPause).coerceAtLeast(shortestPause)
            caches.save(CacheTypes.codeHostAccount, id, stored.copy(rateLimitedUntil = until), account.id)
            failed(account, error)
        } catch (error: AppError) {
            failed(account, error)
        }
    }

    private suspend fun failed(account: AccountModel, error: AppError): SyncChange {
        log.w { "A ${account.providerType.raw} account failed: ${error::class.simpleName}" }
        return dependencies.records.failed(account, error)
    }

    private inner class AccountRun(
        private val account: AccountModel,
        private val connection: CodeHostConnection,
        private val now: Instant,
    ) {
        private val caches = dependencies.caches

        suspend fun run(stored: CodeHostAccountSnapshot): CodeHostAccountSnapshot {
            val watched = watched(repositories())
            val userAge = stored.userFetchedAt?.let { now - it }
            val isUserFresh = stored.user != null && userAge != null && userAge <= userMaxAge
            val user = if (isUserFresh) stored.user else connection.currentUser().getOrThrow()

            // In groups, so that a limit stops what was not asked yet.
            val snapshots = watched
                .chunked(REPOSITORIES_AT_ONCE)
                .flatMap { group -> group.mapAtMost(REPOSITORIES_AT_ONCE, ::read).map { it.getOrThrow() } }
            withProgress(snapshots).forEach { save(it) }
            deleteOthers(watched)
            return CodeHostAccountSnapshot(
                accountId = account.id,
                user = user,
                userFetchedAt = if (isUserFresh) stored.userFetchedAt else now,
                watchedRepositoryIds = watched.map { it.id },
                syncedAt = now,
            )
        }

        private suspend fun repositories(): List<CodeRepository> {
            val fetchedAt = dependencies.list.fetchedAt(account.id)
            return if (fetchedAt != null && now - fetchedAt < listMaxAge) {
                dependencies.list.stored(account.id)
            } else {
                dependencies.list.refresh(account, connection).getOrThrow()
            }
        }

        private suspend fun watched(repositories: List<CodeRepository>): List<CodeRepository> {
            val own = dependencies.annotations.all(RecordStorageKey.CODE_REPOSITORY)
            val (favorites, archived) = listOf(own.filterValues { it.isFavorite }, own.filterValues { it.isArchived }).map { marked ->
                repositories.map { it.id }.filterTo(mutableSetOf()) { AppAnnotations.recordId(account.id, it) in marked }
            }
            return CodeHostSyncRules.watched(repositories, favorites, archived)
        }

        private suspend fun read(repository: CodeRepository): Outcome<CodeHostRepositorySnapshot> {
            val previous = caches.find(CacheTypes.codeHostRepository, CacheIds.codeHostRepository(account.id, repository.id))
            return try {
                Outcome.Success(read(repository, previous))
            } catch (error: AppError) {
                Outcome.Failure(error)
            }
        }

        private suspend fun read(repository: CodeRepository, previous: CodeHostRepositorySnapshot?): CodeHostRepositorySnapshot {
            val runs = part { connection.pipelines.recentRuns(repository, now - runWindow) } ?: previous?.runs.orEmpty()
            val pullRequests = part { connection.pullRequests.open(repository) } ?: previous?.pullRequests.orEmpty()
            val tags = part { connection.history.tags(repository, withDetails = false) }?.take(TAGS) ?: previous?.tags.orEmpty()
            val comments = part {
                val since = CodeHostSyncRules.activitySince(previous?.commentsFetchedAt, now)
                connection.pullRequests.commentsSince(repository, since, pullRequests)
            }
            val events = part {
                connection.feed.repositoryActivity(repository, CodeHostSyncRules.activitySince(previous?.eventsFetchedAt, now))
            }
            // A merged one left the open list, so the stored ones can name it.
            val known = pullRequests + previous?.pullRequests.orEmpty()
            val allEvents = events?.let { fresh ->
                CodeHostSyncRules.merged(fresh, previous?.events.orEmpty(), { it.id }, { it.date })
            } ?: previous?.events
            return CodeHostRepositorySnapshot(
                accountId = account.id,
                repository = repository,
                runs = runs.sortedByDescending { it.startedAt ?: Instant.DISTANT_PAST },
                pullRequests = pullRequests,
                tags = tags,
                tagsFirstSeenAt = CodeHostSyncRules.tagsFirstSeen(tags, previous, now),
                fetchedAt = now,
                comments = comments?.let { fresh ->
                    CodeHostSyncRules.merged(fresh, previous?.comments.orEmpty(), { it.id }, { it.createdAt })
                } ?: previous?.comments,
                commentsFetchedAt = if (comments == null) previous?.commentsFetchedAt else now,
                events = allEvents?.let { CodeHostSyncRules.withTitles(it, known) },
                eventsFetchedAt = if (events == null) previous?.eventsFetchedAt else now,
                runProgress = CodeHostSyncRules.keptProgress(previous?.runProgress, runs),
            )
        }

        /** `null` when only this part failed: a token without access to CI, a repository that is gone. */
        private suspend fun <T : Any> part(read: suspend () -> Outcome<T>): T? = when (val answer = read()) {
            is Outcome.Success -> answer.value
            is Outcome.Failure -> if (CodeHostSyncRules.failsAccount(answer.error)) throw answer.error else null
        }

        /** Failing here costs nothing: the run is shown without its stages, or with those of before. */
        private suspend fun withProgress(snapshots: List<CodeHostRepositorySnapshot>): List<CodeHostRepositorySnapshot> {
            val result = snapshots.toMutableList()
            for ((index, run) in CodeHostSyncRules.runsToFollow(snapshots)) {
                when (val jobs = connection.pipelines.jobs(result[index].repository, run)) {
                    is Outcome.Success -> {
                        val progress = dependencies.rules.runProgress(run, jobs.value, now)
                        result[index] = result[index].copy(runProgress = result[index].runProgress.orEmpty() + (run.id to progress))
                    }

                    is Outcome.Failure -> {
                        if (CodeHostSyncRules.failsAccount(jobs.error)) break
                    }
                }
            }
            return result
        }

        private suspend fun save(snapshot: CodeHostRepositorySnapshot) {
            val id = CacheIds.codeHostRepository(account.id, snapshot.repository.id)
            caches.save(CacheTypes.codeHostRepository, id, snapshot, account.id)
        }

        private suspend fun deleteOthers(watched: List<CodeRepository>) {
            val ids = watched.mapTo(mutableSetOf()) { it.id }
            caches
                .observeAll(CacheTypes.codeHostRepository)
                .first()
                .filter { it.accountId == account.id && it.repository.id !in ids }
                .forEach { caches.delete(CacheTypes.codeHostRepository, CacheIds.codeHostRepository(account.id, it.repository.id)) }
        }
    }

    private companion object {
        const val REPOSITORIES_AT_ONCE = 3
        const val TAGS = 100
        val runWindow = 24.hours
        val listMaxAge = 6.hours
        val userMaxAge = 24.hours
        val defaultPause = 15.minutes
        val shortestPause = 1.minutes
        val log = StackLog.tag("Sync")
    }
}
