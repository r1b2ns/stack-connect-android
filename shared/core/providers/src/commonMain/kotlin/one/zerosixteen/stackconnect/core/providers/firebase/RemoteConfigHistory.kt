package one.zerosixteen.stackconnect.core.providers.firebase

import io.github.r1b2ns.stackcore.RemoteConfigChangeKind
import io.github.r1b2ns.stackcore.RemoteConfigDiff
import io.github.r1b2ns.stackcore.RemoteConfigParameterChange
import io.github.r1b2ns.stackcore.RemoteConfigSnapshotInfo
import io.github.r1b2ns.stackcore.RemoteConfigVersionInfo
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.onSuccess
import java.text.Normalizer

/** The published versions of one project. A version never changes, so the last ones that were read are kept. */
class RemoteConfigHistory(private val source: RemoteConfigSource, private val projectId: String) {
    private val mutex = Mutex()
    private val recent = LinkedHashMap<String, RemoteConfigSnapshotInfo>(MAX_SNAPSHOTS, LOAD_FACTOR, true)

    suspend fun versions(pageToken: String? = null) = source.versions(projectId, pageToken)

    suspend fun snapshot(version: RemoteConfigVersionInfo): Outcome<RemoteConfigSnapshotInfo> {
        mutex.withLock { recent[version.number] }?.let { return Outcome.Success(it) }
        return source.snapshot(projectId, version).onSuccess { snapshot ->
            mutex.withLock {
                recent[version.number] = snapshot
                if (recent.size > MAX_SNAPSHOTS) recent -= recent.keys.first()
            }
        }
    }

    private companion object {
        const val MAX_SNAPSHOTS = 20
        const val LOAD_FACTOR = 0.75f
    }
}

enum class RemoteConfigChangeFilter {
    ALL,
    ADDED,

    /** Moved and renamed things too. */
    CHANGED,
    REMOVED,
    ;

    internal fun includes(kind: RemoteConfigChangeKind): Boolean = when (this) {
        ALL -> {
            true
        }

        ADDED -> {
            kind == RemoteConfigChangeKind.ADDED
        }

        REMOVED -> {
            kind == RemoteConfigChangeKind.REMOVED
        }

        CHANGED -> {
            kind == RemoteConfigChangeKind.CHANGED || kind == RemoteConfigChangeKind.MOVED || kind == RemoteConfigChangeKind.RENAMED
        }
    }
}

/** The changes a filter and a search leave. The counts are those of what is left. */
fun RemoteConfigDiff.filtered(filter: RemoteConfigChangeFilter, query: String = ""): RemoteConfigDiff {
    val conditions = conditions.filter { filter.includes(it.kind) && matchesSearch(query, listOf(it.name, it.old?.name)) }
    val order = conditionOrder?.takeIf { order ->
        filter.includes(RemoteConfigChangeKind.MOVED) && matchesSearch(query, order.moved.map { it.name })
    }
    val parameters = parameters.filter { filter.includes(it.kind) && matchesSearch(query, listOf(it.name) + it.conditionNames) }
    val groups = groups.filter { filter.includes(it.kind) && matchesSearch(query, listOf(it.name)) }
    val conditionNames = conditions.mapTo(mutableSetOf()) { it.name } + order?.moved.orEmpty().map { it.name }
    return copy(
        parameters = parameters,
        conditions = conditions,
        conditionOrder = order,
        groups = groups,
        changedConditionCount = conditionNames.size.toUInt(),
        changeCount = (parameters.size + conditionNames.size + groups.size).toUInt(),
    )
}

/** A short list needs neither a search nor filters. */
val RemoteConfigDiff.isSearchable: Boolean get() = changeCount > SHORT_LIST

/** The filters worth showing: none when all changes are of the same kind. */
val RemoteConfigDiff.filters: List<RemoteConfigChangeFilter>
    get() {
        if (!isSearchable) return emptyList()
        val kinds = RemoteConfigChangeFilter.entries.filter { it != RemoteConfigChangeFilter.ALL && filtered(it).changeCount > 0u }
        return if (kinds.size > 1) listOf(RemoteConfigChangeFilter.ALL) + kinds else emptyList()
    }

private const val SHORT_LIST = 5u

private val RemoteConfigParameterChange.conditionNames: List<String>
    get() = listOfNotNull(old, new).flatMap { it.conditionalValues.keys }

private val accents = Regex("\\p{Mn}+")

private fun String.folded(): String = Normalizer.normalize(this, Normalizer.Form.NFD).replace(accents, "").lowercase()

/** Every word of [query] is in one of the texts, whatever the case and the accents. An empty query matches all. */
internal fun matchesSearch(query: String, texts: List<String?>): Boolean {
    val candidates = texts.mapNotNull { it?.folded() }
    return query
        .folded()
        .split(' ', '\n', '\t')
        .filter(String::isNotEmpty)
        .all { word -> candidates.any { word in it } }
}
