package one.zerosixteen.stackconnect.feature.appstore.list

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.app_visible_again
import one.zerosixteen.stackconnect.core.resources.now_card_undo
import one.zerosixteen.stackconnect.core.sync.data.AppAnnotations
import one.zerosixteen.stackconnect.core.sync.data.AppStoreAppRepository
import one.zerosixteen.stackconnect.core.sync.data.PlayAppRepository
import one.zerosixteen.stackconnect.feature.appstore.common.FeatureViewModel

@Immutable
data class HiddenAppsState(
    val isLoading: Boolean = true,
    val isSyncing: Boolean = false,
    /** Its apps come from Google Play: they have a package and nothing to read again. */
    val isGooglePlay: Boolean = false,
    val apps: List<AppRow> = emptyList(),
)

/** The hidden apps of an account of either store. */
class HiddenAppsViewModel(
    private val accountId: String,
    provider: ProviderType,
    private val appStore: AppStoreAppRepository,
    play: PlayAppRepository,
    private val annotations: AppAnnotations,
    tracker: AnalyticsTracker,
) : FeatureViewModel(
        tracker,
        if (provider == ProviderType.GOOGLE_PLAY) AnalyticsScreen.GOOGLE_PLAY_ARCHIVED_APPS else AnalyticsScreen.ARCHIVED_APPS,
    ) {
    private val isGooglePlay = provider == ProviderType.GOOGLE_PLAY
    private val isSyncing = MutableStateFlow(false)

    private val rows: Flow<List<AppRow>> = if (isGooglePlay) {
        play.observeApps(accountId).map { apps ->
            apps.filter { it.isArchived }.map { AppRow(it.packageName, it.title ?: it.packageName, it.packageName, it.iconUrl) }
        }
    } else {
        combine(appStore.observeApps(accountId), appStore.observePhasedReleases()) { apps, phased ->
            apps.filter { it.isArchived }.map { it.toRow(phased) }
        }
    }

    val state: StateFlow<HiddenAppsState> = combine(rows, isSyncing) { apps, isSyncing ->
        HiddenAppsState(isLoading = false, isSyncing, isGooglePlay, apps)
    }.stateIn(viewModelScope, whileShown, HiddenAppsState(isGooglePlay = isGooglePlay))

    init {
        if (!isGooglePlay) viewModelScope.launch { sync() }
    }

    fun refresh() {
        viewModelScope.launch { sync()?.let { track(AnalyticsAction.REFRESH, it) } }
    }

    /** The account sync skips hidden apps, so they are read here, one by one. Failures leave what is stored. */
    private suspend fun sync(): Outcome<Unit>? {
        if (!isSyncing.compareAndSet(expect = false, update = true)) return null
        val results = rows.first().map { appStore.refreshVersions(accountId, it.id) }
        isSyncing.value = false
        return results.firstOrNull { it is Outcome.Failure } ?: Outcome.Success(Unit)
    }

    fun showAgain(id: String) {
        tap(AnalyticsButton.UNARCHIVE)
        viewModelScope.launch {
            if (!annotations.setArchived(accountId, id, false)) return@launch
            track(AnalyticsAction.TOGGLE_ARCHIVE, Outcome.Success(Unit), mapOf(AnalyticsParameterKey.ENABLED to false.analytics))
            offer(UiText.of(Res.string.app_visible_again), UiText.of(Res.string.now_card_undo)) {
                viewModelScope.launch { val _ = annotations.setArchived(accountId, id, true) }
            }
        }
    }
}
