package one.zerosixteen.stackconnect.core.now

import one.zerosixteen.stackconnect.core.deliveries.Delivery
import one.zerosixteen.stackconnect.core.deliveries.DeliveryState
import one.zerosixteen.stackconnect.core.deliveries.DeliveryStore
import one.zerosixteen.stackconnect.core.model.CodeActivityEvent
import one.zerosixteen.stackconnect.core.model.CodeActivityKind
import one.zerosixteen.stackconnect.core.model.CodeComment
import one.zerosixteen.stackconnect.core.model.CodeHostRepositorySnapshot
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodePipelineState
import one.zerosixteen.stackconnect.core.model.CodePipelineStatus
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.NowWidgetKind
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.model.isLive
import one.zerosixteen.stackconnect.core.model.pipelineStatus
import one.zerosixteen.stackconnect.core.model.providerType
import one.zerosixteen.stackconnect.core.providers.codehosts.awaitsReviewFrom
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/** The cards of the code hosts and of the deliveries that start in them. */
internal object CodeCards {
    private val activityWindow = 3.days
    private val freshDelivery = 1.hours

    fun of(data: NowData): List<NowCard> = data.repositories.flatMap { snapshot ->
        runs(snapshot, data.now) + tags(snapshot, data.now) + comments(snapshot, data.now) + events(snapshot, data.now)
    } + metrics(data) + data.deliveries.mapNotNull { deliveryCard(it, data) }

    private val CodeHostRepositorySnapshot.source get() = NowSource(repository.host.providerType, accountId)

    /** The same in every account that sees the repository. */
    private val CodeRepository.key get() = "${host.raw}.$fullPath"

    fun runs(snapshot: CodeHostRepositorySnapshot, now: Instant): List<NowCard> {
        val live = snapshot.runs.filter { it.isLive }.map { run ->
            val priority = if (run.state == CodePipelineState.RUNNING) 75 else 58
            runCard(snapshot, run, NowSection.LIVE, priority, run.startedAt, dedupeId = run.id)
        }
        return live + snapshot.runs.latestEnded(now).map { run ->
            val hasFailed = run.pipelineStatus == CodePipelineStatus.FAILED
            val section = if (hasFailed) NowSection.ATTENTION else NowSection.ACTIVITY
            runCard(snapshot, run, section, if (hasFailed) 85 else 15, run.endedAt, dedupeId = run.workflowBranch)
        }
    }

    private fun runCard(
        snapshot: CodeHostRepositorySnapshot,
        run: CodePipelineRun,
        section: NowSection,
        priority: Int,
        date: Instant?,
        dedupeId: String,
    ): NowCard {
        val repository = snapshot.repository
        val progress = snapshot.runProgress?.get(run.id)?.takeIf { run.isLive }
        return NowCard(
            id = "today.run.${snapshot.accountId}.${repository.id}.${run.id}" + if (section == NowSection.ATTENTION) ".failed" else "",
            section = section,
            priority = priority,
            date = date ?: snapshot.fetchedAt,
            source = snapshot.source,
            content = NowCardContent.PipelineRun(run, repository, snapshot.accountId, progress),
            destination = NowDestination.PipelineRun(snapshot.accountId, repository.id, run.id),
            dedupeKey = "run.${repository.key}.$dedupeId",
        )
    }

    private fun tags(snapshot: CodeHostRepositorySnapshot, now: Instant): List<NowCard> = snapshot.tags.mapNotNull { tag ->
        // Without a date of their own, the tags of the first sync are not news.
        val date = tag.date ?: snapshot.tagsFirstSeenAt[tag.name] ?: return@mapNotNull null
        if (date == Instant.DISTANT_PAST || now - date >= activityWindow) return@mapNotNull null
        NowCard(
            id = "today.tag.${snapshot.accountId}.${snapshot.repository.id}.${tag.name}",
            section = NowSection.ACTIVITY,
            priority = 12,
            date = date,
            source = snapshot.source,
            content = NowCardContent.Tag(tag, snapshot.repository),
            destination = NowDestination.Repository(snapshot.accountId, snapshot.repository.id),
            dedupeKey = "tag.${snapshot.repository.key}.${tag.name}",
        )
    }

