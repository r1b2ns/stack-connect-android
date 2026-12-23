package one.zerosixteen.stackconnect.core.sync

import androidx.sqlite.SQLiteException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsResult
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.durationBucket
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Connectivity
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.database.AccountDao
import one.zerosixteen.stackconnect.core.database.AccountEntity
import one.zerosixteen.stackconnect.core.database.toModel
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.providers.ServiceCategory
import one.zerosixteen.stackconnect.core.providers.category
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlin.time.TimeSource

class SyncDependencies(
    val accounts: AccountDao,
    val syncs: List<AccountSync>,
    val steps: List<PostSyncStep>,
    val notifications: SyncNotifications,
    val expiredSessions: ExpiredSessions,
    val connectivity: Connectivity,
    val analytics: AnalyticsTracker,
    val firstAppsLoaded: FirstAppsLoaded,
    val clock: Clock,
    val timeSource: TimeSource = TimeSource.Monotonic,
)

/**
 * Syncs every account, one run at a time. [scope] outlives the screens: a run goes on when the one that asked for it is
 * closed.
 */
class SyncService(private val dependencies: SyncDependencies, private val scope: CoroutineScope) {
    private val current = MutableStateFlow(SyncState())
    val state: StateFlow<SyncState> = current.asStateFlow()

    private val lock = Any()
    private var running: Running? = null
    private var followUp: Job? = null

    // Accounts that finish after the deadline of their run must not touch the state of the next one.
    private var generation = 0
    private var notifiesAnyway = false

    // Of the last full run that left nothing to try again. Not stored: a new process always syncs.
    private var freshSince: Instant? = null

    /**
     * Starts a run, or joins the one in progress. The job ends with the run. Without a connection nothing starts: the
     * offline banner already says why.
     */
    fun sync(request: SyncRequest = SyncRequest()): Job = synchronized(lock) {
        val run = running?.takeIf { it.job.isActive }
        when {
            run != null -> join(run, request)
            dependencies.connectivity.isOnline.value -> start(request)
            else -> Job().apply { complete() }
        }
    }

    /**
     * For the app coming to the front: syncs like [sync], but at most once every [FOREGROUND_INTERVAL]. Any full run
     * counts, whoever asked for it; one that failed, or a change that still waits for its sync, does not.
     */
    fun syncOnForeground(): Job = synchronized(lock) {
        // A clock that was set back must not hold the sync.
        val isFresh = freshSince?.let { dependencies.clock.now() - it in Duration.ZERO..<FOREGROUND_INTERVAL } == true
        if (isFresh) Job().apply { complete() } else sync()
    }

    /** Runs again after the run in progress, which may have missed what the caller just changed. */
    fun syncAgain(request: SyncRequest = SyncRequest(screen = null)): Job = synchronized(lock) {
        freshSince = null
        val run = running?.takeIf { it.job.isActive } ?: return sync(request)
        followUp ?: scope
            .launch(start = CoroutineStart.LAZY) {
                run.job.join()
                synchronized(lock) {
                    followUp = null
                    freshSince = null
                }
                sync(request).join()
            }.also {
                followUp = it
                it.start()
            }
    }

    private fun start(request: SyncRequest): Job {
        notifiesAnyway = false
        val job = scope.launch(start = CoroutineStart.LAZY) { run(request) }
        running = Running(job, isBounded = request.timeout != null)
        job.start()
        return job
    }

    /** A push that arrives during a sync without a deadline waits for it only as long as Android lets it. */
    private fun join(run: Running, request: SyncRequest): Job {
        val timeout = request.timeout
        if (timeout == null || run.isBounded) return run.job
        if (request.mode == SyncMode.LIGHTWEIGHT) notifiesAnyway = true
        return scope.launch {
            withTimeoutOrNull(timeout) { run.job.join() } ?: log.i { "The joined sync is still running at the deadline" }
        }
    }

    private suspend fun run(request: SyncRequest) {
        val start = dependencies.timeSource.markNow()
        val deadline = request.timeout?.let { Deadline(scope, it) }
        try {
            val outcome = runAccounts(request, deadline)
            dependencies.analytics.track(syncEvent(outcome, request, start.elapsedNow()))
        } finally {
            deadline?.cancel()
        }
    }

