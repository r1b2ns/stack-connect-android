package one.zerosixteen.stackconnect.feature.appstore.list

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.analytics.generated.SyncTrigger
import one.zerosixteen.stackconnect.core.appstoreui.FeatureViewModel
import one.zerosixteen.stackconnect.core.catalog.label
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.AppModel
import one.zerosixteen.stackconnect.core.model.PhasedReleaseModel
import one.zerosixteen.stackconnect.core.model.SyncMetadata
import one.zerosixteen.stackconnect.core.model.allowsApp
import one.zerosixteen.stackconnect.core.model.canView
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.providers.AccountIssue
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.app_hidden
import one.zerosixteen.stackconnect.core.resources.now_card_undo
import one.zerosixteen.stackconnect.core.resources.pin_item_state_pinned
import one.zerosixteen.stackconnect.core.resources.pin_item_state_unpinned
import one.zerosixteen.stackconnect.core.resources.retry_9420
import one.zerosixteen.stackconnect.core.sync.SyncRequest
import one.zerosixteen.stackconnect.core.sync.SyncService
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.data.AppStoreAppRepository
import one.zerosixteen.stackconnect.feature.appstore.common.AccountHealth
import one.zerosixteen.stackconnect.feature.appstore.common.StateLine
import one.zerosixteen.stackconnect.feature.appstore.common.stateLines
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

@Immutable
data class AppRow(
    val id: String,
    val name: String,
    /** The bundle id, or the package of a Google Play app. */
    val identifier: String,
    val iconUrl: String? = null,
    val lines: List<StateLine> = emptyList(),
    val isPinned: Boolean = false,
)

@Immutable
data class AppListState(
    val accountName: String = "",
    val isLoading: Boolean = true,
    val isSyncing: Boolean = false,
    /** What is wrong with the account, the most serious first. */
    val issues: List<AccountIssue> = emptyList(),
    val canViewUsers: Boolean = false,
    val showsTip: Boolean = false,
    val apps: List<AppRow> = emptyList(),
    /** Why the last sync failed. */
    val syncError: String? = null,
) {
    /** The most serious one: it decides what the screen offers. */
    val issue: AccountIssue? get() = issues.firstOrNull()

    val pinned: List<AppRow> get() = apps.filter { it.isPinned }
    val others: List<AppRow> get() = apps.filterNot { it.isPinned }
}

class AppListDependencies(
    val accounts: AccountRepository,
    val apps: AppStoreAppRepository,
    val health: AccountHealth,
    val sync: SyncService,
    val preferences: PreferenceStore,
    val clock: Clock,
)

class AppListViewModel(private val accountId: String, private val dependencies: AppListDependencies, tracker: AnalyticsTracker) :
    FeatureViewModel(tracker, AnalyticsScreen.APP_LIST) {
    private val isRefreshing = MutableStateFlow(false)

    private val about = combine(
        dependencies.accounts.observe(accountId),
        dependencies.accounts.syncMetadata,
        dependencies.health.observe(accountId),
        dependencies.preferences.observe(tipSeen),
        ::About,
    )

    val state: StateFlow<AppListState> = combine(
        about,
        dependencies.apps.observeApps(accountId),
        dependencies.apps.observePhasedReleases(),
        dependencies.sync.state,
        isRefreshing,
    ) { about, apps, phased, sync, isRefreshing ->
        val account = about.account
        val isSyncing = isRefreshing || accountId in sync.accountsInProgress
        val rows = apps
            .filter { !it.isArchived && account?.allowsApp(it.bundleId) != false }
            .sortedWith(newestFirst)
            .map { it.toRow(phased) }
        AppListState(
            accountName = account?.name.orEmpty(),
            isLoading = apps.isEmpty() && (isSyncing || about.sync[accountId] == null) && about.issues.none { it.isDisconnected },
            isSyncing = isSyncing,
            issues = about.issues,
            canViewUsers = account?.canView(AccountRuleResource.USERS) == true,
            showsTip = !about.isTipSeen && rows.isNotEmpty(),
            apps = rows,
            syncError = about.sync[accountId]?.lastError,
        )
    }.stateIn(viewModelScope, whileShown, AppListState())

    init {
        viewModelScope.launch {
            val last = dependencies.accounts.syncMetadata
                .first()[accountId]
                ?.lastSyncedAt
            if (last == null || dependencies.clock.now() - last > FRESH) dependencies.sync.sync()
        }
    }

    fun refresh() {
        if (!isRefreshing.compareAndSet(expect = false, update = true)) return
        viewModelScope.launch {
            dependencies.sync.sync(SyncRequest(trigger = SyncTrigger.MANUAL, screen = screen)).join()
            isRefreshing.value = false
            val error = dependencies.accounts.syncMetadata
                .first()[accountId]
                ?.lastError
            track(AnalyticsAction.REFRESH, if (error == null) Outcome.Success(Unit) else Outcome.Failure(AppError.Unknown()))
            // An empty list says it in the middle of the screen.
            if (error != null && state.value.apps.isNotEmpty()) offer(UiText.Plain(error), UiText.of(Res.string.retry_9420), ::refresh)
        }
    }

    fun togglePin(id: String) = change(id) { app ->
        val isPinned = !app.isFavorite
        tap(AnalyticsButton.FAVORITE)
        if (dependencies.apps.setFavorite(app, isPinned)) {
            trackToggle(AnalyticsAction.TOGGLE_FAVORITE, isPinned)
            tell(if (isPinned) Res.string.pin_item_state_pinned else Res.string.pin_item_state_unpinned)
        }
    }

    fun hide(id: String) = change(id) { app ->
        tap(AnalyticsButton.ARCHIVE)
        if (dependencies.apps.setArchived(app, true)) {
            trackToggle(AnalyticsAction.TOGGLE_ARCHIVE, isOn = true)
            offer(UiText.of(Res.string.app_hidden), UiText.of(Res.string.now_card_undo)) { showAgain(app) }
        }
    }

    private fun showAgain(app: AppModel) {
        viewModelScope.launch {
            if (dependencies.apps.setArchived(app, false)) trackToggle(AnalyticsAction.TOGGLE_ARCHIVE, isOn = false)
        }
    }

    fun dismissTip() {
        viewModelScope.launch { dependencies.preferences.set(tipSeen, true) }
    }

    private fun trackToggle(action: AnalyticsAction, isOn: Boolean) =
        track(action, Outcome.Success(Unit), mapOf(AnalyticsParameterKey.ENABLED to isOn.analytics))

    private fun change(id: String, block: suspend (AppModel) -> Unit) {
        viewModelScope.launch {
            dependencies.apps
                .observeApp(accountId, id)
                .first()
                ?.let { block(it) }
        }
    }

    private class About(
        val account: AccountModel?,
        val sync: Map<String, SyncMetadata>,
        val issues: List<AccountIssue>,
        val isTipSeen: Boolean,
    )

    private companion object {
        val tipSeen = PreferenceKeys.hasSeenOnboarding("appListTip")

        /** The app syncs on its own: opening a list again and again does not start another round. */
        val FRESH = 5.minutes
        val newestFirst = compareByDescending<AppModel, Instant?>(nullsFirst()) { it.lastModifiedDate }.thenBy { it.name.lowercase() }
    }
}

internal fun AppModel.toRow(phased: Map<String, PhasedReleaseModel>) =
    AppRow(id, name, bundleId, iconUrl, stateLines(phased), isPinned = isFavorite)
