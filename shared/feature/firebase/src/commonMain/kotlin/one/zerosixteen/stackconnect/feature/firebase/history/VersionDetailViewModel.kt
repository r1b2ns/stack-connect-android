package one.zerosixteen.stackconnect.feature.firebase.history

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import io.github.r1b2ns.stackcore.RemoteConfigDiff
import io.github.r1b2ns.stackcore.RemoteConfigSnapshotInfo
import io.github.r1b2ns.stackcore.remoteConfigContents
import io.github.r1b2ns.stackcore.remoteConfigDiff
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.common.onFailure
import one.zerosixteen.stackconnect.core.common.onSuccess
import one.zerosixteen.stackconnect.core.providers.firebase.RemoteConfigChangeFilter
import one.zerosixteen.stackconnect.core.providers.firebase.filtered
import one.zerosixteen.stackconnect.core.providers.firebase.filters
import one.zerosixteen.stackconnect.core.providers.firebase.isSearchable
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.remote_config_history_page_failed
import one.zerosixteen.stackconnect.core.sync.data.storageOutcome
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseAccess
import one.zerosixteen.stackconnect.feature.firebase.common.LoadState

/** What a version has to tell. */
sealed interface VersionContent {
    /** The first one of the project: everything in it is new. */
    data class First(val contents: ContentsModel) : VersionContent

    /** Firebase dropped the version before it. */
    data object NoEarlier : VersionContent

    data class Changes(val since: String, val diff: RemoteConfigDiff) : VersionContent
}

@Immutable
data class FilterCount(val filter: RemoteConfigChangeFilter, val count: Int)

/** The changes the filter and the search leave. */
@Immutable
data class ShownChanges(
    val since: String,
    /** `true` when nothing at all changed. */
    val isSame: Boolean,
    /** Something changed that the cards do not say. */
    val hasUnknown: Boolean,
    val cards: ChangeCards,
    val parameterCount: Int,
    val conditionCount: Int,
    val groupCount: Int,
    val isSearchable: Boolean,
    val filters: List<FilterCount>,
)

/** What the filter and the search leave of the changes since [since]. */
internal fun RemoteConfigDiff.shown(since: String, filter: RemoteConfigChangeFilter, query: String): ShownChanges {
    val left = filtered(filter, query)
    return ShownChanges(
        since,
        isSame = changeCount == 0u && !hasUnrecognizedChanges,
        hasUnknown = hasUnrecognizedChanges,
        left.toCards(),
        left.parameters.size,
        left.changedConditionCount.toInt(),
        left.groups.size,
        isSearchable,
        filters.map { FilterCount(it, filtered(it).changeCount.toInt()) },
    )
}

@Immutable
data class VersionDetailState(
    val number: String,
    val load: LoadState = LoadState(),
    val version: VersionItem? = null,
    val content: VersionContent? = null,
    val changes: ShownChanges? = null,
    val filter: RemoteConfigChangeFilter = RemoteConfigChangeFilter.ALL,
    /** Firebase no longer keeps it. */
    val isExpired: Boolean = false,
    val hasNewer: Boolean = false,
    val hasOlder: Boolean = false,
    /** The number of the newest version. */
    val current: String? = null,
)

class VersionDetailViewModel(
    accountId: String,
    projectId: String,
    number: String,
    versions: RemoteConfigVersions,
    access: FirebaseAccess,
    tracker: AnalyticsTracker,
) : HistoryViewModel(accountId, projectId, versions, access, tracker, AnalyticsScreen.REMOTE_CONFIG_VERSION_DETAIL) {
    /** The buttons for the newer and the older version move through the list in place. */
    private data class Shown(val number: String, val content: VersionContent? = null, val isExpired: Boolean = false)

    private data class Search(val filter: RemoteConfigChangeFilter = RemoteConfigChangeFilter.ALL, val query: String = "")

    private val shown = MutableStateFlow(Shown(number))
    private val search = MutableStateFlow(Search())

    val state: StateFlow<VersionDetailState> = combine(list, loads, shown, search) { list, load, shown, search ->
        val all = list.versions.orEmpty()
        val index = all.indexOfFirst { it.number == shown.number }
        VersionDetailState(
            shown.number,
            load,
            all.getOrNull(index)?.toItem(list.current),
            shown.content,
            (shown.content as? VersionContent.Changes)?.let { it.diff.shown(it.since, search.filter, search.query) },
            search.filter,
            shown.isExpired,
            hasNewer = index > 0,
            hasOlder = index >= 0 && (index < all.lastIndex || list.nextPage != null),
            current = list.current,
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, whileShown, VersionDetailState(number))

    init {
        retry()
    }

    override fun retry() {
        val number = shown.value.number
        shown.value = Shown(number)
        read { storageOutcome { contentOf(number) }.onSuccess { shown.value = Shown(number, it) }.onFailure { onFailed(number, it) } }
    }

    private fun onFailed(number: String, error: AppError) {
        if (error.isExpired) shown.value = Shown(number, isExpired = true)
    }

    private suspend fun contentOf(number: String): VersionContent {
        val snapshot = versions.snapshot(accountId, projectId, number).getOrThrow()
        if (snapshot.version.isFirst) return withContext(Dispatchers.Default) { VersionContent.First(snapshot.toContents()) }
        val before = versions.before(accountId, projectId, number).getOrThrow() ?: return VersionContent.NoEarlier
        val earlier = when (val read = versions.snapshot(accountId, projectId, before.number)) {
            is Outcome.Success -> read.value
            is Outcome.Failure -> if (read.error.isExpired) return VersionContent.NoEarlier else throw read.error
        }
        return withContext(Dispatchers.Default) { VersionContent.Changes(before.number, remoteConfigDiff(earlier, snapshot)) }
    }

    fun search(query: String) = search.update { it.copy(query = query) }

    fun pick(filter: RemoteConfigChangeFilter) {
        tap(AnalyticsButton.FILTER)
        search.update { it.copy(filter = filter) }
    }

    fun showNewer() {
        tap(AnalyticsButton.NEWER_VERSION)
        val all = list.value.versions.orEmpty()
        all.getOrNull(all.indexOfFirst { it.number == shown.value.number } - 1)?.let { show(it.number) }
    }

    /** May read the next page of the list first. */
    fun showOlder() {
        tap(AnalyticsButton.OLDER_VERSION)
        val number = shown.value.number
        viewModelScope.launch {
            when (val older = versions.before(accountId, projectId, number)) {
                is Outcome.Success -> older.value?.let { if (shown.value.number == number) show(it.number) }
                is Outcome.Failure -> tell(Res.string.remote_config_history_page_failed)
            }
        }
    }

    fun show(number: String) {
        shown.value = Shown(number)
        search.value = Search()
        retry()
    }

    /** Firebase dropped the version since the list was read. */
    fun reloadList() {
        tap(AnalyticsButton.RELOAD_LIST)
        viewModelScope.launch {
            val _ = versions.refresh(accountId, projectId)
        }
    }
}