    private suspend fun runAccounts(request: SyncRequest, deadline: Deadline?): SyncOutcome {
        val run = synchronized(lock) { ++generation }
        current.update {
            it.copy(isSyncing = true, accountCount = 0, completedAccountCount = 0, lastRun = SyncState.LastRun(request.mode))
        }
        val accounts = try {
            accountsToSync(request.mode)
        } catch (error: SQLiteException) {
            log.e { "The accounts could not be read: ${error::class.simpleName}" }
            val lastRun = SyncState.LastRun(
                request.mode,
                error = AppError.Storage(error),
                errorCategory = AnalyticsErrorCategory.STORAGE,
            )
            current.update { it.copy(isSyncing = false, lastRun = lastRun) }
            return SyncOutcome(category = AnalyticsErrorCategory.STORAGE)
        }
        current.update { state ->
            state.copy(providers = accounts.associate { it.id to it.providerType }, accountCount = accounts.size)
        }
        val result = collect(accounts.map { Leg(it, request.mode, run) }, deadline)
        finish(request, accounts, result)
        followUp(request, result, deadline)
        return SyncOutcome(accounts.size, result.changes.failures.size + result.unfinished.size, result.changes.dominantFailure)
    }

    private suspend fun accountsToSync(mode: SyncMode): List<AccountModel> = dependencies.accounts
        .all()
        .map(AccountEntity::toModel)
        .filter { account -> dependencies.syncs.any { it.supports(account.providerType) } }
        .filter { mode == SyncMode.FULL || !dependencies.expiredSessions.isExpired(it) }

    private fun finish(request: SyncRequest, accounts: List<AccountModel>, result: Collected) {
        val stores = accounts.filter { it.providerType.category == ServiceCategory.STORES }.mapTo(mutableSetOf()) { it.id }
        val unfinished = result.unfinished.toSet()
        if (unfinished.isNotEmpty()) {
            synchronized(lock) { generation++ }
            log.w { "Deadline reached with ${unfinished.size} of ${accounts.size} accounts unfinished" }
        }
        val now = dependencies.clock.now()
        // The background asks for less than the screens show.
        if (request.mode == SyncMode.FULL && unfinished.isEmpty() && !result.changes.isWorthRetrying) {
            synchronized(lock) { freshSince = now }
        }
        current.update { state ->
            state.copy(
                isSyncing = false,
                accountsInProgress = state.accountsInProgress - unfinished,
                lastSyncedAt = now,
                lastRun = SyncState.LastRun(
                    mode = request.mode,
                    accountCount = stores.size,
                    failedAccountCount = result.changes.failures.keys
                        .count { it in stores },
                    unfinishedAccountCount = unfinished.count { it in stores },
                    hasTimedOut = unfinished.isNotEmpty(),
                    errorCategory = result.changes.dominantFailure,
                ),
            )
        }
        log.i { "Synced ${accounts.size} accounts, ${result.changes.failures.size} failed (${request.mode})" }
    }

    /** Accounts run beside this coroutine, not inside it: one that ignores being cancelled must not hold the run. */
    private suspend fun collect(legs: List<Leg>, deadline: Deadline?): Collected {
        val finished = Channel<Pair<Leg, SyncChange>>(Channel.UNLIMITED)
        val permits = Semaphore(ACCOUNTS_AT_ONCE)
        val jobs = legs.associateWith { leg ->
            scope.launch {
                val change = permits.withPermit { leg.run() }
                finished.trySend(leg to change)
            }
        }
        var changes = SyncChange()
        val pending = legs.toMutableSet()
        try {
            while (pending.isNotEmpty()) {
                val (leg, change) = select<Pair<Leg, SyncChange>?> {
                    finished.onReceive { it }
                    deadline?.onPassed { null }
                } ?: break
                changes += change
                pending -= leg
            }
        } finally {
            pending.forEach { jobs[it]?.cancel() }
        }
        return Collected(changes, pending.map { it.account.id })
    }

    private suspend fun followUp(request: SyncRequest, result: Collected, deadline: Deadline?) {
        result.changes.loadedApps
            .firstOrNull { it.count > 0 }
            ?.let { dependencies.firstAppsLoaded.record(it, AnalyticsScreen.HOME) }
        if (deadline == null) {
            PostSyncPhase.entries.forEach { phase -> stepsOf(phase).forEach { it.runSafely(request.mode, result.changes) } }
            if (request.mode == SyncMode.LIGHTWEIGHT || synchronized(lock) { notifiesAnyway }) notify(result.changes)
        } else {
            // Android may stop the process soon: first what the user would miss.
            if (request.mode == SyncMode.LIGHTWEIGHT) notify(result.changes)
            boundedPhases.flatMap(::stepsOf).forEach { step ->
                if (result.unfinished.isNotEmpty() || deadline.hasPassed) return@forEach
                val job = scope.launch { step.runSafely(request.mode, result.changes) }
                select {
                    job.onJoin { }
                    deadline.onPassed { job.cancel() }
                }
            }
        }
    }

