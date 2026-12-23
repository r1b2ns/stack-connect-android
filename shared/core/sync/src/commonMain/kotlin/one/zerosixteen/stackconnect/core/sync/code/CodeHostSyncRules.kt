package one.zerosixteen.stackconnect.core.sync.code

import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.AppError.Refused.Reason
import one.zerosixteen.stackconnect.core.model.CodeActivityEvent
import one.zerosixteen.stackconnect.core.model.CodeHostRepositorySnapshot
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodePipelineRunProgress
import one.zerosixteen.stackconnect.core.model.CodePipelineState
import one.zerosixteen.stackconnect.core.model.CodePullRequest
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeTag
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.model.isLive
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/** What the code host sync decides, without reading anything. The same rules as on iOS. */
internal object CodeHostSyncRules {
    const val RECENT_REPOSITORIES = 5
    const val WATCHED_REPOSITORIES = 15
    const val LIVE_RUNS = 5

    /** Comments and events kept for each repository. */
    const val ACTIVITY_ITEMS = 50
    private val activityWindow = 3.days

    /** Events of GitHub arrive up to six hours late, with the time they happened. */
    private val activityOverlap = 6.hours

    /** The favorites, then the most recently active, without the archived ones. */
    fun watched(repositories: List<CodeRepository>, favorites: Set<String>, archived: Set<String>): List<CodeRepository> {
        val candidates = repositories
            .filterNot { it.id in archived }
            .sortedWith(compareByDescending<CodeRepository> { it.lastActivityAt ?: Instant.DISTANT_PAST }.thenBy { it.id })
        val (chosen, others) = candidates.partition { it.id in favorites }
        return (chosen + others.take(RECENT_REPOSITORIES)).distinctBy { it.id }.take(WATCHED_REPOSITORIES)
    }

    /** The token, the connection or the limits of the host: nothing else of the account would work either. */
    fun failsAccount(error: AppError): Boolean = when (error) {
        is AppError.Unauthorized, is AppError.RateLimited, is AppError.Offline, is AppError.Network, is AppError.Storage -> true
        is AppError.Refused -> error.reason in setOf(Reason.HOST_NOT_FOUND, Reason.HOST_NOT_AVAILABLE, Reason.MISSING_CREDENTIALS)
        else -> false
    }

    /** The live runs whose jobs are read: running before queued, then the newest. With the index of their snapshot. */
    fun runsToFollow(snapshots: List<CodeHostRepositorySnapshot>): List<Pair<Int, CodePipelineRun>> = snapshots
        .flatMapIndexed { index, snapshot -> snapshot.runs.filter { it.isLive }.map { index to it } }
        .sortedWith(
            compareBy<Pair<Int, CodePipelineRun>> { (_, run) -> if (run.state == CodePipelineState.RUNNING) 0 else 1 }
                .thenByDescending { (_, run) -> run.startedAt ?: Instant.DISTANT_PAST }
                .thenBy { (_, run) -> run.id },
        ).take(LIVE_RUNS)

    /** A run that ended drops its progress. */
    fun keptProgress(previous: Map<String, CodePipelineRunProgress>?, runs: List<CodePipelineRun>): Map<String, CodePipelineRunProgress>? {
        val live = runs.filter { it.isLive }.mapTo(mutableSetOf()) { it.id }
        return previous?.filterKeys { it in live }?.ifEmpty { null }
    }

    fun activitySince(lastRead: Instant?, now: Instant): Instant {
        val floor = now - activityWindow
        return if (lastRead == null) floor else maxOf(floor, lastRead - activityOverlap)
    }

    /** What was just read wins over what was stored. */
    fun <T> merged(fresh: List<T>, previous: List<T>, id: (T) -> String, date: (T) -> Instant): List<T> = (fresh + previous)
        .distinctBy(id)
        .sortedWith(compareByDescending(date).thenByDescending(id))
        .take(ACTIVITY_ITEMS)

    /** The events of GitHub come without the title of their pull request. */
    fun withTitles(events: List<CodeActivityEvent>, pullRequests: List<CodePullRequest>): List<CodeActivityEvent> {
        val titles = pullRequests.asReversed().associate { it.number to it.title }
        return events.map { event -> if (event.title.isNullOrEmpty()) event.copy(title = titles[event.number] ?: event.title) else event }
    }

    /** The tags of the first sync are not news, whatever their number. */
    fun tagsFirstSeen(
        tags: List<CodeTag>,
        previous: CodeHostRepositorySnapshot?,
        now: Instant,
    ): Map<String, Instant> = tags.associate { tag ->
        tag.name to if (previous == null) Instant.DISTANT_PAST else previous.tagsFirstSeenAt[tag.name] ?: now
    }
}
