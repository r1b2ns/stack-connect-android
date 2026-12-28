package one.zerosixteen.stackconnect.core.database

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.serializer
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.model.AppInformationModel
import one.zerosixteen.stackconnect.core.model.AppRatingSummary
import one.zerosixteen.stackconnect.core.model.AppStoreDeliveryRecoveryRecord
import one.zerosixteen.stackconnect.core.model.AppStoreLocalizationModel
import one.zerosixteen.stackconnect.core.model.AppleSigningAssetsSnapshot
import one.zerosixteen.stackconnect.core.model.BackupPendingPush
import one.zerosixteen.stackconnect.core.model.CodeHostAccountSnapshot
import one.zerosixteen.stackconnect.core.model.CodeHostRepositorySnapshot
import one.zerosixteen.stackconnect.core.model.CodeRepositoryListState
import one.zerosixteen.stackconnect.core.model.CodeRepositorySummary
import one.zerosixteen.stackconnect.core.model.DeliveryAppDistributionReleases
import one.zerosixteen.stackconnect.core.model.DeliveryMemory
import one.zerosixteen.stackconnect.core.model.DeliveryTestFlightBuilds
import one.zerosixteen.stackconnect.core.model.FirebaseAppsCache
import one.zerosixteen.stackconnect.core.model.FirebaseNumbers
import one.zerosixteen.stackconnect.core.model.FirebaseProjectMenuOrder
import one.zerosixteen.stackconnect.core.model.FirebaseProjectsCache
import one.zerosixteen.stackconnect.core.model.GooglePlayAppDetailsCache
import one.zerosixteen.stackconnect.core.model.GooglePlayQuotaCooldown
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseSummariesCache
import one.zerosixteen.stackconnect.core.model.GooglePlayReviewRotation
import one.zerosixteen.stackconnect.core.model.GooglePlayRolloutSnapshot
import one.zerosixteen.stackconnect.core.model.GooglePlayStoreListingsCache
import one.zerosixteen.stackconnect.core.model.GooglePlayTracksCache
import one.zerosixteen.stackconnect.core.model.GooglePlayUsersCache
import one.zerosixteen.stackconnect.core.model.GooglePlayVersionCodesSeenCache
import one.zerosixteen.stackconnect.core.model.PullRequestCommentsReadState
import one.zerosixteen.stackconnect.core.model.ServiceSnapshotEntry
import one.zerosixteen.stackconnect.core.model.StackJson
import kotlin.time.Clock
import kotlin.time.Instant

/** A kind of `cache_blob` row: its stored name and what its JSON decodes to. Names are never changed. */
class CacheType<T>(val typeName: String, internal val serializer: KSerializer<T>)

/** Every cache kept as "the last answer of a call", with the identifier each one uses. */
object CacheTypes {
    val signingAssets = type<AppleSigningAssetsSnapshot>("AppleSigningAssetsSnapshot")
    val appStoreLocalizations = type<List<AppStoreLocalizationModel>>("AppStoreLocalizationsCache")
    val appStoreInformation = type<AppInformationModel>("AppStoreInformationCache")
    val appStoreRating = type<AppRatingSummary>("AppStoreRatingCache")

    /** Whether the app detail shows the offer codes entry: the last answer, kept while a check fails. */
    val offerCodesAvailability = type<Boolean>("OfferCodesAvailability")
    val playDetails = type<GooglePlayAppDetailsCache>("GooglePlayAppDetailsCache")
    val playListings = type<GooglePlayStoreListingsCache>("GooglePlayStoreListingsCache")
    val playTracks = type<GooglePlayTracksCache>("GooglePlayTracksCache")
    val playReleaseSummaries = type<GooglePlayReleaseSummariesCache>("GooglePlayReleaseSummariesCache")
    val playVersionCodesSeen = type<GooglePlayVersionCodesSeenCache>("GooglePlayVersionCodesSeenCache")
    val playRollouts = type<GooglePlayRolloutSnapshot>("GooglePlayRolloutSnapshot")
    val playUsers = type<GooglePlayUsersCache>("GooglePlayUsersCache")
    val playQuotaCooldown = type<GooglePlayQuotaCooldown>("GooglePlayQuotaCooldown")
    val playReviewRotation = type<GooglePlayReviewRotation>("GooglePlayReviewRotation")
    val firebaseMenuOrder = type<FirebaseProjectMenuOrder>("FirebaseProjectMenuOrder")
    val firebaseProjects = type<FirebaseProjectsCache>("FirebaseProjectsCache")
    val firebaseApps = type<FirebaseAppsCache>("FirebaseAppsCache")
    val firebaseNumbers = type<FirebaseNumbers>("FirebaseNumbers")
    val codeRepositoryList = type<CodeRepositoryListState>("CodeRepositoryListState")
    val codeRepositorySummaries = type<Map<String, CodeRepositorySummary>>("CodeRepositorySummaries")
    val codeHostAccount = type<CodeHostAccountSnapshot>("CodeHostAccountSnapshot")
    val codeHostRepository = type<CodeHostRepositorySnapshot>("CodeHostRepositorySnapshot")
    val pullRequestCommentsRead = type<PullRequestCommentsReadState>("PullRequestCommentsReadState")
    val deliveryMemory = type<DeliveryMemory>("DeliveryMemory")
    val deliveryTestFlight = type<DeliveryTestFlightBuilds>("DeliveryTestFlightBuilds")
    val deliveryAppDistribution = type<DeliveryAppDistributionReleases>("DeliveryAppDistributionReleases")
    val serviceSnapshot = type<ServiceSnapshotEntry>("ServiceSnapshotEntry")
    val appStoreDeliveryRecovery = type<AppStoreDeliveryRecoveryRecord>("AppStoreDeliveryRecoveryRecord")
    val backupPendingPush = type<BackupPendingPush>("BackupPendingPush")

