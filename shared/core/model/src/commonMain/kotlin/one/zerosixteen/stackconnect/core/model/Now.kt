package one.zerosixteen.stackconnect.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.time.Instant

/** One widget on Now. */
@Serializable
data class NowWidgetConfiguration(
    val id: String,
    val kind: NowWidgetKind,
    /** Kinds that read one Firebase project or one project pin it here; null otherwise. */
    val target: NowWidgetTarget? = null,
)

/** Now's widgets in screen order. Saved by `NowWidgetLayoutStore` under `now.widgetLayout`. */
@Serializable
data class NowWidgetLayout(
    val version: Int,
    /**
     * Order on screen. Live is an ordinary entry: it can be moved or removed, and no kind is duplicated (one per
     * kind, except the kinds that pin a target: one per target).
     */
    val widgets: List<NowWidgetConfiguration> = emptyList(),
)

/**
 * When each pull / merge request's comments screen was last opened (by `TodayPullRequestTarget.readKey`), so the
 * screen can tell the comments written since. Saved through the database under
 * `today.pullRequestComments.readState`.
 */
@Serializable
data class PullRequestCommentsReadState(
    val lastOpenedAt: Map<String, Instant> = emptyMap(),
)

/**
 * What Today remembers about deliveries between syncs (`today.deliveries`): which runs, workflows on a branch,
 * repositories and apps were matched to a store build (so a `main` run of a workflow that delivered before is a
 * delivery from its first minute, and the sync keeps reading the builds of an app it matched), and which
 * deliveries already ended (notified once).
 */
@Serializable
data class DeliveryMemory(
    /** `runKey` → last matched. */
    val matchedRuns: Map<String, Instant> = emptyMap(),
    /** `workflowBranchKey` → last matched. */
    val matchedWorkflowBranches: Map<String, Instant> = emptyMap(),
    /** `CodeRepository.id` → last matched. */
    val matchedRepositories: Map<String, Instant> = emptyMap(),
    /** `DeliveryApp.key` → last matched. */
    val matchedApps: Map<String, Instant> = emptyMap(),
    /** `Delivery.id` → when it was first seen ended (ready or failed). */
    val endedDeliveries: Map<String, Instant> = emptyMap(),
    /** The first time deliveries were recorded: deliveries already ended then are never notified. */
    val initializedAt: Instant? = null,
)

/** One TestFlight build, as the delivery step keeps it. */
@Serializable
data class DeliveryTestFlightBuild(
    val id: String,
    /** CFBundleVersion ("2041"). */
    val buildNumber: String? = null,
    /** The pre-release version ("3.6.0"). */
    val version: String? = null,
    /** `PROCESSING`, `FAILED`, `INVALID` or `VALID`. */
    val processingState: String? = null,
    val uploadedDate: Instant? = null,
    val platform: String? = null,
    val iconUrl: String? = null,
    val isExpired: Boolean = false,
    /** When a sync or a poll saw processing end; null when the build was first seen already processed. */
    val processedAt: Instant? = null,
)

/**
 * The recent TestFlight builds of one App Store app a watched repository delivers to
 * (`delivery.testflight.<accountId>.<appId>`), written by the sync's delivery step (`DeliveryTargetsSync`) and
 * by Today's live refresh of a processing build. Removed with the account.
 */
@Serializable
data class DeliveryTestFlightBuilds(
    val accountId: String,
    val appId: String,
    /** Newest first, at most `limit`. */
    val builds: List<DeliveryTestFlightBuild> = emptyList(),
    val fetchedAt: Instant,
)

/** One Firebase App Distribution release. The signed download address is never kept. */
@Serializable
data class AppDistributionRelease(
    /** The last segment of `projects/{n}/apps/{app}/releases/{id}`. */
    val id: String,
    /** versionName / CFBundleShortVersionString. */
    val displayVersion: String? = null,
    /** versionCode / CFBundleVersion. */
    val buildVersion: String? = null,
    val createTime: Instant,
    val consoleUrl: String? = null,
)

