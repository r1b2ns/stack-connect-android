package one.zerosixteen.stackconnect.core.now

import one.zerosixteen.stackconnect.core.model.CodePipelineState
import one.zerosixteen.stackconnect.core.model.HomeWidgetConfiguration
import one.zerosixteen.stackconnect.core.model.HomeWidgetKind
import one.zerosixteen.stackconnect.core.model.isLive
import kotlin.time.Instant

/** The groups of "Customize widgets" with their kinds, in order. */
enum class HomeWidgetGroup(val kinds: List<HomeWidgetKind>) {
    STORES(listOf(HomeWidgetKind.IN_REVIEW, HomeWidgetKind.AWAITING_RELEASE, HomeWidgetKind.RECENT_REVIEWS)),
    ANALYTICS(listOf(HomeWidgetKind.FIREBASE_REALTIME, HomeWidgetKind.FIREBASE_ACTIVE_USERS, HomeWidgetKind.FIREBASE_STABILITY)),
    CODE(listOf(HomeWidgetKind.RUNNING_PIPELINES)),
}

val HomeWidgetKind.pinsFirebaseProject: Boolean get() = this in HomeWidgetGroup.ANALYTICS.kinds

val HomeWidgetKind.analyticsValue: String get() = name.lowercase()

/** The rules of "All apps and accounts": a kind once, or once for each Firebase project. */
object HomeWidgets {
    const val REVIEWS = 5
    const val RUNS = 4

    fun sanitized(widgets: List<HomeWidgetConfiguration>): List<HomeWidgetConfiguration> = widgets
        .filter { it.kind != HomeWidgetKind.UNKNOWN }
        .distinctBy { it.id }
        .distinctBy { widget -> widget.kind to widget.firebaseProject?.let { it.accountId to it.projectId } }

    /** Running before queued, then the newest. */
    fun runningPipelines(data: NowData): List<PipelineRunRow> = data.repositories
        .distinctRepositories()
        .flatMap { snapshot ->
            snapshot.runs.filter { it.isLive }.map { run ->
                PipelineRunRow(run, snapshot.repository, snapshot.accountId, run.startedAt ?: snapshot.fetchedAt)
            }
        }.sortedWith(
            compareBy<PipelineRunRow> { it.run.state != CodePipelineState.RUNNING }.thenByDescending { it.date }.thenBy { it.id },
        )

    /** When the runs were last read; `null` without a repository. */
    fun pipelinesCheckedAt(data: NowData): Instant? = data.repositories.maxOfOrNull { it.fetchedAt }

    /** The project it follows, or the first one while none was chosen. `null` when there is none. */
    fun firebaseProject(widget: HomeWidgetConfiguration, data: NowData): FirebaseProjectNumbers? {
        val target = widget.firebaseProject ?: return data.firebaseProjects.firstOrNull()
        return data.firebaseProjects.firstOrNull { it.accountId == target.accountId && it.projectId == target.projectId }
    }
}
