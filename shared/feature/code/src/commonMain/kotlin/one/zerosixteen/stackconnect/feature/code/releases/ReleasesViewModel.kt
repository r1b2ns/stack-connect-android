package one.zerosixteen.stackconnect.feature.code.releases

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeRelease
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.Paged
import one.zerosixteen.stackconnect.feature.code.common.Pager
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.RepositoryViewModel
import one.zerosixteen.stackconnect.feature.code.common.outcome
import one.zerosixteen.stackconnect.feature.code.common.page
import one.zerosixteen.stackconnect.feature.code.list.host

@Immutable
data class ReleasesState(
    val host: CodeHostKind,
    val list: Paged<CodeRelease> = Paged(),
    val webUrl: String? = null,
    val isRefreshing: Boolean = false,
)

class ReleasesViewModel(target: RepositoryRef, hosts: CodeHosts, private val store: ReleaseStore, tracker: AnalyticsTracker) :
    RepositoryViewModel(hosts, tracker, AnalyticsScreen.CODE_RELEASES, target) {
    private val pager = Pager<CodeRelease>(
        viewModelScope,
        target.host,
        CodeRelease::id,
        load = { cursor -> ask { releases.list(it, cursor) } },
        onPage = { store.remember(target, it, isList = true) },
    )
    private val around = MutableStateFlow(ReleasesState(host))
    val state: StateFlow<ReleasesState> =
        combine(around, pager.state) { around, list -> around.copy(list = list) }.stateIn(viewModelScope, whileShown, around.value)

    init {
        val _ = pager.reload()
        viewModelScope.launch {
            val url = hosts.repository(target).getOrNull()?.page(gitHub = "releases", gitLab = "releases", azure = null)
            around.update { it.copy(webUrl = url) }
        }
        viewModelScope.launch { store.changes.filter { it == target }.collect { pager.reload() } }
    }

    fun loadMore() {
        if (pager.state.value.isLoadingMore) return
        tap(AnalyticsButton.LOAD_MORE)
        pager.more()
    }

    fun refresh() {
        if (around.value.isRefreshing) return
        around.update { it.copy(isRefreshing = true) }
        viewModelScope.launch {
            pager.reload().join()
            around.update { it.copy(isRefreshing = false) }
            track(
                AnalyticsAction.REFRESH,
                pager.state.value.problem
                    .outcome(),
            )
        }
    }

    fun retry() {
        tap(AnalyticsButton.TRY_AGAIN)
        val _ = pager.reload()
    }
}
