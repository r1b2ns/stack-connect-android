package one.zerosixteen.stackconnect.core.now

import one.zerosixteen.stackconnect.core.deliveries.Delivery
import one.zerosixteen.stackconnect.core.deliveries.DeliveryState
import one.zerosixteen.stackconnect.core.model.CertificateModel
import one.zerosixteen.stackconnect.core.model.CodeActivityEvent
import one.zerosixteen.stackconnect.core.model.CodeActivityKind
import one.zerosixteen.stackconnect.core.model.CodeComment
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodePipelineRunProgress
import one.zerosixteen.stackconnect.core.model.CodePipelineStatus
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeTag
import one.zerosixteen.stackconnect.core.model.NowWidgetKind
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.isLive
import one.zerosixteen.stackconnect.core.model.pipelineStatus
import kotlin.time.Instant

/**
 * The parts of the feed, in the order of a new board.
 *
 * @param limit how many cards the widget shows
 * @param rank which card stays when the same event is in two sections: the lower one
 */
enum class NowSection(val kind: NowWidgetKind, val limit: Int, internal val rank: Int) {
    LIVE(NowWidgetKind.LIVE, limit = LIST_LIMIT, rank = 1),
    ATTENTION(NowWidgetKind.ATTENTION, limit = LIST_LIMIT, rank = 0),
    NUMBERS(NowWidgetKind.NUMBERS, limit = 6, rank = 4),
    ACTIVITY(NowWidgetKind.ACTIVITY, limit = LIST_LIMIT, rank = 3),
    REVIEWS(NowWidgetKind.REVIEWS, limit = LIST_LIMIT, rank = 2),
    ;

    val isDismissible: Boolean get() = this == LIVE || this == ATTENTION

    /** For the `section` parameter. */
    val analyticsValue: String get() = name.lowercase()
}

/** How many items a list widget shows on the board. */
const val LIST_LIMIT: Int = 4

/** The account a card came from. */
data class NowSource(val provider: ProviderType, val accountId: String)

/**
 * One card of the feed, built from what is stored and never stored itself.
 *
 * @param id names one occurrence: another state of the same thing is another card, which a dismissal does not hide
 * @param priority the higher first, then the newer
 * @param dedupeKey the same event seen through two accounts shows once
 * @param supersedes the keys of the cards this one stands for
 * @param crashSpikeVersion a low review that may be about the crashes of this version
 */
data class NowCard(
    val id: String,
    val section: NowSection,
    val priority: Int,
    val date: Instant,
    val source: NowSource,
    val content: NowCardContent,
    val destination: NowDestination,
    val dedupeKey: String? = null,
    val supersedes: Set<String> = emptySet(),
    val crashSpikeVersion: String? = null,
) {
    /** A sign-in to do again only leaves once the account works. */
    val isDismissible: Boolean get() = section.isDismissible && content !is NowCardContent.SignInRequired
}

/** What a card says. No texts and no colors: the screens and the widgets choose them. */
sealed interface NowCardContent {
    /** For the `kind` parameter. */
    val analyticsKind: String

    data class Release(val stage: Stage, val entry: ReleaseEntry) : NowCardContent {
        enum class Stage(val analytics: String) {
            IN_REVIEW("version_in_review"),
            REJECTED("version_rejected"),
            AWAITING_RELEASE("awaiting_release"),
            ROLLOUT("rollout"),
        }

        override val analyticsKind get() = stage.analytics
    }

    data class TestFlightBuild(
        val appName: String,
        val iconUrl: String?,
        val platform: NowPlatform?,
        val version: String?,
        val buildNumber: String?,
        val state: State,
    ) : NowCardContent {
        enum class State { PROCESSING, READY, FAILED }

        override val analyticsKind get() = "testflight_" + state.name.lowercase()
    }

    data class Review(val entry: ReviewEntry) : NowCardContent {
        override val analyticsKind get() = if (entry.isLow) "low_rating_review" else "review"
    }

    data class RemoteConfigPublished(val projectName: String, val version: String?, val parameterCount: Int) : NowCardContent {
        override val analyticsKind get() = "remote_config_published"
    }

    data class Metric(val metric: NowMetric) : NowCardContent {
        override val analyticsKind get() = metric.kind.analytics
    }