/**
 * The recent releases of one Firebase app, as the delivery step stores them
 * (`delivery.appdistribution.<accountId>.<firebaseAppId>`). Removed with the account.
 */
@Serializable
data class DeliveryAppDistributionReleases(
    val accountId: String,
    val appId: String,
    /** Newest first. */
    val releases: List<AppDistributionRelease> = emptyList(),
    val fetchedAt: Instant,
)

@Serializable(with = NowWidgetKind.Serializer::class)
enum class NowWidgetKind(override val raw: String) : RawValued {
    LIVE("live"),
    ATTENTION("attention"),
    NUMBERS("numbers"),
    ACTIVITY("activity"),
    REVIEWS("reviews"),
    RELEASE_RADAR("releaseRadar"),
    RATINGS("ratings"),
    BETA_FEEDBACK("betaFeedback"),
    EXPIRATIONS("expirations"),
    PIPELINES_HEALTH("pipelinesHealth"),
    PULL_REQUESTS("pullRequests"),
    REALTIME("realtime"),
    STABILITY("stability"),
    REMOTE_CONFIG("remoteConfig"),
    PROJECT_SPOTLIGHT("projectSpotlight"),

    /** A kind of a newer version: kept in the layout, not drawn. */
    UNKNOWN("unknown"),
    ;

    internal object Serializer : RawEnumSerializer<NowWidgetKind>("NowWidgetKind", entries, UNKNOWN)
}

/** What a widget that reads one Firebase project or one user project is pinned to. */
@Serializable
sealed interface NowWidgetTarget {
    @Serializable
    @SerialName("firebaseProject")
    data class FirebaseProject(val accountId: String, val projectId: String) : NowWidgetTarget

    @Serializable
    @SerialName("project")
    data class Project(val id: String) : NowWidgetTarget
}

/**
 * A service's last answer for one item (an app, a Firebase project), so Now shows it at once and only asks
 * again when it is stale. [payload] is the JSON of the summary named by [key].
 */
@Serializable
data class ServiceSnapshotEntry(
    val accountId: String,
    val key: String,
    val payload: String,
    val fetchedAt: Instant,
)

object ServiceSnapshotKey {
    fun testFlight(accountId: String, appId: String): String = "testflight.$accountId.$appId"

    fun downloads(accountId: String, appId: String, period: DownloadsPeriod): String = "downloads.$accountId.$appId.${period.raw}"

    fun remoteConfig(accountId: String, projectId: String): String = "remoteconfig.$accountId.$projectId"
}

@Serializable(with = DownloadsPeriod.Serializer::class)
enum class DownloadsPeriod(override val raw: String) : RawValued {
    WEEK("week"),
    MONTH("month"),
    ;

    internal object Serializer : RawEnumSerializer<DownloadsPeriod>("DownloadsPeriod", entries, WEEK)
}

@Serializable
data class TestFlightSummary(
    val latestBuild: BuildModel? = null,
    val groupCount: Int,
    val externalGroupCount: Int,
    val testerCount: Int? = null,
    /** The newest crashes and screenshots; `null` when the account cannot read them. */
    val latestFeedback: List<BetaFeedbackModel>? = null,
)

@Serializable
data class RemoteConfigSummary(
    val versionNumber: String? = null,
    val updateTime: Instant? = null,
    val updatedBy: String? = null,
    val parameterCount: Int,
    val conditionCount: Int,
)

@Serializable
sealed interface AppStoreDownloadsResult {
    @Serializable
    @SerialName("units")
    data class Units(val units: Int, val processingDate: String? = null) : AppStoreDownloadsResult

    @Serializable
    @SerialName("reportsNotEnabled")
    data object ReportsNotEnabled : AppStoreDownloadsResult

    @Serializable
    @SerialName("awaitingData")
    data object AwaitingData : AppStoreDownloadsResult
}
