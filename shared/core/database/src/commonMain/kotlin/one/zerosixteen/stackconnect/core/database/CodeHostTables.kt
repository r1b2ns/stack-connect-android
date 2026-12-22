package one.zerosixteen.stackconnect.core.database

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeRepositoryVisibility
import one.zerosixteen.stackconnect.core.model.CodeReviewDraft
import kotlin.time.Instant

/** [position] keeps the order of the host's answer. */
@Entity(
    tableName = "code_repository",
    primaryKeys = ["account_id", "repository_id"],
    foreignKeys = [
        ForeignKey(AccountEntity::class, parentColumns = ["id"], childColumns = ["account_id"], onDelete = ForeignKey.CASCADE),
    ],
)
data class CodeRepositoryEntity(
    @ColumnInfo(name = "account_id") val accountId: String,
    @ColumnInfo(name = "repository_id") val repositoryId: String,
    @ColumnInfo(name = "position") val position: Int,
    @ColumnInfo(name = "host") val host: String,
    @ColumnInfo(name = "external_id") val externalId: String,
    @ColumnInfo(name = "full_path") val fullPath: String,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "default_branch") val defaultBranch: String?,
    @ColumnInfo(name = "web_url") val webUrl: String?,
    @ColumnInfo(name = "visibility") val visibility: String,
    @ColumnInfo(name = "last_activity_at") val lastActivityAt: Long?,
    @ColumnInfo(name = "summary") val summary: String?,
)

@Entity(
    tableName = "code_review_draft",
    primaryKeys = ["account_id", "repository_id", "number"],
    foreignKeys = [
        ForeignKey(AccountEntity::class, parentColumns = ["id"], childColumns = ["account_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("updated_at")],
)
data class CodeReviewDraftEntity(
    @ColumnInfo(name = "account_id") val accountId: String,
    @ColumnInfo(name = "repository_id") val repositoryId: String,
    @ColumnInfo(name = "number") val number: Int,
    @ColumnInfo(name = "comments") val comments: String,
    @ColumnInfo(name = "summary") val summary: String,
    @ColumnInfo(name = "updated_at") val updatedAt: Long?,
)

@Entity(
    tableName = "code_review_viewed",
    primaryKeys = ["account_id", "repository_id", "number"],
    foreignKeys = [
        ForeignKey(AccountEntity::class, parentColumns = ["id"], childColumns = ["account_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("updated_at")],
)
data class CodeReviewViewedEntity(
    @ColumnInfo(name = "account_id") val accountId: String,
    @ColumnInfo(name = "repository_id") val repositoryId: String,
    @ColumnInfo(name = "number") val number: Int,
    @ColumnInfo(name = "head_sha") val headSha: String?,
    @ColumnInfo(name = "paths") val paths: String,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

fun CodeRepository.toEntity(accountId: String, repositoryId: String, position: Int): CodeRepositoryEntity = CodeRepositoryEntity(
    accountId = accountId,
    repositoryId = repositoryId,
    position = position,
    host = host.raw,
    externalId = externalId,
    fullPath = fullPath,
    name = name,
    defaultBranch = defaultBranch,
    webUrl = webUrl,
    visibility = visibility.raw,
    lastActivityAt = lastActivityAt?.toEpochMilliseconds(),
    summary = summary,
)

fun CodeRepositoryEntity.toModel(): CodeRepository = CodeRepository(
    host = CodeHostKind.fromRaw(host),
    externalId = externalId,
    fullPath = fullPath,
    name = name,
    defaultBranch = defaultBranch,
    webUrl = webUrl,
    visibility = CodeRepositoryVisibility.fromRaw(visibility),
    lastActivityAt = lastActivityAt?.let(Instant::fromEpochMilliseconds),
    summary = summary,
)

fun CodeReviewDraft.toEntity(accountId: String, repositoryId: String, number: Int): CodeReviewDraftEntity = CodeReviewDraftEntity(
    accountId = accountId,
    repositoryId = repositoryId,
    number = number,
    comments = toJson(comments),
    summary = summary,
    updatedAt = updatedAt?.toEpochMilliseconds(),
)

fun CodeReviewDraftEntity.toModel(): CodeReviewDraft = CodeReviewDraft(
    comments = fromJson(comments),
    summary = summary,
    updatedAt = updatedAt?.let(Instant::fromEpochMilliseconds),
)
