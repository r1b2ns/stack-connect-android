package one.zerosixteen.stackconnect.core.sync.play

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.database.AccountDao
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.GooglePlayAppItem
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseAlert
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseChanges
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseSummariesCache
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseSummaryModel
import one.zerosixteen.stackconnect.core.model.GooglePlayReviewRotation
import one.zerosixteen.stackconnect.core.model.GooglePlayRolloutSnapshot
import one.zerosixteen.stackconnect.core.model.GooglePlayTracksCache
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.canView
import one.zerosixteen.stackconnect.core.model.displayName
import one.zerosixteen.stackconnect.core.model.publishedReleaseIds
import one.zerosixteen.stackconnect.core.model.reviewRotation
import one.zerosixteen.stackconnect.core.model.rolloutReleases
import one.zerosixteen.stackconnect.core.model.shouldReadRollouts
import one.zerosixteen.stackconnect.core.model.updated
import one.zerosixteen.stackconnect.core.model.withMissingRules
import one.zerosixteen.stackconnect.core.sync.AccountRecords
import one.zerosixteen.stackconnect.core.sync.AccountSync
import one.zerosixteen.stackconnect.core.sync.SyncChange
import one.zerosixteen.stackconnect.core.sync.SyncMode
import one.zerosixteen.stackconnect.core.sync.data.AppAnnotations
import one.zerosixteen.stackconnect.core.sync.data.annotated
import one.zerosixteen.stackconnect.core.sync.mapAtMost
import java.util.Queue
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.time.Clock
import kotlin.time.Instant

class PlaySyncDependencies(
    val sources: PlaySources,
    val apps: PlayAppList,
    val summaries: PlayReleaseSummaries,
    val accounts: AccountDao,
    val caches: CacheStore,
    val records: AccountRecords,
    val annotations: AppAnnotations,
    val clock: Clock,
)

/** The apps of a Google Play account, with the state of their releases, their staged rollouts and their reviews. */
class PlayAccountSync(private val dependencies: PlaySyncDependencies) : AccountSync {
    override fun supports(provider: ProviderType) = provider == ProviderType.GOOGLE_PLAY

    override suspend fun sync(account: AccountModel, mode: SyncMode): SyncChange = try {
        AccountRun(account.withMissingRules(), dependencies.sources.of(account.id).getOrThrow(), mode).run()
    } catch (error: AppError) {
        log.w { "A Google Play account failed: ${error::class.simpleName}" }
        dependencies.records.failed(account, error)
    }