    private fun stepsOf(phase: PostSyncPhase) = dependencies.steps.filter { it.phase == phase }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun PostSyncStep.runSafely(mode: SyncMode, changes: SyncChange) = try {
        run(mode, changes)
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (error: Exception) {
        // The class only: a message can hold an address or a part of an answer.
        log.e { "The step $phase failed: ${error::class.simpleName}" }
    }

    private suspend fun notify(changes: SyncChange) = with(dependencies.notifications) {
        val news = changes.copy(statusChanges = withoutPushed(changes.statusChanges))
        if (news.hasNews) show(news)
    }

    private inner class Leg(val account: AccountModel, private val mode: SyncMode, private val run: Int) {
        suspend fun run(): SyncChange {
            report { it.copy(accountsInProgress = it.accountsInProgress + account.id) }
            val change = syncSafely()
            report {
                it.copy(
                    accountsInProgress = it.accountsInProgress - account.id,
                    completedAccountCount = it.completedAccountCount + 1,
                )
            }
            return change
        }

        private fun report(change: (SyncState) -> SyncState) = synchronized(lock) { if (run == generation) current.update(change) }

        @Suppress("TooGenericExceptionCaught")
        private suspend fun syncSafely(): SyncChange = try {
            dependencies.syncs.first { it.supports(account.providerType) }.sync(account, mode)
        } catch (cancellation: CancellationException) {
            // A timeout inside the account's work is its failure; the end of this coroutine is not.
            currentCoroutineContext().ensureActive()
            log.w { "An account of ${account.providerType.raw} stopped by itself: ${cancellation::class.simpleName}" }
            SyncChange.failed(account.id)
        } catch (error: Exception) {
            log.e { "An account of ${account.providerType.raw} failed: ${error::class.simpleName}" }
            SyncChange.failed(account.id)
        }
    }

    private class Running(val job: Job, val isBounded: Boolean)

    private class Collected(val changes: SyncChange, val unfinished: List<String>)

    companion object {
        val FOREGROUND_INTERVAL = 5.minutes

        /** iOS has no limit. */
        private const val ACCOUNTS_AT_ONCE = 4
        private val boundedPhases = listOf(PostSyncPhase.WIDGETS, PostSyncPhase.DELIVERIES, PostSyncPhase.PUSH, PostSyncPhase.WIDGET_ICONS)
        private val log = StackLog.tag("Sync")

        /** Only the user can repair these, in the account, and saving the account syncs it. */
        private val lostAccess = setOf(
            AnalyticsErrorCategory.INVALID_CREDENTIALS,
            AnalyticsErrorCategory.FORBIDDEN,
            AnalyticsErrorCategory.SCOPE_DENIED,
        )

        private val SyncChange.isWorthRetrying: Boolean get() = failures.values.any { it !in lostAccess }
    }
}

private class Deadline(scope: CoroutineScope, timeout: Duration) {
    private val timer = scope.launch { delay(timeout) }

    val hasPassed: Boolean get() = timer.isCompleted
    val onPassed get() = timer.onJoin

    fun cancel() = timer.cancel()
}

internal data class SyncOutcome(val accountCount: Int = 0, val failedCount: Int = 0, val category: AnalyticsErrorCategory? = null)

internal fun syncEvent(outcome: SyncOutcome, request: SyncRequest, duration: Duration): AnalyticsEvent {
    val hasFailed = outcome.category != null || outcome.failedCount > 0
    val details = buildMap {
        put(AnalyticsParameterKey.TRIGGER, request.trigger.value.analytics)
        put(AnalyticsParameterKey.DURATION_BUCKET, durationBucket(duration).value.analytics)
        put(AnalyticsParameterKey.COUNT, outcome.accountCount.analytics)
        put(AnalyticsParameterKey.FAILED_COUNT, outcome.failedCount.analytics)
        outcome.category?.let { put(AnalyticsParameterKey.ERROR_CATEGORY, it.value.analytics) }
    }
    val result = if (hasFailed) AnalyticsResult.FAILURE else AnalyticsResult.SUCCESS
    return AnalyticsEvent.action(AnalyticsAction.SYNC, result, request.screen, details)
}
