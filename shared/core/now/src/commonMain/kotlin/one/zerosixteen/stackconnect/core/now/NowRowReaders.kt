package one.zerosixteen.stackconnect.core.now

import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.BetaFeedbackKind
import one.zerosixteen.stackconnect.core.model.CodeHostRepositorySnapshot
import one.zerosixteen.stackconnect.core.model.CodePipelineStatus
import one.zerosixteen.stackconnect.core.model.FirebaseVersionStabilityRow
import one.zerosixteen.stackconnect.core.model.StackProject
import one.zerosixteen.stackconnect.core.model.StackProjectItem
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.model.isLive
import one.zerosixteen.stackconnect.core.model.key
import one.zerosixteen.stackconnect.core.model.pipelineStatus
import one.zerosixteen.stackconnect.core.model.profilesSignedBy
import one.zerosixteen.stackconnect.core.providers.codehosts.awaitsReviewFrom
import one.zerosixteen.stackconnect.core.providers.codehosts.codeRepositoryIdsMatch
import one.zerosixteen.stackconnect.core.providers.codehosts.isNamed
import java.time.ZoneId
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/** The rows of the widgets that are not made of cards, complete and in order. */
object NowRowReaders {
    private val feedbackAge = 30.days
    private const val WORST_VERSIONS = 3

    fun releases(data: NowData): List<ReleaseRow> {
        val appStore = (Releases.appStoreInReview(data) + Releases.appStoreAwaiting(data)).map { entry ->
            val stage = ReleaseRow.stage(entry)
            val destination = when {
                stage == ReleaseRow.Stage.REJECTED -> NowDestination.Submissions(entry.accountId, entry.appId)
                entry.versionId != null -> NowDestination.AppStoreVersion(entry.accountId, entry.appId, entry.versionId)
                else -> NowDestination.App(entry.provider, entry.accountId, entry.appId)
            }
            ReleaseRow(entry, stage, destination)
        }
        val play = Releases.playApps(data).flatMap { source ->
            val going = Releases.playInReview(source) + Releases.playAwaiting(source)
            (going + Releases.playPublished(source, going.mapTo(mutableSetOf()) { it.releaseKey })).map { entry ->
                ReleaseRow(entry, ReleaseRow.stage(entry), destination(entry, source))
            }
        }
        // Undated ones after the others: the sort keeps the order of both stores.
        return (appStore + play).sortedWith(
            compareBy<ReleaseRow> { it.stage }.thenByDescending { it.entry.changedAt ?: Instant.DISTANT_PAST },
        )
    }

    /** Google Play only shows a release the app has read with its tracks. */
    private fun destination(entry: ReleaseEntry, source: PlayAppReleases): NowDestination {
        val key = entry.releaseKey
        val isKnown = key != null && source.tracks
            ?.tracks
            .orEmpty()
            .any { track -> track.releases.any { it.key(track.track) == key } }
        return if (key != null && isKnown) {
            NowDestination.PlayRelease(entry.accountId, entry.appId, key)
        } else {
            NowDestination.PlayTracks(entry.accountId, entry.appId)
        }
    }

    fun betaFeedback(data: NowData): List<BetaFeedbackRow> = data.apps
        .filter { data.canView(it.accountId, AccountRuleResource.TEST_FLIGHT) }
        .flatMap { app ->
            val feedback = data.services[app.accountId to app.id]
                ?.testFlight
                ?.latestFeedback
                .orEmpty()
            feedback.mapNotNull { item ->
                val date = item.createdDate?.takeIf { data.now - it < feedbackAge } ?: return@mapNotNull null
                BetaFeedbackRow(
                    feedback = item,
                    accountId = app.accountId,
                    appId = app.id,
                    appName = app.name,
                    iconUrl = app.iconUrl,
                    platform = NowPlatform.of(item.appPlatform ?: app.platform),
                    date = date,
                    destination = NowDestination.BetaFeedback(app.accountId, app.id, item.kind == BetaFeedbackKind.CRASH, item.id),
                )
            }
        }.distinctBy { it.appId to it.feedback.id }
        .sortedWith(compareByDescending<BetaFeedbackRow> { it.date }.thenBy { it.id })

