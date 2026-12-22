package one.zerosixteen.stackconnect.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.time.Instant

/**
 * Favorite / archived marks of apps restored from a backup, waiting for their cache rows : the `AppModel` and
 * `GooglePlayAppItem` caches are not backed up, so the marks are applied once the first sync of their account
 * wrote the rows. Entries expire after 30 days.
 */
@Serializable
data class BackupPendingAppFlags(
    val entries: List<BackupPendingAppFlagsEntry> = emptyList(),
)

@Serializable
data class BackupWatchedRepositoryDTO(
    val accountId: String,
    val host: CodeHostKind,
    /** `CodeRepository.id` ("github:owner/name"). */
    val repositoryId: String,
    /** `CodeRepository.fullPath`. */
    val repositoryName: String,
    val scope: CIPushScope,
)

/**
 * An App Store Connect app with an alert or revenue hook on: which account, which app. The hook itself is
 * device-bound and made again on import.
 */
@Serializable
data class BackupPushAppDTO(
    val accountId: String,
    /** The App Store Connect app id (`AppModel.id`). */
    val appId: String,
)

/** A Google Play account with revenue alerts on. */
@Serializable
data class BackupGooglePlayRevenueDTO(
    val accountId: String,
    val apps: List<BackupPushPlayApp> = emptyList(),
    /**
     * Raw `GooglePlayRevenueCategory` values; a missing one takes its default, an unknown one is ignored on
     * import.
     */
    val categories: Map<String, Boolean> = emptyMap(),
)

/**
 * The push settings of a restored backup still to send to the relay : the alert categories, the followed
 * repositories, the App Store Connect apps with alerts or revenue alerts on and the Google Play accounts with
 * revenue alerts on, remapped to this device's account ids. Hooks are device-bound, so they are created again
 * under this device's relay identity.
 */
@Serializable
data class BackupPendingPush(
    /** `PushAlertPreferencesRecord.categories`; null once sent. */
    val alertCategories: Map<String, Boolean>? = null,
    val watchedRepositories: List<BackupWatchedRepositoryDTO> = emptyList(),
    val appStoreApps: List<BackupPushAppDTO> = emptyList(),
    val appStoreRevenueApps: List<BackupPushAppDTO> = emptyList(),
    val googlePlayRevenue: List<BackupGooglePlayRevenueDTO> = emptyList(),
)

@Serializable
data class BackupPendingAppFlagsEntry(
    val flags: BackupAppFlagsDTO,
    val addedAt: Instant,
)

@Serializable
data class BackupAppFlagsDTO(
    val store: BackupAppStore,
    val accountId: String,
    val appId: String,
    val isFavorite: Boolean = false,
    val isArchived: Boolean = false,
)

@Serializable
enum class BackupAppStore {
    @SerialName("appStore")
    APP_STORE,

    @SerialName("googlePlay")
    GOOGLE_PLAY,
}

@Serializable
data class BackupPushPlayApp(
    val packageName: String,
    val name: String,
)
