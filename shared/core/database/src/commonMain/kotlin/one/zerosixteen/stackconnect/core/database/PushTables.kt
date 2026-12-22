package one.zerosixteen.stackconnect.core.database

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import one.zerosixteen.stackconnect.core.model.AzureProjectHookRecord
import one.zerosixteen.stackconnect.core.model.CIPushScope
import one.zerosixteen.stackconnect.core.model.CIPushSubscription
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.PushHook
import one.zerosixteen.stackconnect.core.model.PushHookKind
import one.zerosixteen.stackconnect.core.model.RevenueEvent
import one.zerosixteen.stackconnect.core.model.RevenueEventKind
import one.zerosixteen.stackconnect.core.model.RevenueEventProvider
import kotlin.time.Instant

@Entity(
    tableName = "ci_push_subscription",
    primaryKeys = ["account_id", "repository_id"],
    foreignKeys = [
        ForeignKey(AccountEntity::class, parentColumns = ["id"], childColumns = ["account_id"], onDelete = ForeignKey.CASCADE),
    ],
)
data class CiPushSubscriptionEntity(
    @ColumnInfo(name = "account_id") val accountId: String,
    @ColumnInfo(name = "repository_id") val repositoryId: String,
    @ColumnInfo(name = "host") val host: String,
    @ColumnInfo(name = "repository_name") val repositoryName: String,
    @ColumnInfo(name = "scope") val scope: String,
    @ColumnInfo(name = "hook_id") val hookId: String,
    @ColumnInfo(name = "hook_url") val hookUrl: String,
    @ColumnInfo(name = "enabled_at") val enabledAt: Long,
    @ColumnInfo(name = "external_id") val externalId: String?,
    @ColumnInfo(name = "external_project_id") val externalProjectId: String?,
    @ColumnInfo(name = "missing_delete_permission") val missingDeletePermission: Boolean?,
)

@Entity(
    tableName = "azure_project_hook",
)
data class AzureProjectHookEntity(
    @PrimaryKey
    @ColumnInfo(name = "project_id") val projectId: String,
    @ColumnInfo(name = "hook_id") val hookId: String,
    @ColumnInfo(name = "url") val url: String,
    @ColumnInfo(name = "previous_urls") val previousUrls: String,
)

@Entity(
    tableName = "push_hook",
    foreignKeys = [
        ForeignKey(AccountEntity::class, parentColumns = ["id"], childColumns = ["account_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("account_id")],
)
data class PushHookEntity(
    @PrimaryKey
    @ColumnInfo(name = "hook_id") val hookId: String,
    @ColumnInfo(name = "kind") val kind: String,
    @ColumnInfo(name = "account_id") val accountId: String,
    @ColumnInfo(name = "apps") val apps: String,
    @ColumnInfo(name = "url") val url: String?,
    @ColumnInfo(name = "enabled_at") val enabledAt: Long,
    @ColumnInfo(name = "project_id") val projectId: String?,
    @ColumnInfo(name = "subscription_id") val subscriptionId: String?,
    @ColumnInfo(name = "categories") val categories: String,
    @ColumnInfo(name = "test_received") val testReceived: Boolean,
    @ColumnInfo(name = "last_test_at") val lastTestAt: Long?,
)

/** The only copy: the relay keeps none. */
@Entity(
    tableName = "revenue_event",
    foreignKeys = [
        ForeignKey(AccountEntity::class, parentColumns = ["id"], childColumns = ["account_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("account_id"), Index("date")],
)
data class RevenueEventEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "provider") val provider: String,
    @ColumnInfo(name = "account_id") val accountId: String,
    @ColumnInfo(name = "app_id") val appId: String,
    @ColumnInfo(name = "kind") val kind: String,
    @ColumnInfo(name = "product_id") val productId: String?,
    @ColumnInfo(name = "price") val price: Long?,
    @ColumnInfo(name = "currency") val currency: String?,
    @ColumnInfo(name = "storefront") val storefront: String?,
    @ColumnInfo(name = "transaction_id") val transactionId: String?,
    @ColumnInfo(name = "order_id") val orderId: String?,
    @ColumnInfo(name = "is_sandbox") val isSandbox: Boolean,
    @ColumnInfo(name = "date") val date: Long,
)

fun CIPushSubscription.toEntity(): CiPushSubscriptionEntity = CiPushSubscriptionEntity(
    accountId = accountId,
    repositoryId = repositoryId,
    host = host.raw,
    repositoryName = repositoryName,
    scope = scope.raw,
    hookId = hookId,
    hookUrl = hookUrl,
    enabledAt = enabledAt.toEpochMilliseconds(),
    externalId = externalId,
    externalProjectId = externalProjectId,
    missingDeletePermission = missingDeletePermission,
)

fun CiPushSubscriptionEntity.toModel(): CIPushSubscription = CIPushSubscription(
    accountId = accountId,
    repositoryId = repositoryId,
    host = CodeHostKind.fromRaw(host),
    repositoryName = repositoryName,
    scope = CIPushScope.fromRaw(scope),
    hookId = hookId,
    hookUrl = hookUrl,
    enabledAt = Instant.fromEpochMilliseconds(enabledAt),
    externalId = externalId,
    externalProjectId = externalProjectId,
    missingDeletePermission = missingDeletePermission,
)

fun AzureProjectHookRecord.toEntity(): AzureProjectHookEntity = AzureProjectHookEntity(
    projectId = projectId,
    hookId = hookId,
    url = url,
    previousUrls = toJson(previousUrls),
)

fun AzureProjectHookEntity.toModel(): AzureProjectHookRecord = AzureProjectHookRecord(
    projectId = projectId,
    hookId = hookId,
    url = url,
    previousUrls = fromJson(previousUrls),
)

fun PushHook.toEntity(): PushHookEntity = PushHookEntity(
    hookId = hookId,
    kind = kind.raw,
    accountId = accountId,
    apps = toJson(apps),
    url = url,
    enabledAt = enabledAt.toEpochMilliseconds(),
    projectId = projectId,
    subscriptionId = subscriptionId,
    categories = toJson(categories),
    testReceived = testReceived,
    lastTestAt = lastTestAt?.toEpochMilliseconds(),
)

fun PushHookEntity.toModel(): PushHook = PushHook(
    hookId = hookId,
    kind = PushHookKind.fromRaw(kind),
    accountId = accountId,
    apps = fromJson(apps),
    url = url,
    enabledAt = Instant.fromEpochMilliseconds(enabledAt),
    projectId = projectId,
    subscriptionId = subscriptionId,
    categories = fromJson(categories),
    testReceived = testReceived,
    lastTestAt = lastTestAt?.let(Instant::fromEpochMilliseconds),
)

fun RevenueEvent.toEntity(): RevenueEventEntity = RevenueEventEntity(
    id = id,
    provider = provider.raw,
    accountId = accountId,
    appId = appId,
    kind = kind.raw,
    productId = productId,
    price = price,
    currency = currency,
    storefront = storefront,
    transactionId = transactionId,
    orderId = orderId,
    isSandbox = isSandbox,
    date = date.toEpochMilliseconds(),
)

fun RevenueEventEntity.toModel(): RevenueEvent = RevenueEvent(
    id = id,
    provider = RevenueEventProvider.fromRaw(provider),
    accountId = accountId,
    appId = appId,
    kind = RevenueEventKind.fromRaw(kind),
    productId = productId,
    price = price,
    currency = currency,
    storefront = storefront,
    transactionId = transactionId,
    orderId = orderId,
    isSandbox = isSandbox,
    date = Instant.fromEpochMilliseconds(date),
)