    private inner class AccountRun(private val account: AccountModel, private val source: PlaySource, private val mode: SyncMode) {
        private val caches = dependencies.caches

        suspend fun run(): SyncChange {
            val all = dependencies.apps.refresh(account, source).getOrThrow()
            val own = dependencies.annotations.all()
            val apps = all.map { it.annotated(account.id, own) }.filterNot { it.isArchived }
            val alerts = if (account.canView(AccountRuleResource.VERSION)) syncReleases(apps, all) else emptyList()
            val reviews = if (account.canView(AccountRuleResource.REVIEW)) syncReviews(apps) else emptyList()
            dependencies.records.succeeded(account, all.size)
            return SyncChange(
                newReviews = reviews,
                releaseAlerts = alerts,
                loadedApps = listOf(SyncChange.LoadedApps(ProviderType.GOOGLE_PLAY, all.size)),
            )
        }

        private suspend fun syncReleases(apps: List<GooglePlayAppItem>, all: List<GooglePlayAppItem>): List<GooglePlayReleaseAlert> {
            val packages = apps.map { it.packageName }
            val result = dependencies.summaries.refresh(account.id, packages, PlayReleaseSummaries.Trigger.AUTOMATIC, source)
            result.entries.values.forEach { recordVersionCodes(it) }
            if (dependencies.accounts.find(account.id)?.playReleaseAlerts != true) {
                // Turned on again, the alerts start from what is there then, not from what changed meanwhile.
                all.forEach { caches.delete(CacheTypes.playRollouts, CacheIds.playRollouts(account.id, it.packageName)) }
                return emptyList()
            }
            val changes = apps.flatMap { app ->
                val entry = result.entries[app.packageName] ?: return@flatMap emptyList()
                val before = result.previous[app.packageName]?.summaries
                val rules = GooglePlayReleaseChanges(account.id, app)
                rules.newReleases(before, entry.summaries) + rules.lifecycleChanges(before, entry.summaries)
            }
            val readsRollouts = mode == SyncMode.LIGHTWEIGHT && result.cooldown == null
            return if (readsRollouts) changes + syncRollouts(apps, result) else changes
        }

        /** Google does not say when a build reached a track: the app remembers when it first saw it. */
        private suspend fun recordVersionCodes(entry: GooglePlayReleaseSummariesCache) {
            val id = CacheIds.playVersionCodesSeen(account.id, entry.packageName)
            val seen = caches
                .find(CacheTypes.playVersionCodesSeen, id)
                .updated(account.id, entry.packageName, entry.summaries, entry.fetchedAt ?: dependencies.clock.now())
            caches.save(CacheTypes.playVersionCodesSeen, id, seen, account.id)
        }

        private suspend fun syncRollouts(apps: List<GooglePlayAppItem>, result: PlayReleaseSummaries.Result): List<GooglePlayReleaseAlert> {
            val now = dependencies.clock.now()
            val candidates = apps
                .mapNotNull { app ->
                    val summaries = result.entries[app.packageName]?.summaries ?: storedSummaries(app) ?: return@mapNotNull null
                    val snapshot = caches.find(CacheTypes.playRollouts, CacheIds.playRollouts(account.id, app.packageName))
                    RolloutRead(app, snapshot, summaries).takeIf { shouldReadRollouts(snapshot, summaries, now) }
                }.sortedBy { it.snapshot?.checkedAt ?: Instant.DISTANT_PAST }
                .take(ROLLOUTS_PER_RUN)
            val waiting = ConcurrentLinkedQueue(candidates)
            return coroutineScope { List(ROLLOUTS_AT_ONCE) { async { readAll(waiting, now) } }.awaitAll().flatten() }
        }

        private suspend fun readAll(waiting: Queue<RolloutRead>, now: Instant): List<GooglePlayReleaseAlert> = buildList {
            while (true) {
                val alerts = read(waiting.poll() ?: break, now)
                if (alerts == null) waiting.clear() else addAll(alerts)
            }
        }

        private suspend fun storedSummaries(app: GooglePlayAppItem): List<GooglePlayReleaseSummaryModel>? =
            caches.find(CacheTypes.playReleaseSummaries, CacheIds.playReleaseSummaries(account.id, app.packageName))?.summaries

        /** `null` when Google says the quota is spent. */
        private suspend fun read(read: RolloutRead, now: Instant): List<GooglePlayReleaseAlert>? {
            val packageName = read.app.packageName
            val tracks = when (val answer = source.tracks(packageName)) {
                is Outcome.Success -> answer.value
                is Outcome.Failure -> return if (answer.error is AppError.RateLimited) null else emptyList()
            }
            val releases = tracks.rolloutReleases()
            val snapshot = GooglePlayRolloutSnapshot(account.id, packageName, now, read.summaries.publishedReleaseIds(), releases)
            caches.save(CacheTypes.playRollouts, CacheIds.playRollouts(account.id, packageName), snapshot, account.id)
            val cache = GooglePlayTracksCache(account.id, packageName, tracks, now)
            caches.save(CacheTypes.playTracks, CacheIds.playTracks(account.id, packageName), cache, account.id)
            return GooglePlayReleaseChanges(account.id, read.app).rolloutChanges(read.snapshot, releases)
        }

        private suspend fun syncReviews(apps: List<GooglePlayAppItem>): List<SyncChange.NewReview> {
            val byPackage = apps.associateBy { it.packageName }.toSortedMap()
            val packages = if (mode == SyncMode.FULL) byPackage.keys.toList() else nextInRotation(byPackage.keys.toList())
            return packages
                .mapAtMost(AccountRecords.REVIEW_CALLS_AT_ONCE) { packageName ->
                    val page = source.newestReviews(packageName, AccountRecords.REVIEWS_PER_APP).getOrNull().orEmpty()
                    dependencies.records.saveReviews(account.id, packageName, byPackage.getValue(packageName).displayName, page)
                }.flatten()
        }

        private suspend fun nextInRotation(packages: List<String>): List<String> {
            val id = CacheIds.playReviewRotation(account.id)
            val cursor = caches.find(CacheTypes.playReviewRotation, id)?.nextIndex ?: 0
            val (batch, next) = reviewRotation(packages, cursor, BACKGROUND_REVIEW_APPS)
            caches.save(CacheTypes.playReviewRotation, id, GooglePlayReviewRotation(account.id, next), account.id)
            return batch
        }
    }

    private class RolloutRead(
        val app: GooglePlayAppItem,
        val snapshot: GooglePlayRolloutSnapshot?,
        val summaries: List<GooglePlayReleaseSummaryModel>,
    )

    private companion object {
        const val BACKGROUND_REVIEW_APPS = 20
        const val ROLLOUTS_PER_RUN = 10
        const val ROLLOUTS_AT_ONCE = 2
        val log = StackLog.tag("Sync")
    }
}
