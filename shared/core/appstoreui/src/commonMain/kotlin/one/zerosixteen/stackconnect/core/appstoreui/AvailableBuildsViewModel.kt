package one.zerosixteen.stackconnect.core.appstoreui

import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.onSuccess
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.model.BuildModel
import one.zerosixteen.stackconnect.core.model.Page
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.providers.errors.AppStoreErrors
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.sync.data.AppStoreBuildRepository

@Immutable
data class AvailableBuildsState(
    val builds: List<BuildModel> = emptyList(),
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val error: UiText? = null,
) {
    val isBusy: Boolean get() = isLoading || isRefreshing || isLoadingMore
}

/** Every build of one platform that is ready, page by page. */
class AvailableBuildsViewModel(
    private val accountId: String,
    private val appId: String,
    private val platform: AppPlatform,
    private val repository: AppStoreBuildRepository,
    tracker: AnalyticsTracker,
) : FeatureViewModel(tracker, AnalyticsScreen.AVAILABLE_BUILDS) {
    private val current = MutableStateFlow(AvailableBuildsState())
    private var next: String? = null

    val state: StateFlow<AvailableBuildsState> = current.asStateFlow()

    init {
        viewModelScope.launch { val _ = read(isFirst = true) }
    }

    fun refresh() {
        if (current.value.isBusy) return
        current.update { it.copy(isRefreshing = true) }
        viewModelScope.launch { track(AnalyticsAction.REFRESH, read(isFirst = true)) }
    }

    fun loadMore() {
        val state = current.value
        if (state.isBusy || !state.hasMore) return
        current.update { it.copy(isLoadingMore = true) }
        viewModelScope.launch { val _ = read(isFirst = false) }
    }

    private suspend fun read(isFirst: Boolean): Outcome<Page<BuildModel>> {
        val outcome = repository.ready(accountId, appId, platform.raw, next.takeIf { !isFirst })
        outcome.onSuccess { page -> next = page.nextPageToken }
        current.update { old ->
            val page = outcome.getOrNull()
            AvailableBuildsState(
                builds = when {
                    page == null -> old.builds
                    isFirst -> page.items
                    else -> (old.builds + page.items).distinctBy { it.id }
                },
                isLoading = false,
                hasMore = page?.hasNextPage ?: (!isFirst && old.hasMore),
                error = outcome.errorOrNull()?.let(AppStoreErrors::text),
            )
        }
        return outcome
    }
}
