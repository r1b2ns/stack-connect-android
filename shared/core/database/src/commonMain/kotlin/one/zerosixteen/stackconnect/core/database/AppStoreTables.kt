package one.zerosixteen.stackconnect.core.database

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import one.zerosixteen.stackconnect.core.model.AppModel
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.model.AppPlatformVersion
import one.zerosixteen.stackconnect.core.model.AppStoreState
import one.zerosixteen.stackconnect.core.model.AppStoreVersionModel
import one.zerosixteen.stackconnect.core.model.BuildModel
import one.zerosixteen.stackconnect.core.model.CustomerReviewModel
import one.zerosixteen.stackconnect.core.model.PhasedReleaseModel
import one.zerosixteen.stackconnect.core.model.PhasedReleaseStatus
import kotlin.time.Instant

/** Favorite and archived are not here: they are user data, in `record_annotation`. */
@Entity(
    tableName = "app",
    primaryKeys = ["account_id", "app_id"],
    foreignKeys = [
        ForeignKey(AccountEntity::class, parentColumns = ["id"], childColumns = ["account_id"], onDelete = ForeignKey.CASCADE),
    ],
)
data class AppEntity(
    @ColumnInfo(name = "account_id") val accountId: String,
    @ColumnInfo(name = "app_id") val appId: String,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "bundle_id") val bundleId: String,
    @ColumnInfo(name = "platform") val platform: String?,
    @ColumnInfo(name = "icon_url") val iconUrl: String?,
    @ColumnInfo(name = "app_store_state") val appStoreState: String?,
    @ColumnInfo(name = "version_string") val versionString: String?,
    @ColumnInfo(name = "last_modified_date") val lastModifiedDate: Long?,
    @ColumnInfo(name = "has_review_pending", defaultValue = "0") val hasReviewPending: Boolean = false,
    @ColumnInfo(name = "platform_versions") val platformVersions: String?,
    @ColumnInfo(name = "awaiting_versions") val awaitingVersions: String?,
)

