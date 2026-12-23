package one.zerosixteen.stackconnect.feature.appstore.history

import androidx.compose.runtime.Immutable
import androidx.compose.ui.semantics.error
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.onFailure
import one.zerosixteen.stackconnect.core.model.ReviewSubmissionModel
import one.zerosixteen.stackconnect.core.providers.errors.AppStoreErrors
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.sync.appstore.AppStoreSubmissionRepository
import one.zerosixteen.stackconnect.core.sync.data.AppStoreAppRepository
import one.zerosixteen.stackconnect.feature.appstore.common.FeatureViewModel

@Immutable
data class AppHistoryState(
    val isLoading: Boolean = true,
    val error: UiText? = null,
    val sections: List<VersionHistory> = emptyList(),
    val isRefreshing: Boolean = false,
)

/** What happened to every version of an app.  */
class AppHistoryViewModel(
    private val accountId: String,
    private val appId: String,
    private val apps: AppStoreAppRepository,
    private val submissions: AppStoreSubmissionRepository,
    tracker: AnalyticsTracker,
) : FeatureViewModel(tracker, AnalyticsScreen.APP_HISTORY) {
    private val load = MutableStateFlow(Load())

    val state: StateFlow<AppHistoryState> = combine(apps.observeVersions(accountId, appId), load) { versions, load ->
        AppHistoryState(
            // Half a history would be wrong: it waits for the submissions the first time.
            isLoading = load.submissions == null && load.error == null,
            error = load.error.takeIf { load.submissions == null },
            sections = load.submissions?.let { buildHistory(versions, it) }.orEmpty(),
            isRefreshing = load.isRunning,
        )
    }.stateIn(viewModelScope, whileShown, AppHistoryState())

    init {
        viewModelScope.launch { load() }
    }

    fun refresh() {
        viewModelScope.launch { load()?.let { track(AnalyticsAction.REFRESH, it) } }
    }

    private suspend fun load(): Outcome<*>? {
        if (load.value.isRunning) return null
        load.update { it.copy(isRunning = true) }
        val outcome = coroutineScope {
            val versions = async { apps.refreshVersions(accountId, appId, AppStoreAppRepository.ALL_VERSIONS) }
            val sent = submissions.load(accountId, appId)
            when (val answer = versions.await()) {
                is Outcome.Success -> sent
                is Outcome.Failure -> answer
            }
        }
        val hadContent = load.value.submissions != null
        load.update { Load(outcome.getOrNull() ?: it.submissions, outcome.errorOrNull()?.let(AppStoreErrors::text)) }
        outcome.onFailure { if (hadContent) tellRefreshFailed(it, ::refresh) }
        return outcome
    }

    private data class Load(
        val submissions: List<ReviewSubmissionModel>? = null,
        val error: UiText? = null,
        val isRunning: Boolean = false,
    )
}
