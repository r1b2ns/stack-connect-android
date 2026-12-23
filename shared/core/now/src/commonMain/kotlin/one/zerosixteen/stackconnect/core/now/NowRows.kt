package one.zerosixteen.stackconnect.core.now

import one.zerosixteen.stackconnect.core.model.AppStoreState
import one.zerosixteen.stackconnect.core.model.BetaFeedbackModel
import one.zerosixteen.stackconnect.core.model.CertificateModel
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodePipelineStatus
import one.zerosixteen.stackconnect.core.model.CodePullRequest
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseLifecycleState
import one.zerosixteen.stackconnect.core.model.ProvisioningProfileModel
import one.zerosixteen.stackconnect.core.model.id
import kotlin.time.Instant

/** One item of a widget that is not a card of the feed. No texts and no colors, like [NowCard]. */
sealed interface NowRow {
    val id: String

    /** `null` for the facts of a project, which can come from several. */
    val accountId: String?
    val destination: NowDestination
}

/** @param stage in the order of the list */
data class ReleaseRow(val entry: ReleaseEntry, val stage: Stage, override val destination: NowDestination) : NowRow {
    enum class Stage { REJECTED, IN_REVIEW, WAITING_FOR_REVIEW, AWAITING_RELEASE, ROLLOUT, PUBLISHED }

    override val id get() = "release.${entry.id}.${stage.name}"
    override val accountId get() = entry.accountId

    internal companion object {
        fun stage(entry: ReleaseEntry): Stage = when (val status = entry.status) {
            is ReleaseStatus.Rollout -> Stage.ROLLOUT

            is ReleaseStatus.AppStore -> when {
                entry.isRejected -> Stage.REJECTED
                status.state == AppStoreState.IN_REVIEW -> Stage.IN_REVIEW
                status.state in awaitingStates -> Stage.AWAITING_RELEASE
                else -> Stage.WAITING_FOR_REVIEW
            }

            is ReleaseStatus.Play -> when (status.state) {
                GooglePlayReleaseLifecycleState.NotApproved -> Stage.REJECTED
                GooglePlayReleaseLifecycleState.NotSentForReview -> Stage.WAITING_FOR_REVIEW
                GooglePlayReleaseLifecycleState.ApprovedNotPublished -> Stage.AWAITING_RELEASE
                GooglePlayReleaseLifecycleState.Published -> Stage.PUBLISHED
                else -> Stage.IN_REVIEW
            }
        }

        private val awaitingStates = setOf(
            AppStoreState.PENDING_APPLE_RELEASE,
            AppStoreState.PENDING_DEVELOPER_RELEASE,
            AppStoreState.ACCEPTED,
            AppStoreState.READY_FOR_SALE,
        )
    }
}

data class BetaFeedbackRow(
    val feedback: BetaFeedbackModel,
    override val accountId: String,
    val appId: String,
    val appName: String,
    val iconUrl: String?,
    val platform: NowPlatform?,
    val date: Instant,
    override val destination: NowDestination,
) : NowRow {
    override val id get() = "feedback.$accountId.$appId.${feedback.id}"
}

/** @param daysLeft by the calendar, below 0 once it ended */
data class ExpirationRow(
    val asset: Asset,
    override val accountId: String,
    val expiresAt: Instant,
    val isExpired: Boolean,
    val daysLeft: Int,
    override val destination: NowDestination,
) : NowRow {
    sealed interface Asset {
        /** @param profileCount the profiles that stop working with it */
        data class Certificate(val certificate: CertificateModel, val profileCount: Int) : Asset

        data class Profile(val profile: ProvisioningProfileModel) : Asset
    }

    override val id
        get() = "expiration." + when (asset) {
            is Asset.Certificate -> "certificate.$accountId.${asset.certificate.id}"
            is Asset.Profile -> "profile.$accountId.${asset.profile.id}"
        }

    val isUrgent: Boolean get() = isExpired || daysLeft <= URGENT_DAYS
}

/**
 * @param branch `null` when the runs are of several
 * @param strip how the last runs ended, the oldest first
 */
data class PipelineHealthRow(
    val repository: CodeRepository,
    override val accountId: String,
    val branch: String?,
    val strip: List<CodePipelineStatus>,
    val latest: CodePipelineStatus,
    val latestAt: Instant?,
) : NowRow {
    override val id get() = "pipelines.$accountId.${repository.id}"
    override val destination: NowDestination get() = NowDestination.PipelineRuns(accountId, repository.id)

    /** Of those that passed or failed; `null` without any. */
    val passShare: Double?
        get() {
            val passed = strip.count { it == CodePipelineStatus.SUCCEEDED }
            val ended = passed + strip.count { it == CodePipelineStatus.FAILED }
            return if (ended == 0) null else passed.toDouble() / ended
        }

    companion object {
        const val STRIP = 10
    }
}

data class PullRequestRow(
    val pullRequest: CodePullRequest,
    val repository: CodeRepository,
    override val accountId: String,
    val role: Role,
) : NowRow {
    enum class Role { REVIEW_REQUESTED, MINE, OTHER }

    override val id get() = "pull.$accountId.${repository.id}.${pullRequest.number}"
    override val destination: NowDestination get() = NowDestination.PullRequest(accountId, repository.id, pullRequest.number)
}

/** One run of the last day. */
data class PipelineRunRow(val run: CodePipelineRun, val repository: CodeRepository, override val accountId: String, val date: Instant) :
    NowRow {
    override val id get() = "run.$accountId.${repository.id}.${run.id}"
    override val destination: NowDestination get() = NowDestination.PipelineRun(accountId, repository.id, run.id)
}

/** What a project says about itself. */
sealed interface ProjectFact : NowRow {
    override val accountId get() = null

    data class Version(val releases: List<ReleaseRow>, override val destination: NowDestination) : ProjectFact {
        override val id get() = "version"
    }

    data class Pipelines(val counts: RunCounts, override val destination: NowDestination) : ProjectFact {
        override val id get() = "pipelines"
    }

    data class Reviews(val average: Double?, val count: Int, val unreplied: Int, override val destination: NowDestination) : ProjectFact {
        override val id get() = "reviews"
    }
}

/** @param facts empty once the project is gone */
data class ProjectSpotlight(val projectId: String, val name: String, val facts: List<ProjectFact>)
