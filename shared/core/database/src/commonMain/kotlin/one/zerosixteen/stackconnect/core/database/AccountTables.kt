package one.zerosixteen.stackconnect.core.database

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import one.zerosixteen.stackconnect.core.model.AccountAuthMethod
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountOrigin
import one.zerosixteen.stackconnect.core.model.AccountRole
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.ReplyTemplateModel
import one.zerosixteen.stackconnect.core.model.SyncMetadata
import kotlin.time.Instant

@Entity(
    tableName = "account",
)
data class AccountEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "provider_type") val providerType: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "rules") val rules: String,
    @ColumnInfo(name = "origin") val origin: String,
    @ColumnInfo(name = "role") val role: String,
    @ColumnInfo(name = "expiration_date") val expirationDate: Long?,
    @ColumnInfo(name = "has_pending_agreements") val hasPendingAgreements: Boolean,
    @ColumnInfo(name = "pending_agreements_detected_at") val pendingAgreementsDetectedAt: Long?,
    @ColumnInfo(name = "apps_bundles") val appsBundles: String?,
    @ColumnInfo(name = "google_play_developer_id") val googlePlayDeveloperId: String?,
    @ColumnInfo(name = "auth_method") val authMethod: String,
    @ColumnInfo(name = "play_release_alerts", defaultValue = "0") val playReleaseAlerts: Boolean = false,
)

@Entity(
    tableName = "sync_metadata",
    foreignKeys = [
        ForeignKey(AccountEntity::class, parentColumns = ["id"], childColumns = ["account_id"], onDelete = ForeignKey.CASCADE),
    ],
)
data class SyncMetadataEntity(
    @PrimaryKey
    @ColumnInfo(name = "account_id") val accountId: String,
    @ColumnInfo(name = "last_synced_at") val lastSyncedAt: Long,
    @ColumnInfo(name = "last_error") val lastError: String?,
    @ColumnInfo(name = "apps_synced") val appsSynced: Int,
)

@Entity(
    tableName = "reply_template",
    foreignKeys = [
        ForeignKey(AccountEntity::class, parentColumns = ["id"], childColumns = ["account_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("account_id")],
)
data class ReplyTemplateEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "account_id") val accountId: String,
    @ColumnInfo(name = "title") val title: String,
    @ColumnInfo(name = "body") val body: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

fun AccountModel.toEntity(): AccountEntity = AccountEntity(
    id = id,
    name = name,
    providerType = providerType.raw,
    createdAt = createdAt.toEpochMilliseconds(),
    rules = toJson(rules),
    origin = origin.raw,
    role = role.raw,
    expirationDate = expirationDate?.toEpochMilliseconds(),
    hasPendingAgreements = hasPendingAgreements,
    pendingAgreementsDetectedAt = pendingAgreementsDetectedAt?.toEpochMilliseconds(),
    appsBundles = appsBundles?.let(::toJson),
    googlePlayDeveloperId = googlePlayDeveloperId,
    authMethod = authMethod.raw,
)

fun AccountEntity.toModel(): AccountModel = AccountModel(
    id = id,
    name = name,
    providerType = ProviderType.fromRaw(providerType),
    createdAt = Instant.fromEpochMilliseconds(createdAt),
    rules = fromJson(rules),
    origin = AccountOrigin.fromRaw(origin),
    role = AccountRole.fromRaw(role),
    expirationDate = expirationDate?.let(Instant::fromEpochMilliseconds),
    hasPendingAgreements = hasPendingAgreements,
    pendingAgreementsDetectedAt = pendingAgreementsDetectedAt?.let(Instant::fromEpochMilliseconds),
    appsBundles = appsBundles?.let { fromJson<List<String>>(it) },
    googlePlayDeveloperId = googlePlayDeveloperId,
    authMethod = AccountAuthMethod.fromRaw(authMethod),
)

fun SyncMetadata.toEntity(): SyncMetadataEntity = SyncMetadataEntity(
    accountId = accountId,
    lastSyncedAt = lastSyncedAt.toEpochMilliseconds(),
    lastError = lastError,
    appsSynced = appsSynced,
)

fun SyncMetadataEntity.toModel(): SyncMetadata = SyncMetadata(
    accountId = accountId,
    lastSyncedAt = Instant.fromEpochMilliseconds(lastSyncedAt),
    lastError = lastError,
    appsSynced = appsSynced,
)

fun ReplyTemplateModel.toEntity(): ReplyTemplateEntity = ReplyTemplateEntity(
    id = id,
    accountId = accountId,
    title = title,
    body = body,
    createdAt = createdAt.toEpochMilliseconds(),
    updatedAt = updatedAt.toEpochMilliseconds(),
)

fun ReplyTemplateEntity.toModel(): ReplyTemplateModel = ReplyTemplateModel(
    id = id,
    accountId = accountId,
    title = title,
    body = body,
    createdAt = Instant.fromEpochMilliseconds(createdAt),
    updatedAt = Instant.fromEpochMilliseconds(updatedAt),
)
