package one.zerosixteen.stackconnect.core.now.data

import io.github.r1b2ns.stackcore.AnalyticsSummaryInfo
import io.github.r1b2ns.stackcore.AnalyticsVersionStabilityRow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Connectivity
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.common.outcomeOf
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.model.FirebaseMetrics
import one.zerosixteen.stackconnect.core.model.FirebaseNumbers
import one.zerosixteen.stackconnect.core.model.FirebaseVersionStability
import one.zerosixteen.stackconnect.core.model.FirebaseVersionStabilityRow
import one.zerosixteen.stackconnect.core.model.NowWidgetTarget
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.data.FirebaseProjectRepository
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class FirebaseNumbersDependencies(
    val accounts: AccountRepository,
    val projects: FirebaseProjectRepository,
    val connections: AccountConnections,
    val caches: CacheStore,
    val connectivity: Connectivity,
    val clock: Clock,
)

/**
 * The numbers of the Firebase projects the user follows: those pinned to a widget and those whose dashboard was opened once.
 * Every 15 minutes at most for each, the versions every 6 hours. A failure keeps the numbers that are stored.
 */
class FirebaseNumbersRepository(private val dependencies: FirebaseNumbersDependencies) {
    private val caches = dependencies.caches
    private val pass = Mutex()
    private val writes = Mutex()

    // Only within a pass, so that they need no lock of their own.
    private val attempts = mutableMapOf<String, Instant>()
    private val versionAttempts = mutableMapOf<String, Instant>()

    private class Job(val target: NowWidgetTarget.FirebaseProject, val includesVersions: Boolean)

    /** What the Analytics dashboard just read, so that nothing asks for it again. */
    suspend fun record(accountId: String, projectId: String, summary: AnalyticsSummaryInfo) = update(accountId, projectId) { stored ->
        val now = dependencies.clock.now()
        stored.copy(
            metrics = summary.metrics(now),
            needsAccess = false,
            versionStability = summary.versionStability?.let { versions ->
                FirebaseVersionStability(now, now - WINDOW, versions.current.map { it.toModel() }, versions.previous.map { it.toModel() })
            } ?: stored.versionStability,
        )
    }

    /** One pass at a time: another call while it runs changes nothing. */
    suspend fun refreshStale(pinned: Set<NowWidgetTarget.FirebaseProject>) {
        if (!dependencies.connectivity.isOnline.value || !pass.tryLock()) return
        try {
            val accounts = dependencies.accounts
                .all()
                .filter { it.providerType == ProviderType.FIREBASE }
                .map { it.id }
            accounts.forEach { loadProjects(it) }
            val followed = caches
                .observeAll(CacheTypes.firebaseNumbers)
                .first()
                .filter { it.metrics != null }
                .map { NowWidgetTarget.FirebaseProject(it.accountId, it.projectId) }
            val known = accounts.flatMap { account ->
                val projects = dependencies.projects.observeProjects(account).first()
                projects.orEmpty().map { NowWidgetTarget.FirebaseProject(account, it.projectId) }
            }
            val jobs = known.filter { it in pinned || it in followed }.mapNotNull { jobIfDue(it) }
            val _ = jobs.mapAtMost(AT_ONCE) { refresh(it) }
        } finally {
            pass.unlock()
        }
    }

    /** The first time: later the list of the projects is refreshed on its own screen. */
    private suspend fun loadProjects(accountId: String) {
        val now = dependencies.clock.now()
        if (dependencies.projects.observeProjects(accountId).first() != null || !isOver(attempts[accountId], now)) return
        attempts[accountId] = now
        val _ = dependencies.projects.refreshProjects(accountId)
    }

    private suspend fun jobIfDue(target: NowWidgetTarget.FirebaseProject): Job? {
        val now = dependencies.clock.now()
        val key = "${target.accountId}.${target.projectId}"
        val stored = find(target.accountId, target.projectId)
        if (!isOver(stored.metrics?.updatedAt, now) || !isOver(attempts[key], now)) return null
        attempts[key] = now
        val lastVersions = listOfNotNull(stored.versionStability?.fetchedAt, versionAttempts[key]).maxOrNull()
        val areVersionsDue = lastVersions == null || now - lastVersions >= versionInterval
        if (areVersionsDue) versionAttempts[key] = now
        return Job(target, areVersionsDue)
    }

    private fun isOver(last: Instant?, now: Instant) = last == null || now - last >= interval

    private suspend fun refresh(job: Job) {
        val target = job.target
        val answer = outcomeOf {
            dependencies.connections
                .firebase(target.accountId)
                .getOrThrow()
                .summary(target.projectId, job.includesVersions)
                .getOrThrow()
        }
        when (answer) {
            is Outcome.Success -> {
                record(target.accountId, target.projectId, answer.value)
                if (answer.value.versionStability != null) loadApps(target)
            }

            is Outcome.Failure -> {
                log.w { "The numbers of a project were not read: ${answer.error::class.simpleName}" }
                if (answer.error.needsAccess) update(target.accountId, target.projectId) { it.copy(needsAccess = true) }
            }
        }
    }

    /** Once: they tell which reviews may be about a crash. */
    private suspend fun loadApps(target: NowWidgetTarget.FirebaseProject) {
        if (dependencies.projects.observeApps(target.accountId, target.projectId).first() != null) return
        val _ = dependencies.projects.refreshApps(target.accountId, target.projectId)
    }

    private suspend fun find(accountId: String, projectId: String): FirebaseNumbers =
        caches.find(CacheTypes.firebaseNumbers, CacheIds.firebaseNumbers(accountId, projectId)) ?: FirebaseNumbers(accountId, projectId)

    private suspend fun update(accountId: String, projectId: String, change: (FirebaseNumbers) -> FirebaseNumbers) = writes.withLock {
        val changed = change(find(accountId, projectId))
        val _ = caches.save(CacheTypes.firebaseNumbers, CacheIds.firebaseNumbers(accountId, projectId), changed, accountId)
    }

    private fun AnalyticsSummaryInfo.metrics(now: Instant) = FirebaseMetrics(
        updatedAt = now,
        realtimeTotal = realtime?.totalUsers,
        // Google counts back from the current minute.
        realtimePerMinute = realtime
            ?.usersPerMinute
            .orEmpty()
            .take(FirebaseMetrics.MINUTES)
            .reversed(),
        daily = activeUsers.latest?.daily,
        weekly = activeUsers.latest?.weekly,
        monthly = activeUsers.latest?.monthly,
        dailySeries = activeUsers.days
            .sortedBy { it.date }
            .takeLast(FirebaseMetrics.DAYS)
            .map { it.daily },
        crashFreeRate = crashFreeUsersRate,
    )

    private fun AnalyticsVersionStabilityRow.toModel() = FirebaseVersionStabilityRow(appVersion, platform, activeUsers, crashFreeRate)

    private companion object {
        const val AT_ONCE = 3
        val WINDOW = 7.days
        val interval = 15.minutes
        val versionInterval = 6.hours
        val log = StackLog.tag("Now")
        val accessReasons = setOf(
            AppError.Refused.Reason.SCOPE_MISSING,
            AppError.Refused.Reason.GOOGLE_SESSION_EXPIRED,
            AppError.Refused.Reason.MISSING_CREDENTIALS,
        )

        /** Only a person can give it, on the dashboard. */
        val AppError.needsAccess: Boolean
            get() = when (this) {
                is AppError.Unauthorized, is AppError.Forbidden -> true
                is AppError.Refused -> reason in accessReasons
                else -> false
            }
    }
}
