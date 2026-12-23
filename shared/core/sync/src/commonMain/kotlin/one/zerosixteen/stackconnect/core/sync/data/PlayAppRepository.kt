package one.zerosixteen.stackconnect.core.sync.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.CacheType
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.database.PlayAppDao
import one.zerosixteen.stackconnect.core.database.toEntity
import one.zerosixteen.stackconnect.core.database.toModel
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.GooglePlayAppDetailsCache
import one.zerosixteen.stackconnect.core.model.GooglePlayAppDetailsModel
import one.zerosixteen.stackconnect.core.model.GooglePlayAppItem
import one.zerosixteen.stackconnect.core.model.GooglePlayQuotaCooldown
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseSummariesCache
import one.zerosixteen.stackconnect.core.model.GooglePlayStoreListingModel
import one.zerosixteen.stackconnect.core.model.GooglePlayStoreListingsCache
import one.zerosixteen.stackconnect.core.model.GooglePlayTracksCache
import one.zerosixteen.stackconnect.core.model.GooglePlayVersionCodesSeenCache
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import one.zerosixteen.stackconnect.core.providers.googleplay.PlayConnection
import one.zerosixteen.stackconnect.core.providers.googleplay.playSectionDenial
import one.zerosixteen.stackconnect.core.sync.play.PlayAppList
import one.zerosixteen.stackconnect.core.sync.play.PlayReleaseSummaries
import one.zerosixteen.stackconnect.core.sync.play.PlaySources
import kotlin.time.Clock

class PlayAppDependencies(
    val dao: PlayAppDao,
    val caches: CacheStore,
    val connections: AccountConnections,
    val sources: PlaySources,
    val list: PlayAppList,
    val summaries: PlayReleaseSummaries,
    val annotations: AppAnnotations,
    val clock: Clock,
)

/** A Google Play app and the account it was read with. */
data class PlayApp(val accountId: String, val item: GooglePlayAppItem)

/**
 * The Google Play apps, as last read. Observe first, then refresh, like [AppStoreAppRepository]. A refresh of details,
 * listings or tracks opens an edit at Google Play, so it is only done when the user opens the screen.
 */
@Suppress("TooManyFunctions")
class PlayAppRepository(private val dependencies: PlayAppDependencies) {
    private val dao = dependencies.dao
    private val caches = dependencies.caches

    /** Every account, archived apps included. */
    fun observeApps(): Flow<List<PlayApp>> = combine(dao.observeAll(), dependencies.annotations.observe()) { rows, own ->
        rows.map { PlayApp(it.accountId, it.toModel().annotated(it.accountId, own)) }
    }

    fun observeApps(accountId: String): Flow<List<GooglePlayAppItem>> =
        combine(
            dao.observe(accountId),
            dependencies.annotations.observe(),
        ) { rows, own -> rows.map { it.toModel().annotated(accountId, own) } }

    fun observeDetails(accountId: String, packageName: String): Flow<GooglePlayAppDetailsModel?> =
        caches.observe(CacheTypes.playDetails, CacheIds.playDetails(accountId, packageName)).map { it?.details }

    /** `null` until they are read once. */
    fun observeListings(accountId: String, packageName: String): Flow<List<GooglePlayStoreListingModel>?> =
        caches.observe(CacheTypes.playListings, CacheIds.playListings(accountId, packageName)).map { it?.listings }

    fun observeTracks(accountId: String, packageName: String): Flow<GooglePlayTracksCache?> =
        caches.observe(CacheTypes.playTracks, CacheIds.playTracks(accountId, packageName))

    fun observeReleases(accountId: String, packageName: String): Flow<GooglePlayReleaseSummariesCache?> =
        caches.observe(CacheTypes.playReleaseSummaries, CacheIds.playReleaseSummaries(accountId, packageName))

    /** The state of the releases of every app of every account. */
    fun observeReleases(): Flow<List<GooglePlayReleaseSummariesCache>> = caches.observeAll(CacheTypes.playReleaseSummaries)

    /** Until when Google's quota keeps the states of the releases from being read, also after it passed. */
    fun observeQuotaCooldown(accountId: String): Flow<GooglePlayQuotaCooldown?> =
        caches.observe(CacheTypes.playQuotaCooldown, CacheIds.playQuotaCooldown(accountId))

    fun observeVersionCodesSeen(): Flow<List<GooglePlayVersionCodesSeenCache>> = caches.observeAll(CacheTypes.playVersionCodesSeen)

    suspend fun refreshApps(account: AccountModel): Outcome<List<GooglePlayAppItem>> = storageOutcome {
        dependencies.list.refresh(account, dependencies.sources.of(account.id).getOrThrow()).getOrThrow()
    }

    /** The result says whether Google asked to wait: show what is stored and until when. */
    suspend fun refreshReleases(
        account: AccountModel,
        packages: List<String>,
        trigger: PlayReleaseSummaries.Trigger,
    ): Outcome<PlayReleaseSummaries.Result> = storageOutcome {
        dependencies.summaries.refresh(account.id, packages, trigger, dependencies.sources.of(account.id).getOrThrow())
    }

    suspend fun refreshDetails(account: AccountModel, packageName: String): Outcome<Unit> =
        refresh(account, packageName, CacheTypes.playDetails, CacheIds.playDetails(account.id, packageName)) {
            GooglePlayAppDetailsCache(account.id, packageName, it.details(packageName).getOrThrow())
        }

    suspend fun refreshListings(account: AccountModel, packageName: String): Outcome<Unit> =
        refresh(account, packageName, CacheTypes.playListings, CacheIds.playListings(account.id, packageName)) {
            GooglePlayStoreListingsCache(account.id, packageName, it.listings(packageName).getOrThrow())
        }

    suspend fun refreshTracks(account: AccountModel, packageName: String): Outcome<Unit> = refresh(
        account,
        packageName,
        CacheTypes.playTracks,
        CacheIds.playTracks(account.id, packageName),
        AccountRuleResource.VERSION,
    ) { GooglePlayTracksCache(account.id, packageName, it.tracks(packageName).getOrThrow(), dependencies.clock.now()) }

    /** An app Google does not list to the credentials. It stays until the user removes it. */
    suspend fun addApp(accountId: String, packageName: String, title: String?): Outcome<Unit> = storageOutcome {
        val app = GooglePlayAppItem(packageName, packageName, title, isManuallyAdded = true)
        saveUnlessGone { dao.save(listOf(app.toEntity(accountId))) }
    }

    suspend fun removeApp(accountId: String, packageName: String): Outcome<Unit> = storageOutcome { dao.delete(accountId, packageName) }

    suspend fun setFavorite(accountId: String, packageName: String, isFavorite: Boolean): Boolean =
        dependencies.annotations.setFavorite(accountId, packageName, isFavorite)

    suspend fun setArchived(accountId: String, packageName: String, isArchived: Boolean): Boolean =
        dependencies.annotations.setArchived(accountId, packageName, isArchived)

    private suspend fun <T> refresh(
        account: AccountModel,
        packageName: String,
        type: CacheType<T>,
        id: String,
        resource: AccountRuleResource = AccountRuleResource.APPS,
        read: suspend (PlayConnection) -> T,
    ): Outcome<Unit> = storageOutcome {
        // The menus hide it too, but a forbidden section must never open an edit.
        if (playSectionDenial(account, packageName, resource) != null) {
            throw AppError.Refused(AppError.Refused.Reason.NOT_ALLOWED_BY_ACCOUNT)
        }
        val value = read(dependencies.connections.play(account.id).getOrThrow())
        saveUnlessGone { caches.save(type, id, value, account.id) }
    }
}