    fun expirations(data: NowData, zone: ZoneId): List<ExpirationRow> {
        fun row(asset: ExpirationRow.Asset, accountId: String, expiresAt: Instant?, destination: NowDestination): ExpirationRow? {
            if (expiresAt == null || (expiresAt - data.now).absoluteValue > EXPIRY_WINDOW) return null
            val days = daysBetween(data.now, expiresAt, zone)
            return ExpirationRow(asset, accountId, expiresAt, isExpired = expiresAt <= data.now, days, destination)
        }
        return data.signing
            .flatMap { assets ->
                val account = assets.accountId
                assets.certificates.mapNotNull { certificate ->
                    val asset = ExpirationRow.Asset.Certificate(certificate, assets.profilesSignedBy(certificate, data.now).size)
                    row(asset, account, certificate.expirationDate, NowDestination.Certificate(account, certificate.id))
                } + assets.profiles.mapNotNull { profile ->
                    val asset = ExpirationRow.Asset.Profile(profile)
                    row(asset, account, profile.expirationDate, NowDestination.Profile(account, profile.id))
                }
            }.distinctBy { row ->
                when (val asset = row.asset) {
                    is ExpirationRow.Asset.Certificate -> "certificate.${asset.certificate.id}"
                    is ExpirationRow.Asset.Profile -> "profile.${asset.profile.id}"
                }
            }.sortedWith(compareBy<ExpirationRow> { it.expiresAt }.thenBy { it.id })
    }

    fun pipelines(data: NowData): List<PipelineHealthRow> = data.repositories
        .distinctRepositories()
        .mapNotNull { pipelines(it) }
        .sortedWith(
            compareBy<PipelineHealthRow> { it.latest.urgency }.thenByDescending { it.latestAt ?: Instant.DISTANT_PAST }.thenBy { it.id },
        )

    private val CodePipelineStatus.urgency
        get() = when (this) {
            CodePipelineStatus.FAILED -> 0
            CodePipelineStatus.RUNNING, CodePipelineStatus.QUEUED -> 1
            else -> 2
        }

    private fun pipelines(snapshot: CodeHostRepositorySnapshot): PipelineHealthRow? {
        val runs = snapshot.runs.sortedWith(compareByDescending<_> { run -> run.endedAt ?: Instant.DISTANT_PAST })
        val latest = runs.firstOrNull() ?: return null
        val ended = runs.filter { !it.isLive }
        val onDefaultBranch = ended.filter { it.branch != null && it.branch == snapshot.repository.defaultBranch }
        return PipelineHealthRow(
            repository = snapshot.repository,
            accountId = snapshot.accountId,
            branch = snapshot.repository.defaultBranch.takeIf { onDefaultBranch.isNotEmpty() },
            strip = onDefaultBranch
                .ifEmpty { ended }
                .take(PipelineHealthRow.STRIP)
                .reversed()
                .map { it.pipelineStatus },
            latest = latest.pipelineStatus,
            latestAt = latest.endedAt,
        )
    }

    /** The newest first. Of the same one through two accounts, the account it asks for a review. */
    fun pullRequests(data: NowData): List<PullRequestRow> = data.repositories
        .flatMap { snapshot ->
            val user = data.codeUsers[snapshot.accountId]
            snapshot.pullRequests.filter { it.closure == null }.map { pull ->
                val role = when {
                    user != null && pull.awaitsReviewFrom(user) -> PullRequestRow.Role.REVIEW_REQUESTED
                    user != null && pull.author?.let(user::isNamed) == true -> PullRequestRow.Role.MINE
                    else -> PullRequestRow.Role.OTHER
                }
                PullRequestRow(pull, snapshot.repository, snapshot.accountId, role)
            }
        }.sortedBy { it.role }
        .distinctBy { it.repository.id to it.pullRequest.number }
        .sortedWith(compareByDescending<PullRequestRow> { it.pullRequest.createdAt ?: Instant.DISTANT_PAST }.thenBy { it.id })