    /** @param progress the stages of a live run, `null` when they are not known */
    data class PipelineRun(
        val run: CodePipelineRun,
        val repository: CodeRepository,
        val accountId: String,
        val progress: CodePipelineRunProgress? = null,
    ) : NowCardContent {
        override val analyticsKind
            get() = when (run.pipelineStatus) {
                CodePipelineStatus.RUNNING -> "pipeline_running"
                CodePipelineStatus.QUEUED -> "pipeline_queued"
                CodePipelineStatus.FAILED -> "pipeline_failed"
                else -> "pipeline_finished"
            }
    }

    data class Tag(val tag: CodeTag, val repository: CodeRepository) : NowCardContent {
        override val analyticsKind get() = "code_tag"
    }

    /** @param comments the newest first, never empty */
    data class Comments(val repository: CodeRepository, val number: Int, val title: String?, val comments: List<CodeComment>) :
        NowCardContent {
        override val analyticsKind get() = "pull_request_comments"
    }

    /** @param count the pushes folded into this card */
    data class Activity(val event: CodeActivityEvent, val repository: CodeRepository, val count: Int = 1) : NowCardContent {
        override val analyticsKind
            get() = when (event.kind) {
                CodeActivityKind.PUSH -> "code_push"
                CodeActivityKind.MERGE -> "code_merge"
                CodeActivityKind.PULL_REQUEST_OPENED -> "pull_request_opened"
                CodeActivityKind.TAG -> "code_tag"
                CodeActivityKind.RELEASE -> "code_release"
                CodeActivityKind.COMMENT -> "pull_request_comments"
                CodeActivityKind.UNKNOWN -> "unknown"
            }
    }

    data class DeliveryProgress(val delivery: Delivery) : NowCardContent {
        override val analyticsKind
            get() = "delivery_" + when (delivery.state) {
                DeliveryState.WAITING_FOR_STORE -> "waiting"
                else -> delivery.state.name.lowercase()
            }
    }

    /**
     * @param daysLeft by the calendar: 0 is today, below it the days since it ended
     * @param profileNames the profiles that stop working with it
     */
    data class CertificateExpiry(
        val certificate: CertificateModel,
        val expiresAt: Instant,
        val isExpired: Boolean,
        val daysLeft: Int,
        val profileNames: List<String>,
    ) : NowCardContent {
        override val analyticsKind get() = if (isExpired) "certificate_expired" else "certificate_expiring"

        val isUrgent: Boolean get() = isExpired || daysLeft <= URGENT_DAYS
    }

    /** @param linkedAppIds the store apps whose low reviews may be about it */
    data class CrashSpikeFound(
        val projectName: String,
        val spike: CrashSpike,
        val windowStart: Instant,
        val linkedAppIds: Set<String> = emptySet(),
    ) : NowCardContent {
        override val analyticsKind get() = "crash_spike"
    }

    data class SignInRequired(val accountName: String, val login: Login, val isMissing: Boolean) : NowCardContent {
        enum class Login { APPLE_ID, GOOGLE }

        override val analyticsKind get() = "sign_in_required"
    }
}

/** From here on an expiry is red. */
const val URGENT_DAYS: Int = 7

/** One tile of the numbers. */
data class NowMetric(
    val kind: Kind,
    /** Units, a rating from 1 to 5, or a share from 0 to 1 for the crash-free users. */
    val value: Double,
    /** The Firebase project it is about; `null` for a total. */
    val scope: String? = null,
    val awaitingReview: Int = 0,
    val runs: RunCounts? = null,
) {
    enum class Kind(val analytics: String) {
        DOWNLOADS("metric_downloads"),
        AVERAGE_RATING("metric_average_rating"),
        ACTIVE_NOW("metric_active_now"),
        USERS("metric_users"),
        CRASH_FREE_USERS("metric_crash_free_users"),
        OPEN_PULL_REQUESTS("metric_open_pull_requests"),
        PIPELINES("metric_pipelines_24h"),
    }
}

data class RunCounts(val passed: Int = 0, val failed: Int = 0, val running: Int = 0) {
    val total: Int get() = passed + failed + running

    companion object {
        fun of(runs: List<CodePipelineRun>): RunCounts = RunCounts(
            passed = runs.count { it.pipelineStatus == CodePipelineStatus.SUCCEEDED },
            failed = runs.count { it.pipelineStatus == CodePipelineStatus.FAILED },
            running = runs.count { it.isLive },
        )
    }
}
