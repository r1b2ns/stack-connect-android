package one.zerosixteen.stackconnect.feature.appstoreteam.testflight

import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.catalog.Platforms
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.onSuccess
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.model.BuildDetailModel
import one.zerosixteen.stackconnect.core.model.BuildModel
import one.zerosixteen.stackconnect.core.model.Page
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.core.providers.errors.AppStoreErrors
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.feature.appstoreteam.common.LoadState

/** The builds of one version. [version] is `null` for those without one. */
@Immutable
data class VersionBuilds(val version: String?, val builds: List<BuildModel>)

@Immutable
data class BuildsState(
    val load: LoadState = LoadState(),
    val appName: String? = null,
    val builds: List<BuildModel> = emptyList(),
    /** Every platform seen so far, also those the filter hides. */
    val platforms: List<AppPlatform> = emptyList(),
    val platform: AppPlatform? = null,
    val hasMore: Boolean = false,
    val isLoadingMore: Boolean = false,
    val moreError: UiText? = null,
    val canExpire: Boolean = false,
) {
    val versions: List<VersionBuilds> get() = builds.byVersion()
}

/** Every build of an app, page by page. The newest version is on top, whatever was uploaded last. */
class BuildsViewModel(
    accountId: String,
    private val appId: String,
    platform: AppPlatform?,
    dependencies: TestFlightDependencies,
    tracker: AnalyticsTracker,
) : ExpiringViewModel(
        accountId,
        dependencies,
        tracker,
        if (platform == null) AnalyticsScreen.ALL_BUILDS else AnalyticsScreen.PLATFORM_BUILDS,
    ) {
    private val content = MutableStateFlow(Content(platform = platform, platforms = setOfNotNull(platform)))
    private var paging: Job? = null

    val state: StateFlow<BuildsState> = combine(
        loading,
        content,
        dependencies.access.account(accountId),
        dependencies.access.app(accountId, appId),
    ) { load, content, account, app ->
        BuildsState(
            load = load.copy(hasContent = content.builds != null),
            appName = app?.name,
            builds = content.builds.orEmpty(),
            platforms = content.platforms.sortedBy { Platforms.order(it.raw) },
            platform = content.platform,
            hasMore = content.next != null,
            isLoadingMore = content.isLoadingMore,
            moreError = content.moreError,
            canExpire = account?.canDelete(AccountRuleResource.TEST_FLIGHT) == true,
        )
    }.stateIn(viewModelScope, whileShown, BuildsState())

    init {
        load()
    }

    override suspend fun read(): Outcome<*> {
        var filter: AppPlatform?
        var outcome: Outcome<Page<BuildModel>>
        // The filter can change while Apple answers: what it asked for before is no answer anymore.
        do {
            filter = content.value.platform
            outcome = dependencies.testFlight.page(accountId, appId, filter?.raw, pageToken = null)
        } while (filter != content.value.platform)
        paging?.cancel()
        outcome.onSuccess { page ->
            content.update {
                it.copy(
                    builds = page.items,
                    platforms = it.platforms + page.items.platforms(),
                    next = page.nextPageToken,
                    isLoadingMore = false,
                    moreError = null,
                )
            }
        }
        return outcome
    }

    override suspend fun hasRows(): Boolean = content.value.builds != null

    fun filter(platform: AppPlatform?) {
        if (content.value.platform == platform) return
        tap(AnalyticsButton.FILTER)
        content.update { it.copy(platform = platform, builds = null, next = null, isLoadingMore = false, moreError = null) }
        load()
    }

    fun loadMore() {
        val asked = content.value
        val token = asked.next ?: return
        if (asked.isLoadingMore || loading.value.isRefreshing) return
        content.update { it.copy(isLoadingMore = true, moreError = null) }
        paging = viewModelScope.launch {
            val outcome = dependencies.testFlight.page(accountId, appId, asked.platform?.raw, token)
            content.update { now ->
                if (now.next != token || now.platform != asked.platform) return@update now
                when (outcome) {
                    is Outcome.Success -> now.copy(
                        builds = (now.builds.orEmpty() + outcome.value.items).distinctBy { it.id },
                        platforms = now.platforms + outcome.value.items.platforms(),
                        next = outcome.value.nextPageToken,
                        isLoadingMore = false,
                    )

                    is Outcome.Failure -> now.copy(isLoadingMore = false, moreError = AppStoreErrors.text(outcome.error))
                }
            }
        }
    }

    override fun onExpired(buildId: String) = content.update { old ->
        old.copy(builds = old.builds?.map { if (it.id == buildId) it.copy(isExpired = true) else it })
    }

    private data class Content(
        val builds: List<BuildModel>? = null,
        val platforms: Set<AppPlatform> = emptySet(),
        val platform: AppPlatform? = null,
        val next: String? = null,
        val isLoadingMore: Boolean = false,
        val moreError: UiText? = null,
    )
}

