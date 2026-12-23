package one.zerosixteen.stackconnect.core.deliveries

import one.zerosixteen.stackconnect.core.model.CodeActivityEvent
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.id
import kotlin.time.Duration
import kotlin.time.Instant

/** Where builds land. [analytics] is the `kind` parameter, [keyPrefix] starts the stored keys. */
enum class DeliveryStore(val analytics: String, internal val keyPrefix: String) {
    TEST_FLIGHT("testflight", "asc"),
    GOOGLE_PLAY("google_play", "play"),
    APP_DISTRIBUTION("app_distribution", "fad"),
}

/**
 * An app a repository delivers to.
 *
 * @param appId the id at App Store Connect, the package name or the Firebase app id
 */
data class DeliveryApp(
    val store: DeliveryStore,
    val accountId: String,
    val appId: String,
    val name: String,
    val iconUrl: String? = null,
    val platform: String? = null,
    val firebaseProjectId: String? = null,
) {
    /** What the builds, the memory and the matches are kept by. The same as on iOS. */
    val key: String get() = "${store.keyPrefix}.$accountId.$appId"
}

/** What the sync stored of one watched repository. The [events] date the push. */
data class DeliveryRepositoryRuns(
    val accountId: String,
    val repository: CodeRepository,
    val runs: List<CodePipelineRun>,
    val events: List<CodeActivityEvent> = emptyList(),
)

/**
 * A build of any store. When it arrived is a window: Google Play only tells that a version code was absent at one sync
 * and there at the next.
 */
data class DeliveryStoreBuild(
    val id: String,
    val appKey: String,
    val version: String? = null,
    val buildNumber: String? = null,
    val earliest: Instant,
    val latest: Instant,
    val state: State,
    /** When a sync saw the processing end. */
    val processedAt: Instant? = null,
    /** On Google Play. */
    val track: String? = null,
    val consoleUrl: String? = null,
) {
    enum class State { PROCESSING, READY, FAILED }

    val readyAt: Instant get() = processedAt ?: latest
}

/** Where one delivery landed. A run that builds several apps has several. */
data class DeliveryTarget(val app: DeliveryApp, val build: DeliveryStoreBuild) {
    val store: DeliveryStore get() = app.store

    /** `3.6.0 (2041)`, or the part that is known. */
    val versionLabel: String?
        get() = when {
            build.version == null -> build.buildNumber
            build.buildNumber == null -> build.version
            else -> "${build.version} (${build.buildNumber})"
        }
}

/** [analytics] is the `state` parameter. */
enum class DeliveryState(val analytics: String) {
    RUNNING("running"),

    /** The run ended well and the store does not have the build yet. */
    WAITING_FOR_STORE("waiting"),
    PROCESSING("processing"),
    READY("ready"),
    FAILED("failed"),
    ;

    val isInProgress: Boolean get() = this != READY && this != FAILED
}

/** In the order they happen. */
enum class DeliveryStageKind { PUSH, CI, UPLOAD, PROCESSING, READY }

enum class DeliveryStageStatus {
    DONE,
    CURRENT,
    FAILED,
    NOT_STARTED,

    /** Not every store processes a build. */
    SKIPPED,
}

data class DeliveryStage(
    val kind: DeliveryStageKind,
    val status: DeliveryStageStatus,
    val startedAt: Instant? = null,
    val endedAt: Instant? = null,
)

/** One run followed until its build is in a store. Always worked out from stored data, never stored itself. */
data class Delivery(
    val id: String,
    val accountId: String,
    val repository: CodeRepository,
    val run: CodePipelineRun,
    /** What the repository delivers to, also before a build is found. */
    val apps: List<DeliveryApp>,
    /** By the name of the app. */
    val targets: List<DeliveryTarget>,
    val state: DeliveryState,
    /** Always the five. */
    val stages: List<DeliveryStage>,
    val endedAt: Instant? = null,
) {
    /** The one that failed, the one happening now, or the last one once it is ready. */
    val currentStage: DeliveryStage?
        get() = stages.firstOrNull { it.status == DeliveryStageStatus.FAILED }
            ?: stages.firstOrNull { it.status == DeliveryStageStatus.CURRENT }
            ?: stages.last().takeIf { state == DeliveryState.READY }

    /** `null` when it goes to more than one. */
    val store: DeliveryStore?
        get() = targets
            .map { it.store }
            .ifEmpty { apps.map { it.store } }
            .distinct()
            .singleOrNull()

    val startedAt: Instant get() = run.startedAt ?: Instant.DISTANT_PAST

    /** The id of its card on Now. Another state is another event, so it has another id. */
    val cardId: String
        get() = "today.delivery.$id" + when (state) {
            DeliveryState.READY -> ".ready"
            DeliveryState.FAILED -> ".failed"
            else -> ""
        }

    fun stage(kind: DeliveryStageKind): DeliveryStage = stages.first { it.kind == kind }

    /** From the push to the end, or to [now]. */
    fun totalDuration(now: Instant): Duration =
        ((endedAt ?: now) - (stage(DeliveryStageKind.PUSH).startedAt ?: startedAt)).coerceAtLeast(Duration.ZERO)

    companion object {
        fun id(accountId: String, repositoryId: String, runId: String): String = "$accountId.$repositoryId.$runId"
    }
}

val Delivery.repositoryId: String get() = repository.id