/** The account is part of the key: the same team can be registered twice, and deleting one must not touch the other. */
@Entity(
    tableName = "app_store_version",
    primaryKeys = ["account_id", "version_id"],
    foreignKeys = [
        ForeignKey(AccountEntity::class, parentColumns = ["id"], childColumns = ["account_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("app_id")],
)
data class AppStoreVersionEntity(
    @ColumnInfo(name = "account_id") val accountId: String,
    @ColumnInfo(name = "version_id") val versionId: String,
    @ColumnInfo(name = "app_id") val appId: String,
    @ColumnInfo(name = "platform") val platform: String?,
    @ColumnInfo(name = "app_store_state") val appStoreState: String?,
    @ColumnInfo(name = "app_version_state") val appVersionState: String?,
    @ColumnInfo(name = "version_string") val versionString: String?,
    @ColumnInfo(name = "copyright") val copyright: String?,
    @ColumnInfo(name = "release_type") val releaseType: String?,
    @ColumnInfo(name = "created_date") val createdDate: Long?,
    @ColumnInfo(name = "earliest_release_date") val earliestReleaseDate: Long? = null,
)

@Entity(
    tableName = "version_build",
    primaryKeys = ["account_id", "version_id"],
    foreignKeys = [
        ForeignKey(AccountEntity::class, parentColumns = ["id"], childColumns = ["account_id"], onDelete = ForeignKey.CASCADE),
    ],
)
data class VersionBuildEntity(
    @ColumnInfo(name = "account_id") val accountId: String,
    @ColumnInfo(name = "version_id") val versionId: String,
    @ColumnInfo(name = "build_id") val buildId: String,
    @ColumnInfo(name = "version") val version: String?,
    @ColumnInfo(name = "marketing_version") val marketingVersion: String?,
    @ColumnInfo(name = "processing_state") val processingState: String?,
    @ColumnInfo(name = "uploaded_date") val uploadedDate: Long?,
    @ColumnInfo(name = "icon_url") val iconUrl: String?,
    @ColumnInfo(name = "platform") val platform: String?,
    @ColumnInfo(name = "external_build_state") val externalBuildState: String?,
    @ColumnInfo(name = "beta_review_state") val betaReviewState: String?,
    @ColumnInfo(name = "submitted_date") val submittedDate: Long?,
    @ColumnInfo(name = "expiration_date") val expirationDate: Long?,
    @ColumnInfo(name = "is_expired") val isExpired: Boolean,
    @ColumnInfo(name = "min_os_version") val minOsVersion: String?,
    @ColumnInfo(name = "computed_min_mac_os_version") val computedMinMacOsVersion: String?,
    @ColumnInfo(name = "computed_min_vision_os_version") val computedMinVisionOsVersion: String?,
    @ColumnInfo(name = "build_audience_type") val buildAudienceType: String?,
    @ColumnInfo(name = "uses_non_exempt_encryption") val usesNonExemptEncryption: Boolean?,
    @ColumnInfo(name = "internal_build_state") val internalBuildState: String?,
    @ColumnInfo(name = "auto_notify_enabled") val autoNotifyEnabled: Boolean?,
)

@Entity(
    tableName = "phased_release",
    primaryKeys = ["account_id", "version_id"],
    foreignKeys = [
        ForeignKey(AccountEntity::class, parentColumns = ["id"], childColumns = ["account_id"], onDelete = ForeignKey.CASCADE),
    ],
)
data class PhasedReleaseEntity(
    @ColumnInfo(name = "account_id") val accountId: String,
    @ColumnInfo(name = "version_id") val versionId: String,
    @ColumnInfo(name = "phased_release_id") val phasedReleaseId: String,
    @ColumnInfo(name = "state") val state: String?,
    @ColumnInfo(name = "start_date") val startDate: Long?,
    @ColumnInfo(name = "total_pause_duration") val totalPauseDuration: Int?,
    @ColumnInfo(name = "current_day_number") val currentDayNumber: Int?,
)

@Entity(
    tableName = "customer_review",
    primaryKeys = ["account_id", "app_ref", "review_id"],
    foreignKeys = [
        ForeignKey(AccountEntity::class, parentColumns = ["id"], childColumns = ["account_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("created_date")],
)
data class CustomerReviewEntity(
    @ColumnInfo(name = "account_id") val accountId: String,
    @ColumnInfo(name = "app_ref") val appRef: String,
    @ColumnInfo(name = "review_id") val reviewId: String,
    @ColumnInfo(name = "rating") val rating: Int,
    @ColumnInfo(name = "title") val title: String?,
    @ColumnInfo(name = "body") val body: String?,
    @ColumnInfo(name = "reviewer_nickname") val reviewerNickname: String?,
    @ColumnInfo(name = "created_date") val createdDate: Long?,
    @ColumnInfo(name = "territory") val territory: String?,
    @ColumnInfo(name = "response_id") val responseId: String?,
    @ColumnInfo(name = "response_body") val responseBody: String?,
    @ColumnInfo(name = "response_state") val responseState: String?,
    @ColumnInfo(name = "response_date") val responseDate: Long?,
)

fun AppModel.toEntity(): AppEntity = AppEntity(
    accountId = accountId,
    appId = id,
    name = name,
    bundleId = bundleId,
    platform = platform,
    iconUrl = iconUrl,
    appStoreState = appStoreState?.raw,
    versionString = versionString,
    lastModifiedDate = lastModifiedDate?.toEpochMilliseconds(),
    hasReviewPending = hasReviewPending,
    platformVersions = platformVersions?.let(::toJson),
    awaitingVersions = awaitingVersions?.let(::toJson),
)

fun AppEntity.toModel(): AppModel = AppModel(
    accountId = accountId,
    id = appId,
    name = name,
    bundleId = bundleId,
    platform = platform,
    iconUrl = iconUrl,
    appStoreState = appStoreState?.let(AppStoreState::fromRaw),
    versionString = versionString,
    lastModifiedDate = lastModifiedDate?.let(Instant::fromEpochMilliseconds),
    hasReviewPending = hasReviewPending,
    platformVersions = platformVersions?.let { fromJson<List<AppPlatformVersion>>(it) },
    awaitingVersions = awaitingVersions?.let { fromJson<List<AppPlatformVersion>>(it) },
)

fun AppStoreVersionModel.toEntity(accountId: String): AppStoreVersionEntity = AppStoreVersionEntity(
    accountId = accountId,
    versionId = id,
    appId = appId,
    platform = platform?.raw,
    appStoreState = appStoreState?.raw,
    appVersionState = appVersionState,
    versionString = versionString,
    copyright = copyright,
    releaseType = releaseType,
    createdDate = createdDate?.toEpochMilliseconds(),
    earliestReleaseDate = earliestReleaseDate?.toEpochMilliseconds(),
)

fun AppStoreVersionEntity.toModel(): AppStoreVersionModel = AppStoreVersionModel(
    id = versionId,
    appId = appId,
    platform = platform?.let(AppPlatform::fromRaw),
    appStoreState = appStoreState?.let(AppStoreState::fromRaw),
    appVersionState = appVersionState,
    versionString = versionString,
    copyright = copyright,
    releaseType = releaseType,
    createdDate = createdDate?.let(Instant::fromEpochMilliseconds),
    earliestReleaseDate = earliestReleaseDate?.let(Instant::fromEpochMilliseconds),
)

fun BuildModel.toEntity(accountId: String, versionId: String): VersionBuildEntity = VersionBuildEntity(
    accountId = accountId,
    versionId = versionId,
    buildId = id,
    version = version,
    marketingVersion = marketingVersion,
    processingState = processingState,
    uploadedDate = uploadedDate?.toEpochMilliseconds(),
    iconUrl = iconUrl,
    platform = platform,
    externalBuildState = externalBuildState,
    betaReviewState = betaReviewState,
    submittedDate = submittedDate?.toEpochMilliseconds(),
    expirationDate = expirationDate?.toEpochMilliseconds(),
    isExpired = isExpired,
    minOsVersion = minOsVersion,
    computedMinMacOsVersion = computedMinMacOsVersion,
    computedMinVisionOsVersion = computedMinVisionOsVersion,
    buildAudienceType = buildAudienceType,
    usesNonExemptEncryption = usesNonExemptEncryption,
    internalBuildState = internalBuildState,
    autoNotifyEnabled = autoNotifyEnabled,
)

fun VersionBuildEntity.toModel(): BuildModel = BuildModel(
    id = buildId,
    version = version,
    marketingVersion = marketingVersion,
    processingState = processingState,
    uploadedDate = uploadedDate?.let(Instant::fromEpochMilliseconds),
    iconUrl = iconUrl,
    platform = platform,
    externalBuildState = externalBuildState,
    betaReviewState = betaReviewState,
    submittedDate = submittedDate?.let(Instant::fromEpochMilliseconds),
    expirationDate = expirationDate?.let(Instant::fromEpochMilliseconds),
    isExpired = isExpired,
    minOsVersion = minOsVersion,
    computedMinMacOsVersion = computedMinMacOsVersion,
    computedMinVisionOsVersion = computedMinVisionOsVersion,
    buildAudienceType = buildAudienceType,
    usesNonExemptEncryption = usesNonExemptEncryption,
    internalBuildState = internalBuildState,
    autoNotifyEnabled = autoNotifyEnabled,
)

fun PhasedReleaseModel.toEntity(accountId: String, versionId: String): PhasedReleaseEntity = PhasedReleaseEntity(
    accountId = accountId,
    versionId = versionId,
    phasedReleaseId = id,
    state = state?.raw,
    startDate = startDate?.toEpochMilliseconds(),
    totalPauseDuration = totalPauseDuration,
    currentDayNumber = currentDayNumber,
)

fun PhasedReleaseEntity.toModel(): PhasedReleaseModel = PhasedReleaseModel(
    id = phasedReleaseId,
    state = state?.let(PhasedReleaseStatus::fromRaw),
    startDate = startDate?.let(Instant::fromEpochMilliseconds),
    totalPauseDuration = totalPauseDuration,
    currentDayNumber = currentDayNumber,
)

fun CustomerReviewModel.toEntity(accountId: String): CustomerReviewEntity = CustomerReviewEntity(
    accountId = accountId,
    appRef = appId.orEmpty(),
    reviewId = id,
    rating = rating,
    title = title,
    body = body,
    reviewerNickname = reviewerNickname,
    createdDate = createdDate?.toEpochMilliseconds(),
    territory = territory,
    responseId = responseId,
    responseBody = responseBody,
    responseState = responseState,
    responseDate = responseDate?.toEpochMilliseconds(),
)

fun CustomerReviewEntity.toModel(): CustomerReviewModel = CustomerReviewModel(
    appId = appRef,
    id = reviewId,
    rating = rating,
    title = title,
    body = body,
    reviewerNickname = reviewerNickname,
    createdDate = createdDate?.let(Instant::fromEpochMilliseconds),
    territory = territory,
    responseId = responseId,
    responseBody = responseBody,
    responseState = responseState,
    responseDate = responseDate?.let(Instant::fromEpochMilliseconds),
)
