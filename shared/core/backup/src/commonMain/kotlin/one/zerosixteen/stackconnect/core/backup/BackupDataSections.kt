package one.zerosixteen.stackconnect.core.backup

import kotlinx.serialization.Serializable
import one.zerosixteen.stackconnect.core.model.BackupGooglePlayRevenueDTO
import one.zerosixteen.stackconnect.core.model.BackupPushAppDTO
import one.zerosixteen.stackconnect.core.model.BackupWatchedRepositoryDTO
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.OtpAlgorithm
import one.zerosixteen.stackconnect.core.model.ReplyTemplateModel
import kotlin.time.Instant

@Serializable
data class BackupAnnotations(
    @Serializable(with = LossyListSerializer::class) val records: List<BackupRecord> = emptyList(),
    @Serializable(with = LossyListSerializer::class) val appFlags: List<BackupAppFlags> = emptyList(),
    @Serializable(with = LossyListSerializer::class) val firebaseMenuOrders: List<BackupFirebaseMenuOrder> = emptyList(),
    @Serializable(with = LossyListSerializer::class) val analyticsReports: List<BackupAnalyticsReports> = emptyList(),
)

@Serializable
data class BackupRecord(
    val storageKey: String,
    val recordId: String,
    val accountId: String,
    val isFavorite: Boolean,
    val isArchived: Boolean,
    val sortIndex: Int? = null,
    val menuOrder: List<String>? = null,
    @Serializable(with = BackupDateSerializer::class) val updatedAt: Instant,
)

/** iOS keeps the marks of an app with the app, not as a record, and reads them from here. */
@Serializable
data class BackupAppFlags(
    val store: String,
    val accountId: String,
    val appId: String,
    val isFavorite: Boolean,
    val isArchived: Boolean,
) {
    companion object {
        const val APP_STORE = "appStore"
        const val GOOGLE_PLAY = "googlePlay"
    }
}

@Serializable
data class BackupFirebaseMenuOrder(val projectId: String, val orderedItems: List<String>)

@Serializable
data class BackupAnalyticsReports(val appId: String, val favorites: List<String>, val hidden: List<String>)

/** What is on, never the hooks: they belong to the device that made them. */
@Serializable
data class BackupPush(
    val alertCategories: Map<String, Boolean>? = null,
    @Serializable(with = LossyListSerializer::class) val googlePlayReleaseAlerts: List<BackupReleaseAlerts> = emptyList(),
    @Serializable(with = LossyListSerializer::class) val watchedRepositories: List<BackupWatchedRepositoryDTO> = emptyList(),
    @Serializable(with = LossyListSerializer::class) val appStoreApps: List<BackupPushAppDTO> = emptyList(),
    @Serializable(with = LossyListSerializer::class) val appStoreRevenueApps: List<BackupPushAppDTO> = emptyList(),
    @Serializable(with = LossyListSerializer::class) val googlePlayRevenue: List<BackupGooglePlayRevenueDTO> = emptyList(),
) {
    /** A host of a newer version cannot be followed here. */
    internal val knownRepositories get() = watchedRepositories.filter { it.host != CodeHostKind.UNKNOWN }
}

@Serializable
data class BackupReleaseAlerts(val accountId: String, val isOn: Boolean)

@Serializable
data class BackupCodeRepository(
    val accountId: String,
    val repositoryId: String,
    val isFavorite: Boolean,
    val isArchived: Boolean,
    val sortIndex: Int? = null,
)

/** A two-factor code. [secret] is its raw key in Base64, not the Base32 of the setup key. */
@Serializable
data class BackupCode(
    val id: String,
    val issuer: String,
    val accountName: String,
    val secret: String,
    val algorithm: String,
    val digits: Int,
    val period: Double,
    val sortOrder: Int,
    val linkedAccountId: String? = null,
    @Serializable(with = BackupDateSerializer::class) val createdAt: Instant,
) {
    init {
        // Another algorithm would give wrong codes.
        require(OtpAlgorithm.entries.any { it.raw == algorithm })
        require(period >= 1 && digits in codeLengths)
    }

    override fun toString(): String = "BackupCode(…)"

    companion object {
        private val codeLengths = 6..8
    }
}

/** What was never changed is absent: the new device keeps its own default. */
@Serializable
data class BackupPreferences(
    val preReviewChecklistEnabled: Boolean? = null,
    val analyticsEnabled: Boolean? = null,
    val appLockEnabled: Boolean? = null,
    val appLockInterval: Int? = null,
    val authenticatorHideCodes: Boolean? = null,
    val authenticatorGroupByLinkedAccount: Boolean? = null,
    val networkAuditRetentionDays: Int? = null,
    val networkAuditFullBodies: Boolean? = null,
    /** Only in files of earlier versions. Never written. */
    val onboardingProfile: String? = null,
    @Serializable(with = LossyListSerializer::class) val replyTemplates: List<BackupReplyTemplate> = emptyList(),
)

@Serializable
data class BackupReplyTemplate(
    val id: String,
    val accountId: String,
    val title: String,
    val body: String,
    @Serializable(with = BackupDateSerializer::class) val createdAt: Instant,
    @Serializable(with = BackupDateSerializer::class) val updatedAt: Instant,
) {
    constructor(template: ReplyTemplateModel) :
        this(template.id, template.accountId, template.title, template.body, template.createdAt, template.updatedAt)
}
