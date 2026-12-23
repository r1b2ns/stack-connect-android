package one.zerosixteen.stackconnect.core.sync.data

import kotlinx.coroutines.flow.Flow
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.model.AppRatingSummary
import one.zerosixteen.stackconnect.core.network.AppStoreRatings
import one.zerosixteen.stackconnect.core.resources.save
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days

/** The public rating of an App Store app. It takes one request per storefront, so an answer lasts a day. */
class AppRatingRepository(private val ratings: AppStoreRatings, private val caches: CacheStore, private val clock: Clock) {
    fun observe(accountId: String, appId: String): Flow<AppRatingSummary?> =
        caches.observe(CacheTypes.appStoreRating, CacheIds.appStoreRating(accountId, appId))

    /** Never fails: without an answer, or with fewer storefronts than before, the last one stays. */
    suspend fun refresh(accountId: String, appId: String, bundleId: String): Outcome<Unit> = storageOutcome {
        val id = CacheIds.appStoreRating(accountId, appId)
        val stored = caches.find(CacheTypes.appStoreRating, id)
        if (stored != null && stored.isComplete && clock.now() - stored.fetchedAt < 1.days) return@storageOutcome
        val answer = ratings.summary(bundleId)
        val summary = AppRatingSummary(answer.averageRating, answer.ratingCount, answer.isComplete, clock.now())
        val isStoredBetter = stored?.let { it.isComplete || it.ratingCount > summary.ratingCount } ?: false
        if (summary.isComplete || !isStoredBetter) {
            saveUnlessGone { val _ = caches.save(CacheTypes.appStoreRating, id, summary, accountId) }
        }
    }
}
