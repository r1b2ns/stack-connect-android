package one.zerosixteen.stackconnect.feature.code.files

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.map
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeRef
import one.zerosixteen.stackconnect.core.model.CodeTreeEntry
import one.zerosixteen.stackconnect.core.model.CodeTreeEntryKind
import one.zerosixteen.stackconnect.feature.code.browsing.reference
import one.zerosixteen.stackconnect.feature.code.browsing.with
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.Part
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.RepositoryViewModel

@Immutable
data class FilesState(
    val host: CodeHostKind,
    val reference: CodeRef,
    /** Empty for the root. */
    val path: String,
    val entries: Part<List<CodeTreeEntry>> = Part(),
    val isRefreshing: Boolean = false,
)

/** One folder of a repository. Each level is a screen of its own, so that back goes up. */
class FilesViewModel(
    target: RepositoryRef,
    private val reference: CodeRef,
    private val path: String,
    hosts: CodeHosts,
    tracker: AnalyticsTracker,
) : RepositoryViewModel(hosts, tracker, AnalyticsScreen.CODE_FILES, target) {
    private val current = MutableStateFlow(FilesState(host, reference, path))
    val state: StateFlow<FilesState> = current.asStateFlow()

    init {
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        current.update { it.copy(entries = it.entries.loading()) }
        val entries = ask { contents.directory(it, path, reference) }.map { list -> list.sortedWith(folderOrder) }
        current.update { it.copy(entries = it.entries.with(entries, host)) }
    }

    fun refresh() {
        if (current.value.isRefreshing) return
        current.update { it.copy(isRefreshing = true) }
        viewModelScope.launch {
            load()
            current.update { it.copy(isRefreshing = false) }
            val problem = current.value.entries.problem
            track(AnalyticsAction.REFRESH, if (problem == null) Outcome.Success(Unit) else Outcome.Failure(AppError.Unknown()))
        }
    }

    fun retry() {
        tap(AnalyticsButton.TRY_AGAIN)
        viewModelScope.launch { load() }
    }
}

/** Folders first, and "file2" before "file10". */
internal val folderOrder: Comparator<CodeTreeEntry> =
    compareBy<CodeTreeEntry> { it.kind != CodeTreeEntryKind.DIRECTORY }.thenComparing({ it.name }, ::compareNaturally)

private val runs = Regex("\\d+|\\D+")

internal fun compareNaturally(first: String, second: String): Int {
    val parts = runs.findAll(first.lowercase()).map { it.value }.toList()
    val others = runs.findAll(second.lowercase()).map { it.value }.toList()
    for ((one, two) in parts.zip(others)) {
        val number = one.toBigIntegerOrNull()
        val other = two.toBigIntegerOrNull()
        val order = if (number != null && other != null) number.compareTo(other) else one.compareTo(two)
        if (order != 0) return order
    }
    return compareValuesBy(first to parts.size, second to others.size, { it.second }, { it.first })
}
