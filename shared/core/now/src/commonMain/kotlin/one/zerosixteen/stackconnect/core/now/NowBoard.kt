package one.zerosixteen.stackconnect.core.now

import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.NowWidgetConfiguration
import one.zerosixteen.stackconnect.core.model.NowWidgetKind
import one.zerosixteen.stackconnect.core.model.NowWidgetLayout
import one.zerosixteen.stackconnect.core.model.NowWidgetTarget
import java.time.ZoneId

/** What a widget draws. */
sealed interface NowWidgetBody {
    val isEmpty: Boolean

    /** Of a list, all of its items. */
    val total: Int get() = 0

    /** The project a pinned widget follows. */
    val targetName: String? get() = null

    data class Cards(val section: NowSection, val cards: List<NowCard>) : NowWidgetBody {
        override val isEmpty get() = cards.isEmpty()
        override val total get() = cards.size
    }

    data class Rows(val rows: List<NowRow>) : NowWidgetBody {
        override val isEmpty get() = rows.isEmpty()
        override val total get() = rows.size
    }

    data class Ratings(val summary: RatingsSummary) : NowWidgetBody {
        override val isEmpty get() = summary.count == 0
    }

    data class Realtime(val project: FirebaseProjectNumbers) : NowWidgetBody {
        override val isEmpty get() = project.metrics?.realtimeTotal == null
        override val targetName get() = project.name
    }

    data class Stability(val project: FirebaseProjectNumbers) : NowWidgetBody {
        val worstVersions = NowRowReaders.worstVersions(project)
        override val isEmpty get() = project.metrics?.crashFreeRate == null && worstVersions.isEmpty()
        override val targetName get() = project.name
    }

    data class RemoteConfig(val project: FirebaseProjectNumbers) : NowWidgetBody {
        override val isEmpty get() = project.remoteConfig == null
        override val targetName get() = project.name
    }

    data class Project(val spotlight: ProjectSpotlight) : NowWidgetBody {
        override val isEmpty get() = spotlight.facts.isEmpty()
        override val targetName get() = spotlight.name.ifEmpty { null }
    }
}

data class NowWidget(val configuration: NowWidgetConfiguration, val body: NowWidgetBody) {
    val id: String get() = configuration.id
    val kind: NowWidgetKind get() = configuration.kind

    /** Where its header leads. */
    val destination: NowDestination
        get() = when (body) {
            is NowWidgetBody.Cards -> when (body.section) {
                NowSection.NUMBERS -> NowDestination.AllApps
                NowSection.REVIEWS -> NowDestination.AllReviews
                else -> NowDestination.WidgetList(kind)
            }

            is NowWidgetBody.Rows -> NowDestination.WidgetList(kind)

            is NowWidgetBody.Ratings -> NowDestination.AllReviews

            is NowWidgetBody.Realtime -> NowDestination.Analytics(body.project.accountId, body.project.projectId)

            is NowWidgetBody.Stability -> NowDestination.Analytics(body.project.accountId, body.project.projectId)

            is NowWidgetBody.RemoteConfig -> NowDestination.RemoteConfig(body.project.accountId, body.project.projectId)

            is NowWidgetBody.Project -> NowDestination.Project(body.spotlight.projectId)
        }
}

/** A project a pinned widget can follow. */
data class NowTargetOption(val target: NowWidgetTarget, val name: String, val accountName: String? = null)

/** The feed and the rows of one reading. What no widget needs is never built. */
class NowBoard(val data: NowData, val feed: NowFeed, private val zone: ZoneId) {
    private val releases by lazy { NowRowReaders.releases(data) }
    private val rows = mutableMapOf<NowWidgetKind, List<NowRow>>()

