package one.zerosixteen.stackconnect.core.now

import one.zerosixteen.stackconnect.core.model.ProviderType
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/** The busiest project first: its numbers take the tiles, and its template is read before the others. */
internal val byDailyUsers: Comparator<FirebaseProjectNumbers> =
    compareByDescending<FirebaseProjectNumbers> { it.metrics?.daily ?: -1 }.thenBy { it.name }

/** The cards of Firebase: numbers, crash spikes and published templates. */
internal object FirebaseCards {
    private val metricsAge = 7.days
    private val spikeAge = 2.days
    private val publishAge = 3.days
    private const val SPIKES = 2

    fun of(data: NowData): List<NowCard> = data.firebaseProjects.sortedWith(byDailyUsers).flatMapIndexed { rank, project ->
        metrics(project, rank, data.now) + spikes(project, data.now) + listOfNotNull(publish(project, data.now))
    }

    private val FirebaseProjectNumbers.source get() = NowSource(ProviderType.FIREBASE, accountId)

    private fun metrics(project: FirebaseProjectNumbers, rank: Int, now: Instant): List<NowCard> {
        val metrics = project.metrics?.takeIf { now - it.updatedAt < metricsAge } ?: return emptyList()
        return listOf(
            Triple(NowMetric.Kind.ACTIVE_NOW, metrics.realtimeTotal?.toDouble(), 70),
            Triple(NowMetric.Kind.USERS, metrics.weekly?.toDouble(), 60),
            Triple(NowMetric.Kind.CRASH_FREE_USERS, metrics.crashFreeRate, 50),
        ).mapNotNull { (kind, value, priority) ->
            if (value == null) return@mapNotNull null
            metric(
                id = "today.firebase.${kind.analytics}.${project.accountId}.${project.projectId}",
                priority = priority - rank,
                date = metrics.updatedAt,
                source = project.source,
                metric = NowMetric(kind, value, scope = project.name),
                destination = NowDestination.Analytics(project.accountId, project.projectId),
            )
        }
    }

    private fun spikes(project: FirebaseProjectNumbers, now: Instant): List<NowCard> {
        val stability = project.versionStability?.takeIf { now - it.fetchedAt < spikeAge } ?: return emptyList()
        return CrashSpikes.of(stability).take(SPIKES).map { spike ->
            val key = "${project.projectId}.${spike.platform}.${spike.appVersion}"
            NowCard(
                id = "today.crashspike.${project.accountId}.$key",
                section = NowSection.ATTENTION,
                priority = 87,
                date = stability.fetchedAt,
                source = project.source,
                content = NowCardContent.CrashSpikeFound(project.name, spike, stability.windowStart, project.appIds(spike.platform)),
                destination = NowDestination.Analytics(project.accountId, project.projectId),
                dedupeKey = "crashspike.$key",
            )
        }
    }

    private fun publish(project: FirebaseProjectNumbers, now: Instant): NowCard? {
        val summary = project.remoteConfig ?: return null
        val published = summary.updateTime?.takeIf { now - it < publishAge } ?: return null
        val key = "${project.projectId}.${summary.versionNumber ?: "-"}"
        return NowCard(
            id = "today.remoteconfig.${project.accountId}.$key",
            section = NowSection.ACTIVITY,
            priority = 20,
            date = published,
            source = project.source,
            content = NowCardContent.RemoteConfigPublished(project.name, summary.versionNumber, summary.parameterCount),
            destination = NowDestination.RemoteConfig(project.accountId, project.projectId),
            dedupeKey = "remoteconfig.$key",
        )
    }

    /** The stores give no version with a review: a low one of the same app, written since the crashes began, may be about them. */
    fun withCrashHints(cards: List<NowCard>): List<NowCard> {
        val spikes = cards.mapNotNull { it.content as? NowCardContent.CrashSpikeFound }
        return cards.map { card ->
            val entry = (card.content as? NowCardContent.Review)?.entry?.takeIf { it.isLow } ?: return@map card
            val created = entry.review.createdDate ?: return@map card
            val found = spikes
                .filter { entry.appId in it.linkedAppIds && created >= it.windowStart }
                .maxByOrNull { it.spike.affectedUsers } ?: return@map card
            val version = found.spike.appVersion
            val destination = (card.destination as? NowDestination.Review)?.copy(crashSpikeVersion = version)
            card.copy(crashSpikeVersion = version, destination = destination ?: card.destination)
        }
    }
}