private fun List<BuildModel>.platforms(): Set<AppPlatform> = mapTo(mutableSetOf()) { AppPlatform.fromRaw(it.platform) }

/** 2.10.0 is above 2.9.0. Those without a version are at the end. */
internal fun List<BuildModel>.byVersion(): List<VersionBuilds> = groupBy { it.marketingVersion }
    .map { (version, builds) -> VersionBuilds(version, builds.sortedByDescending { it.uploadedDate }) }
    .sortedWith { a, b -> compareVersions(b.version, a.version) }

private fun compareVersions(a: String?, b: String?): Int {
    if (a == null || b == null) return compareValues(a, b)
    val first = a.split('.')
    val second = b.split('.')
    for (index in 0..<maxOf(first.size, second.size)) {
        val one = first.getOrNull(index)
        val other = second.getOrNull(index)
        val numbers = compareValues(one?.toLongOrNull() ?: 0, other?.toLongOrNull() ?: 0)
        if (numbers != 0) return numbers
    }
    return a.compareTo(b)
}

@Immutable
data class BuildDetailState(
    val load: LoadState = LoadState(),
    val detail: BuildDetailModel? = null,
    val canExpire: Boolean = false,
    val isExpiring: Boolean = false,
)

/** Everything about one build. */
class BuildDetailViewModel(
    accountId: String,
    private val appId: String,
    private val buildId: String,
    dependencies: TestFlightDependencies,
    tracker: AnalyticsTracker,
) : ExpiringViewModel(accountId, dependencies, tracker, AnalyticsScreen.BUILD_DETAIL) {
    private val detail = MutableStateFlow<BuildDetailModel?>(null)

    val state: StateFlow<BuildDetailState> = combine(
        loading,
        detail,
        expiry,
        dependencies.access.account(accountId),
    ) { load, detail, expiry, account ->
        BuildDetailState(
            load = load.copy(hasContent = detail != null),
            detail = detail,
            canExpire = detail?.build?.isExpired == false && account?.canDelete(AccountRuleResource.TEST_FLIGHT) == true,
            isExpiring = expiry.busyId != null,
        )
    }.stateIn(viewModelScope, whileShown, BuildDetailState())

    init {
        viewModelScope.launch {
            // What the list knows shows at once. The groups and the texts come after.
            val known = dependencies.testFlight
                .observeBuilds(accountId, appId)
                .first()
                ?.firstOrNull { it.id == buildId }
            if (known != null) detail.compareAndSet(null, BuildDetailModel(known, emptyList(), emptyList()))
            load()
        }
    }

    override suspend fun read(): Outcome<*> =
        dependencies.testFlight.build(accountId, buildId).also { outcome -> outcome.onSuccess { detail.value = it } }

    override suspend fun hasRows(): Boolean = detail.value != null

    override fun onExpired(buildId: String) = detail.update { it?.copy(build = it.build.copy(isExpired = true)) }
}
