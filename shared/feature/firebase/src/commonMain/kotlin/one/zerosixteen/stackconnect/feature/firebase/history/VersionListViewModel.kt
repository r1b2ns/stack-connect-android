package one.zerosixteen.stackconnect.feature.firebase.history

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseAccess
import one.zerosixteen.stackconnect.feature.firebase.common.LoadState

@Immutable
data class VersionListState(
    val load: LoadState = LoadState(),
    /** `null` until they are read. */
    val days: List<VersionDay>? = null,
    val hasMore: Boolean = false,
    val isMoreFailed: Boolean = false,
    /** The versions picked to compare, `null` outside of that mode. */
    val picked: List<String>? = null,
) {
    val versions: List<VersionItem> get() = days.orEmpty().flatMap { it.versions }
}

/** @param isPicker `true` for the picker of a second version. */
class VersionListViewModel(
    accountId: String,
    projectId: String,
    isPicker: Boolean,
    versions: RemoteConfigVersions,
    access: FirebaseAccess,
    tracker: AnalyticsTracker,
) : HistoryViewModel(
        accountId,
        projectId,
        versions,
        access,
        tracker,
        if (isPicker) AnalyticsScreen.REMOTE_CONFIG_VERSION_PICKER else AnalyticsScreen.REMOTE_CONFIG_VERSIONS,
    ) {
    private val picked = MutableStateFlow<List<String>?>(null)
    private val isMoreFailed = MutableStateFlow(false)
    private val isLoadingMore = MutableStateFlow(false)

    val state: StateFlow<VersionListState> = combine(list, loads, picked, isMoreFailed) { list, load, picked, isMoreFailed ->
        VersionListState(
            load,
            list.versions?.map { it.toItem(list.current) }?.byDay(),
            hasMore = list.nextPage != null,
            isMoreFailed,
            picked,
        )
    }.stateIn(viewModelScope, whileShown, VersionListState())

    init {
        if (isPicker && list.value.versions != null) {
            loads.value = LoadState(isSyncing = false)
        } else {
            read { versions.refresh(accountId, projectId) }
        }
    }

    override fun retry() = refresh()

    fun refresh() {
        isMoreFailed.value = false
        load(isManual = true, { list.value.versions != null }, ::refresh) { versions.refresh(accountId, projectId) }
    }

    /** @param isRetry the user asked again after a page failed. */
    fun loadMore(isRetry: Boolean = false) {
        if (isRetry) {
            tap(AnalyticsButton.LOAD_MORE)
        } else if (isMoreFailed.value) {
            return
        }
        if (!isLoadingMore.compareAndSet(expect = false, update = true)) return
        isMoreFailed.value = false
        viewModelScope.launch {
            isMoreFailed.value = versions.loadMore(accountId, projectId) is Outcome.Failure
            isLoadingMore.value = false
        }
    }

    // Comparing

    fun startPicking(first: String? = null) {
        tap(AnalyticsButton.SELECT_VERSIONS)
        picked.value = listOfNotNull(first)
    }

    fun stopPicking() {
        picked.value = null
    }

    /** A third choice takes the place of the first. */
    fun pick(number: String) = picked.update { picked ->
        when {
            picked == null -> null
            number in picked -> picked - number
            else -> (picked + number).takeLast(2)
        }
    }
}

/** The older of the two first, whatever the order they were picked in. */
internal fun inOrder(one: String, other: String): Pair<String, String> =
    if ((one.toLongOrNull() ?: 0) <= (other.toLongOrNull() ?: 0)) one to other else other to one