    /** One card for each pull request. Its id has the last comment, so a new one makes the card new again. */
    private fun comments(snapshot: CodeHostRepositorySnapshot, now: Instant): List<NowCard> = snapshot.comments
        .orEmpty()
        .filter { now - it.createdAt < activityWindow }
        .groupBy { it.pullRequestNumber }
        .map { (number, comments) ->
            val sorted = comments.sortedWith(compareByDescending<CodeComment> { it.createdAt }.thenByDescending { it.id })
            val latest = sorted.first()
            NowCard(
                id = "today.comments.${snapshot.accountId}.${snapshot.repository.id}.$number.${latest.id}",
                section = NowSection.ACTIVITY,
                priority = 20,
                date = latest.createdAt,
                source = snapshot.source,
                content = NowCardContent.Comments(snapshot.repository, number, snapshot.title(number), sorted),
                destination = NowDestination.PullRequest(snapshot.accountId, snapshot.repository.id, number),
                dedupeKey = "comments.${snapshot.repository.key}.$number",
            )
        }

    private fun CodeHostRepositorySnapshot.title(number: Int): String? = pullRequests.firstOrNull { it.number == number }?.title
        ?: events?.firstOrNull { it.number == number && !it.title.isNullOrEmpty() }?.title

    private fun events(snapshot: CodeHostRepositorySnapshot, now: Instant): List<NowCard> {
        val recent = snapshot.events.orEmpty().filter { now - it.date < activityWindow }
        val pushes = recent.filter { it.kind == CodeActivityKind.PUSH }.groupBy { "${it.ref ?: "-"}.${it.actor ?: "-"}" }
        return pushes.map { (key, all) ->
            eventCard(snapshot, all.maxWith(compareBy({ it.date }, { it.id })), priority = 11, key = "push" to key, count = all.size)
        } + recent.mapNotNull { event ->
            val number = event.number?.toString() ?: event.id
            val ref = event.ref ?: event.id
            when (event.kind) {
                CodeActivityKind.MERGE -> eventCard(snapshot, event, priority = 16, key = "merge" to number)

                CodeActivityKind.PULL_REQUEST_OPENED -> eventCard(snapshot, event, priority = 10, key = "opened" to number)

                CodeActivityKind.TAG -> eventCard(snapshot, event, priority = 13, key = "tag" to ref)

                // A release and its tag are one event: the release stays.
                CodeActivityKind.RELEASE -> eventCard(snapshot, event, priority = 14, key = "tag" to ref)

                CodeActivityKind.PUSH, CodeActivityKind.COMMENT, CodeActivityKind.UNKNOWN -> null
            }
        }
    }

    private fun eventCard(
        snapshot: CodeHostRepositorySnapshot,
        event: CodeActivityEvent,
        priority: Int,
        key: Pair<String, String>,
        count: Int = 1,
    ): NowCard {
        val number = event.number.takeIf { event.kind == CodeActivityKind.MERGE || event.kind == CodeActivityKind.PULL_REQUEST_OPENED }
        val repositoryId = snapshot.repository.id
        val (group, name) = key
        return NowCard(
            id = "today.event.${snapshot.accountId}.$repositoryId.${event.id}",
            section = NowSection.ACTIVITY,
            priority = priority,
            date = event.date,
            source = snapshot.source,
            content = NowCardContent.Activity(event, snapshot.repository, count),
            destination = if (number == null) {
                NowDestination.Repository(snapshot.accountId, repositoryId)
            } else {
                NowDestination.PullRequest(snapshot.accountId, repositoryId, number)
            },
            dedupeKey = "$group.${snapshot.repository.key}.$name",
        )
    }