    /** What the number of the pipelines counts, the newest first. */
    fun recentRuns(data: NowData): List<PipelineRunRow> = CodeCards
        .recentRuns(data)
        .map { (snapshot, run) -> PipelineRunRow(run, snapshot.repository, snapshot.accountId, run.startedAt ?: snapshot.fetchedAt) }
        .sortedWith(compareByDescending<PipelineRunRow> { it.date }.thenBy { it.id })

    /** The versions that crash the most, among those with enough users. */
    fun worstVersions(project: FirebaseProjectNumbers): List<FirebaseVersionStabilityRow> = project.versionStability
        ?.current
        .orEmpty()
        .filter { it.crashFreeRate != null && it.activeUsers >= CrashSpikes.MINIMUM_USERS }
        .sortedWith(
            compareBy<FirebaseVersionStabilityRow> { it.crashFreeRate }
                .thenByDescending { it.activeUsers }
                .thenBy { it.platform }
                .thenBy { it.appVersion },
        ).take(WORST_VERSIONS)

    fun spotlight(project: StackProject, data: NowData, releases: List<ReleaseRow>): ProjectSpotlight {
        val appIds = project.items.mapNotNullTo(mutableSetOf()) { it.storeApp }
        val opened = NowDestination.Project(project.id)
        val version = ProjectFact.Version(releases.filter { (it.entry.provider to it.entry.appId) in appIds }, opened)
        val repositories = data.repositories.filter { snapshot -> project.items.any { it.matches(snapshot) } }
        return ProjectSpotlight(
            projectId = project.id,
            name = project.name,
            facts = listOfNotNull(
                version,
                pipelinesFact(repositories, data.now),
                if (appIds.isEmpty()) null else reviewsFact(project, data, data.reviews.filter { (it.provider to it.appId) in appIds }),
            ),
        )
    }

    private val StackProjectItem.storeApp
        get() = when (this) {
            is StackProjectItem.AppStoreApp -> provider to appId
            is StackProjectItem.GooglePlayApp -> provider to packageName
            else -> null
        }

    private fun StackProjectItem.matches(snapshot: CodeHostRepositorySnapshot) = this is StackProjectItem.Repository &&
        accountId == snapshot.accountId &&
        codeRepositoryIdsMatch("${host.raw}:$path", snapshot.repository.id)

    private fun pipelinesFact(repositories: List<CodeHostRepositorySnapshot>, now: Instant): ProjectFact? {
        val first = repositories.firstOrNull() ?: return null
        val latest = repositories.associateWith { it.runs.latestEnded(now) }
        val failing = repositories.firstOrNull { snapshot ->
            latest[snapshot].orEmpty().any { it.pipelineStatus == CodePipelineStatus.FAILED }
        }
        val opened = failing ?: first
        return ProjectFact.Pipelines(
            counts = RunCounts.of(latest.values.flatten()).copy(running = repositories.sumOf { it.runs.count { run -> run.isLive } }),
            destination = NowDestination.PipelineRuns(opened.accountId, opened.repository.id),
        )
    }

    private fun reviewsFact(project: StackProject, data: NowData, reviews: List<ReviewEntry>): ProjectFact {
        val app = project.items.filterIsInstance<StackProjectItem.AppStoreApp>().firstNotNullOfOrNull { item ->
            data.apps.firstOrNull { it.id == item.appId && it.accountId == item.accountId } ?: data.apps.firstOrNull { it.id == item.appId }
        }
        return ProjectFact.Reviews(
            average = RatingsSummary.of(reviews).average,
            count = reviews.size,
            unreplied = reviews.count { !it.hasReply },
            destination = if (app == null) NowDestination.AllReviews else NowDestination.AppReviews(app.accountId, app.id),
        )
    }
}