    private inline fun <reified T> type(name: String) = CacheType<T>(name, serializer())
}

/** Identifiers of the cache rows, as on iOS. */
object CacheIds {
    const val DELIVERY_MEMORY = "today.deliveries"
    const val APP_STORE_DELIVERY_RECOVERY = "ascpush.recovery"
    const val BACKUP_PENDING_PUSH = "backup.pendingPush"

    fun signingAssets(accountId: String) = "today.signing.$accountId"

    fun appStoreLocalizations(accountId: String, versionId: String) = "appstore-localizations.$accountId.$versionId"

    fun appStoreInformation(accountId: String, appId: String) = "appstore-information.$accountId.$appId"

    fun appStoreRating(accountId: String, appId: String) = "appstore-rating.$accountId.$appId"

    fun offerCodesAvailability(accountId: String, appId: String) = "appstore-offercodes.$accountId.$appId"

    fun playDetails(accountId: String, packageName: String) = "googleplay-details.$accountId.$packageName"

    fun playListings(accountId: String, packageName: String) = "googleplay-listings.$accountId.$packageName"

    fun playTracks(accountId: String, packageName: String) = "googleplay-tracks.$accountId.$packageName"

    fun playReleaseSummaries(accountId: String, packageName: String) = "googleplay-releases.$accountId.$packageName"

    fun playVersionCodesSeen(accountId: String, packageName: String) = "googleplay-versioncodes-seen.$accountId.$packageName"

    fun playRollouts(accountId: String, packageName: String) = "googleplay-rollout-snapshot.$accountId.$packageName"

    fun playUsers(accountId: String) = "googleplay-users.$accountId"

    fun playQuotaCooldown(accountId: String) = "googleplay-quota.$accountId"

    fun playReviewRotation(accountId: String) = "googleplay-review-rotation.$accountId"

    fun firebaseMenuOrder(projectId: String) = "firebase-menu-order.$projectId"

    fun firebaseProjects(accountId: String) = "firebase-projects.$accountId"

    fun firebaseApps(accountId: String, projectId: String) = "firebase-apps.$accountId.$projectId"

    fun firebaseNumbers(accountId: String, projectId: String) = "firebase-numbers.$accountId.$projectId"

    fun codeRepositorySummaries(accountId: String) = "coderepos.$accountId"

    fun codeRepositoryList(accountId: String) = "coderepos.$accountId.state"

    fun codeHostAccount(accountId: String) = "codehost.$accountId.account"

    fun codeHostRepository(accountId: String, repositoryId: String) = "codehost.$accountId.$repositoryId.snapshot"

    /** One row for each account, so that it goes with the account. */
    fun pullRequestCommentsRead(accountId: String) = "today.pullRequestComments.readState.$accountId"

    fun deliveryTestFlight(accountId: String, appId: String) = "delivery.testflight.$accountId.$appId"

    fun deliveryAppDistribution(accountId: String, appId: String) = "delivery.appdistribution.$accountId.$appId"

    fun serviceSnapshot(key: String) = "servicesnapshot.$key"
}

/** Typed access to `cache_blob`. A row that no longer decodes reads as absent: the next sync writes it again. */
class CacheStore(private val dao: CacheBlobDao, private val clock: Clock) {
    fun <T> observe(type: CacheType<T>, identifier: String): Flow<T?> =
        dao.observe(type.typeName, identifier).map { it?.decode(type) }

    fun <T> observeAll(type: CacheType<T>): Flow<List<T>> = dao
        .observeType(
            type.typeName,
        ).map { rows -> rows.mapNotNull { it.decode(type) } }

    suspend fun <T> find(type: CacheType<T>, identifier: String): T? = dao.find(type.typeName, identifier)?.decode(type)

    /** @return `false` when [accountId] was deleted meanwhile and the row was dropped. */
    suspend fun <T> save(
        type: CacheType<T>,
        identifier: String,
        value: T,
        accountId: String?,
        fetchedAt: Instant = clock.now(),
    ): Boolean = unlessAccountIsGone {
        val row = CacheBlobEntity(
            typeName = type.typeName,
            identifier = identifier,
            accountId = accountId,
            schemaVersion = null,
            payload = StackJson.encodeToString(type.serializer, value),
            fetchedAt = fetchedAt.toEpochMilliseconds(),
            updatedAt = clock.now().toEpochMilliseconds(),
        )
        dao.save(listOf(row))
    }

    suspend fun delete(type: CacheType<*>, identifier: String) = dao.delete(type.typeName, identifier)

    private fun <T> CacheBlobEntity.decode(type: CacheType<T>): T? = try {
        StackJson.decodeFromString(type.serializer, payload)
    } catch (error: SerializationException) {
        StackLog.tag("Database").w { "Dropped an unreadable ${type.typeName}: ${error::class.simpleName}" }
        null
    }
}