    private fun metrics(data: NowData): List<NowCard> {
        val source = data.repositories.firstOrNull()?.source ?: return emptyList()
        val date = data.repositories.maxOf { it.fetchedAt }
        // Whom a review is asked of depends on the account, so here every account counts.
        val awaiting = data.repositories.flatMap { snapshot ->
            val user = data.codeUsers[snapshot.accountId] ?: return@flatMap emptyList()
            snapshot.pullRequests.filter { it.closure == null && it.awaitsReviewFrom(user) }.map { snapshot.repository.id to it.number }
        }
        val open = data.repositories.distinctRepositories().sumOf { snapshot -> snapshot.pullRequests.count { it.closure == null } }
        val runs = RunCounts.of(recentRuns(data).map { it.second })
        val pullRequests = metric(
            id = "today.metric.openPullRequests",
            priority = 68,
            date = date,
            source = source,
            metric = NowMetric(NowMetric.Kind.OPEN_PULL_REQUESTS, open.toDouble(), awaitingReview = awaiting.distinct().size),
            destination = NowDestination.WidgetList(NowWidgetKind.PULL_REQUESTS),
        )
        if (runs.total == 0) return listOf(pullRequests)
        val pipelines = metric(
            id = "today.metric.pipelines",
            priority = 66,
            date = date,
            source = source,
            metric = NowMetric(NowMetric.Kind.PIPELINES, runs.total.toDouble(), runs = runs),
            destination = NowDestination.RecentRuns,
        )
        return listOf(pullRequests, pipelines)
    }

    /** The runs of the last day that ran or still run, each repository once. The number and its list share them. */
    fun recentRuns(data: NowData): List<Pair<CodeHostRepositorySnapshot, CodePipelineRun>> =
        data.repositories.distinctRepositories().flatMap { snapshot ->
            snapshot.runs
                .filter { data.now - (it.startedAt ?: snapshot.fetchedAt) < RUN_WINDOW && it.pipelineStatus in countedStatuses }
                .map { snapshot to it }
        }

    private val countedStatuses =
        setOf(CodePipelineStatus.RUNNING, CodePipelineStatus.QUEUED, CodePipelineStatus.SUCCEEDED, CodePipelineStatus.FAILED)

    private fun deliveryCard(delivery: Delivery, data: NowData): NowCard? {
        val endedAt = delivery.endedAt ?: delivery.startedAt
        val (section, priority) = place(delivery, endedAt, data) ?: return null
        val repository = delivery.repository
        return NowCard(
            id = delivery.cardId,
            section = section,
            priority = priority,
            date = if (delivery.state == DeliveryState.PROCESSING) delivery.startedAt else endedAt,
            source = NowSource(repository.host.providerType, delivery.accountId),
            content = NowCardContent.DeliveryProgress(delivery),
            destination = NowDestination.Delivery(delivery.accountId, repository.id, delivery.run.id),
            dedupeKey = "delivery.${repository.key}.${delivery.run.id}",
            supersedes = superseded(delivery, data),
        )
    }

    /** `null` until a build is in a store, and when the run failed: the card of the run says it all. */
    private fun place(delivery: Delivery, endedAt: Instant, data: NowData): Pair<NowSection, Int>? {
        val age = data.now - endedAt
        return when {
            delivery.state == DeliveryState.PROCESSING -> NowSection.LIVE to 82
            delivery.state.isInProgress || age >= RUN_WINDOW -> null
            delivery.state == DeliveryState.READY -> if (age < freshDelivery) NowSection.LIVE to 70 else NowSection.ACTIVITY to 30
            delivery.run.pipelineStatus == CodePipelineStatus.FAILED -> null
            delivery.cardId in data.seenCardIds -> NowSection.ACTIVITY to 30
            else -> NowSection.ATTENTION to 95
        }
    }

    /** The card of its run and those of its builds. */
    private fun superseded(delivery: Delivery, data: NowData): Set<String> {
        val snapshot = data.repositories.firstOrNull { it.accountId == delivery.accountId && it.repository.id == delivery.repository.id }
        val ofRun = snapshot?.let { runs(it, data.now) }.orEmpty().filter {
            (it.content as? NowCardContent.PipelineRun)?.run?.id == delivery.run.id
        }
        val ofBuilds = delivery.targets.filter { it.store == DeliveryStore.TEST_FLIGHT }
        return ofRun.mapNotNull { it.dedupeKey }.toSet() + ofBuilds.map { StoreCards.testFlightKey(it.app.appId, it.build.id) }
    }
}
