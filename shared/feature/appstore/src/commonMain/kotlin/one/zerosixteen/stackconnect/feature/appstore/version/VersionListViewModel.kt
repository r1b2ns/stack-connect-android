package one.zerosixteen.stackconnect.feature.appstore.version

import androidx.compose.runtime.Immutable
import androidx.compose.ui.semantics.error
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.catalog.label
import one.zerosixteen.stackconnect.core.catalog.tone
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.onFailure
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.model.VersionNumbers
import one.zerosixteen.stackconnect.core.providers.errors.AppStoreErrors
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.sync.data.AppStoreAppRepository
import one.zerosixteen.stackconnect.feature.appstore.common.FeatureViewModel
import one.zerosixteen.stackconnect.feature.appstore.common.MISSING

@Immutable
data class VersionListRow(val id: String, val name: String, val state: UiText?, val tone: StatusTone)

@Immutable
data class VersionListState(
    val isLoading: Boolean = true,
    val rows: List<VersionListRow> = emptyList(),
    val isSyncing: Boolean = false,
    val syncError: UiText? = null,
)

/** Every version of one platform, the highest first. */
class VersionListViewModel(
    private val accountId: String,
    private val appId: String,
    val platform: AppPlatform,
    private val apps: AppStoreAppRepository,
    tracker: AnalyticsTracker,
) : FeatureViewModel(tracker, AnalyticsScreen.VERSION_LIST) {
    private val sync = MutableStateFlow(Sync())

    val state: StateFlow<VersionListState> = combine(apps.observeVersions(accountId, appId), sync) { versions, sync ->
        val shown = versions
            .filter { (it.platform.takeIf { platform -> platform != AppPlatform.UNKNOWN } ?: AppPlatform.IOS) == platform }
            .sortedWith(compareByDescending(VersionNumbers) { it.versionString })
        VersionListState(
            isLoading = shown.isEmpty() && !sync.hasAnswer,
            rows = shown.map {
                val label = it.appStoreState?.label
                VersionListRow(it.id, it.versionString ?: MISSING, label?.text, label?.tone ?: StatusTone.NEUTRAL)
            },
            isSyncing = sync.isRunning,
            syncError = sync.error,
        )
    }.stateIn(viewModelScope, whileShown, VersionListState())

    init {
        viewModelScope.launch { load() }
    }

    fun refresh() {
        viewModelScope.launch { load()?.let { track(AnalyticsAction.REFRESH, it) } }
    }

    private suspend fun load(): Outcome<Unit>? {
        if (sync.value.isRunning) return null
        sync.update { it.copy(isRunning = true) }
        val outcome = apps.refreshVersions(accountId, appId, AppStoreAppRepository.ALL_VERSIONS)
        sync.value = Sync(hasAnswer = true, error = outcome.errorOrNull()?.let(AppStoreErrors::text))
        outcome.onFailure { if (state.value.rows.isNotEmpty()) tellRefreshFailed(it, ::refresh) }
        return outcome
    }

    private data class Sync(val isRunning: Boolean = false, val hasAnswer: Boolean = false, val error: UiText? = null)
}
