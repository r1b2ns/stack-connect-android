package one.zerosixteen.stackconnect.feature.firebase.history

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import io.github.r1b2ns.stackcore.RemoteConfigDiff
import io.github.r1b2ns.stackcore.remoteConfigDiff
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.providers.firebase.RemoteConfigChangeFilter
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseAccess
import one.zerosixteen.stackconnect.feature.firebase.common.LoadState
import one.zerosixteen.stackconnect.feature.firebase.common.text

/** One of the two versions could not be read. */
@Immutable
data class FailedSide(val number: String, val loaded: String, val reason: UiText, val isExpired: Boolean)

@Immutable
data class ComparisonState(
    val from: String,
    val to: String,
    val load: LoadState = LoadState(),
    val fromVersion: VersionItem? = null,
    val toVersion: VersionItem? = null,
    val changes: ShownChanges? = null,
    val filter: RemoteConfigChangeFilter = RemoteConfigChangeFilter.ALL,
    val failedSide: FailedSide? = null,
)

/** The total difference between two versions, always from the older to the newer one. */
class ComparisonViewModel(
    accountId: String,
    projectId: String,
    from: String,
    to: String,
    versions: RemoteConfigVersions,
    access: FirebaseAccess,
    tracker: AnalyticsTracker,
) : HistoryViewModel(accountId, projectId, versions, access, tracker, AnalyticsScreen.REMOTE_CONFIG_COMPARISON) {
    private data class Shown(val from: String, val to: String, val diff: RemoteConfigDiff? = null, val failed: FailedSide? = null)

    private data class Search(val filter: RemoteConfigChangeFilter = RemoteConfigChangeFilter.ALL, val query: String = "")

    private val shown = MutableStateFlow(inOrder(from, to).let { (older, newer) -> Shown(older, newer) })
    private val search = MutableStateFlow(Search())

    val state: StateFlow<ComparisonState> = combine(list, loads, shown, search) { list, load, shown, search ->
        fun item(number: String) = list.versions?.firstOrNull { it.number == number }?.toItem(list.current)
        ComparisonState(
            shown.from,
            shown.to,
            load,
            item(shown.from),
            item(shown.to),
            shown.diff?.shown(shown.from, search.filter, search.query),
            search.filter,
            shown.failed,
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, whileShown, ComparisonState(shown.value.from, shown.value.to))

    init {
        retry()
    }

    override fun retry() {
        val (from, to) = shown.value
        shown.value = Shown(from, to)
        read {
            // One after the other: both may have to read more of the list.
            val older = versions.snapshot(accountId, projectId, from)
            val newer = versions.snapshot(accountId, projectId, to)
            val one = older.getOrNull()
            val other = newer.getOrNull()
            when {
                one != null && other != null -> {
                    shown.value = Shown(from, to, withContext(Dispatchers.Default) { remoteConfigDiff(one, other) })
                    Outcome.Success(Unit)
                }

                one == null && other == null -> {
                    older
                }

                else -> {
                    val error = checkNotNull(older.errorOrNull() ?: newer.errorOrNull())
                    val (failed, loaded) = if (one == null) from to to else to to from
                    shown.value = Shown(from, to, failed = FailedSide(failed, loaded, explain(error).text, error.isExpired))
                    Outcome.Success(Unit)
                }
            }
        }
    }

    fun search(query: String) = search.update { it.copy(query = query) }

    fun pick(filter: RemoteConfigChangeFilter) {
        tap(AnalyticsButton.FILTER)
        search.update { it.copy(filter = filter) }
    }

    /** Another version in the place of the one that could not be read. */
    fun replaceFailed(number: String) {
        val loaded = shown.value.failed?.loaded ?: return
        val (from, to) = inOrder(loaded, number)
        shown.value = Shown(from, to)
        retry()
    }
}
