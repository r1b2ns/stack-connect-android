package one.zerosixteen.stackconnect.feature.appstore.version

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.catalog.label
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.onSuccess
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.model.AppStoreVersionModel
import one.zerosixteen.stackconnect.core.model.BuildModel
import one.zerosixteen.stackconnect.core.model.Page
import one.zerosixteen.stackconnect.core.providers.errors.AppStoreErrors
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.sync.appstore.AppStoreVersionWriter
import one.zerosixteen.stackconnect.core.sync.data.AppStoreAppRepository
import one.zerosixteen.stackconnect.core.sync.data.AppStoreBuildRepository
import one.zerosixteen.stackconnect.feature.appstore.common.FeatureViewModel
import one.zerosixteen.stackconnect.feature.appstore.common.StoreAccess

@Immutable
data class BuildPickerState(
    val isLoading: Boolean = true,
    val error: UiText? = null,
    val builds: List<BuildModel> = emptyList(),
    /** The build that was chosen: the picker closes. */
    val pickedId: String? = null,
)

/** Chooses the build of a version. The list is read every time it opens. */
class BuildPickerViewModel(
    private val accountId: String,
    private val version: AppStoreVersionModel,
    private val access: StoreAccess,
    private val builds: AppStoreBuildRepository,
    private val writer: AppStoreVersionWriter,
    private val apps: AppStoreAppRepository,
    tracker: AnalyticsTracker,
) : FeatureViewModel(tracker, AnalyticsScreen.BUILD_PICKER) {
    private val current = MutableStateFlow(BuildPickerState())

    val state: StateFlow<BuildPickerState> = current.asStateFlow()

    init {
        load()
    }

    fun load() {
        current.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val outcome = builds.newest(accountId, version.appId)
            current.value = BuildPickerState(
                isLoading = false,
                error = outcome.errorOrNull()?.let(AppStoreErrors::text),
                builds = outcome
                    .getOrNull()
                    .orEmpty()
                    .filter { version.platform == null || it.platform == null || AppPlatform.fromRaw(it.platform) == version.platform },
            )
        }
    }

    fun pick(build: BuildModel, from: AnalyticsScreen = screen) {
        if (isWriting.value || current.value.pickedId != null) return
        tap(AnalyticsButton.BUILD, from)
        write(AnalyticsAction.SELECT_BUILD, change = {
            access.withAccount(accountId) { writer.attachBuild(it, version, build) }
        }) {
            // The version shows it at once; its details come with the next refresh.
            val _ = apps.refreshBuild(accountId, version.id)
            current.update { it.copy(pickedId = build.id) }
        }
    }
}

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