    /** The items of a list that is not made of cards. */
    fun rows(kind: NowWidgetKind): List<NowRow> = synchronized(rows) {
        rows.getOrPut(kind) {
            when (kind) {
                NowWidgetKind.RELEASE_RADAR -> releases
                NowWidgetKind.BETA_FEEDBACK -> NowRowReaders.betaFeedback(data)
                NowWidgetKind.EXPIRATIONS -> NowRowReaders.expirations(data, zone)
                NowWidgetKind.PIPELINES_HEALTH -> NowRowReaders.pipelines(data)
                NowWidgetKind.PULL_REQUESTS -> NowRowReaders.pullRequests(data)
                else -> emptyList()
            }
        }
    }

    /** With those that have nothing to show. */
    fun widgets(layout: NowWidgetLayout): List<NowWidget> =
        layout.widgets.mapNotNull { configuration -> body(configuration.kind, configuration.target)?.let { NowWidget(configuration, it) } }

    /** Of the gallery: a pinned kind shows the first project with something. */
    fun preview(kind: NowWidgetKind): NowWidgetBody? {
        if (!kind.pinsTarget) return body(kind, null)
        val bodies = targets(kind).asSequence().mapNotNull { body(kind, it.target) }
        return bodies.firstOrNull { !it.isEmpty } ?: bodies.firstOrNull()
    }

    fun targets(kind: NowWidgetKind): List<NowTargetOption> = when {
        !kind.pinsTarget -> emptyList()

        kind == NowWidgetKind.PROJECT_SPOTLIGHT -> data.projects.map { NowTargetOption(NowWidgetTarget.Project(it.id), it.name) }

        else -> data.firebaseProjects.map {
            NowTargetOption(NowWidgetTarget.FirebaseProject(it.accountId, it.projectId), it.name, it.accountName)
        }
    }

    /** `null` for a kind of a newer version. */
    private fun body(kind: NowWidgetKind, target: NowWidgetTarget?): NowWidgetBody? = when (kind) {
        NowWidgetKind.UNKNOWN -> null

        NowWidgetKind.RATINGS -> NowWidgetBody.Ratings(RatingsSummary.of(data.reviews))

        NowWidgetKind.REALTIME -> project(target)?.let(NowWidgetBody::Realtime)

        NowWidgetKind.STABILITY -> project(target)?.let(NowWidgetBody::Stability)

        NowWidgetKind.REMOTE_CONFIG -> project(target)?.let(NowWidgetBody::RemoteConfig)

        NowWidgetKind.PROJECT_SPOTLIGHT -> (target as? NowWidgetTarget.Project)?.let { NowWidgetBody.Project(spotlight(it.id)) }

        else -> when (val section = kind.section) {
            null -> NowWidgetBody.Rows(rows(kind))
            else -> NowWidgetBody.Cards(section, feed.cards(section))
        }
    }

    /** One that is gone keeps its widget, which then says so. */
    private fun project(target: NowWidgetTarget?): FirebaseProjectNumbers? {
        if (target !is NowWidgetTarget.FirebaseProject) return null
        return data.firebaseProjects.firstOrNull { it.accountId == target.accountId && it.projectId == target.projectId }
            ?: FirebaseProjectNumbers(target.accountId, target.projectId, name = target.projectId, accountName = "")
    }

    private fun spotlight(id: String): ProjectSpotlight {
        val project = data.projects.firstOrNull { it.id == id } ?: return ProjectSpotlight(id, name = "", facts = emptyList())
        return NowRowReaders.spotlight(project, data, releases)
    }
}

/** Items of one account. @param account `null` when they are of one account only, or of one the app does not know */
data class NowGroup<T>(val account: AccountModel?, val items: List<T>)

/** Under a header for each account, but only when there are two or more of them. */
fun <T> List<T>.groupedByAccount(accounts: Map<String, AccountModel>, accountId: (T) -> String?): List<NowGroup<T>> {
    if (isEmpty()) return emptyList()
    val groups = groupBy { accounts[accountId(it)] }
    if (groups.keys.count { it != null } < 2) return listOf(NowGroup(null, this))
    return groups.map { (account, items) -> NowGroup(account, items) }
}
