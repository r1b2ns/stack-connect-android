package one.zerosixteen.stackconnect.feature.code.runs

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodeRef
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeRunFilter
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostConnection
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

data class RunKey(val target: RepositoryRef, val id: String)

/** What the screens of the runs share while the app runs: a restart shows on all of them. */
class RunStore {
    private val known = MutableStateFlow<Map<RunKey, CodePipelineRun>>(emptyMap())
    private val news = MutableSharedFlow<Pair<RepositoryRef, CodePipelineRun>>(extraBufferCapacity = 16)
    val runs: StateFlow<Map<RunKey, CodePipelineRun>> = known.asStateFlow()

    /** Runs that were started or changed from here, or read again. */
    val changes: SharedFlow<Pair<RepositoryRef, CodePipelineRun>> = news.asSharedFlow()

    fun remember(target: RepositoryRef, runs: List<CodePipelineRun>) = known.update {
        it +
            runs.associateBy { run -> RunKey(target, run.id) }
    }

    fun changed(target: RepositoryRef, run: CodePipelineRun) {
        remember(target, listOf(run))
        val _ = news.tryEmit(target to run)
    }

    fun idsOf(target: RepositoryRef): Set<String> = known.value.keys
        .filter { it.target == target }
        .map { it.id }
        .toSet()
}

/**
 * The run that a request started when its answer never came, so that it is not started twice.
 *
 * @param known runs that were there before.
 */
internal suspend fun CodeHostConnection.startedRun(
    repository: CodeRepository,
    reference: CodeRef?,
    workflowId: String?,
    known: Set<String>,
    since: Instant,
): CodePipelineRun? = pipelines
    .runs(repository, CodeRunFilter(reference))
    .getOrNull()
    ?.items
    ?.firstOrNull { run ->
        val isNew = run.id !in known && run.startedAt.let { it == null || it >= since - CLOCKS }
        isNew && (workflowId == null || run.workflowId == null || run.workflowId == workflowId)
    }

/** How far the clock of the host may be from ours. */
private val CLOCKS = 1.minutes
