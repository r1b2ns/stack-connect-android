package one.zerosixteen.stackconnect.feature.googleplay.list

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.asDateTime
import one.zerosixteen.stackconnect.core.appstoreui.asTime
import one.zerosixteen.stackconnect.core.appstoreui.toProblem
import one.zerosixteen.stackconnect.core.catalog.StatusLabel
import one.zerosixteen.stackconnect.core.catalog.label
import one.zerosixteen.stackconnect.core.catalog.title
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.map
import one.zerosixteen.stackconnect.core.common.onFailure
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.GooglePlayAppItem
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseSummaryModel
import one.zerosixteen.stackconnect.core.model.GooglePlayTrackKind
import one.zerosixteen.stackconnect.core.model.SyncMetadata
import one.zerosixteen.stackconnect.core.model.allowsApp
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.core.model.canView
import one.zerosixteen.stackconnect.core.model.headline
import one.zerosixteen.stackconnect.core.model.releasesByTrack
import one.zerosixteen.stackconnect.core.model.shortName
import one.zerosixteen.stackconnect.core.providers.AccountIssue
import one.zerosixteen.stackconnect.core.providers.errors.PlayOperation
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.app_hidden
import one.zerosixteen.stackconnect.core.resources.now_card_undo
import one.zerosixteen.stackconnect.core.resources.pin_item_state_pinned
import one.zerosixteen.stackconnect.core.resources.pin_item_state_unpinned
import one.zerosixteen.stackconnect.core.resources.this_account_doesnt_have_permission_to_0eef
import one.zerosixteen.stackconnect.core.sync.SyncService
import one.zerosixteen.stackconnect.core.sync.data.PlayAppRepository
import one.zerosixteen.stackconnect.core.sync.play.PlayReleaseSummaries.Trigger
import one.zerosixteen.stackconnect.feature.googleplay.common.PlayAccess
import one.zerosixteen.stackconnect.feature.googleplay.common.PlayFailure
import one.zerosixteen.stackconnect.feature.googleplay.common.PlayViewModel
import java.time.LocalDate
import java.time.ZoneId
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlin.time.toJavaInstant

/** What one track of an app is doing. */
@Immutable
internal data class TrackLine(val track: UiText, val label: StatusLabel, val version: String?)

@Immutable
internal data class AppRow(
    val packageName: String,
    /** The package name for an app Google gave no name for. */
    val name: String,
    val iconUrl: String? = null,
    val lines: List<TrackLine> = emptyList(),
    val isPinned: Boolean = false,
    val isManual: Boolean = false,
) {
    val hasName: Boolean get() = name != packageName
}

@Immutable
internal data class AppListState(
    val accountName: String = "",
    val isLoading: Boolean = true,
    val isSyncing: Boolean = false,
    /** What is wrong with the account, the most serious first. */
    val issues: List<AccountIssue> = emptyList(),
    val canViewUsers: Boolean = false,
    val canRemove: Boolean = false,
    val apps: List<AppRow> = emptyList(),
    val hasHidden: Boolean = false,
    /** Google's quota is used up until then. */
    val pausedUntil: String? = null,
    val failure: PlayFailure? = null,
) {
    /** The most serious one: it decides what the screen offers. */
    val issue: AccountIssue? get() = issues.firstOrNull()

    val pinned: List<AppRow> get() = apps.filter { it.isPinned }
    val others: List<AppRow> get() = apps.filterNot { it.isPinned }
}

internal class AppListDependencies(
    val access: PlayAccess,
    val apps: PlayAppRepository,
    val sync: SyncService,
    val clock: Clock,
)

internal class AppListViewModel(accountId: String, private val dependencies: AppListDependencies, tracker: AnalyticsTracker) :
    PlayViewModel(accountId, dependencies.access, tracker, AnalyticsScreen.GOOGLE_PLAY_APP_LIST) {
    private class Progress(val isRefreshing: Boolean = false, val failure: PlayFailure? = null)

    private class About(val account: AccountModel?, val sync: SyncMetadata?, val issues: List<AccountIssue>) {
        val isDisconnected = issues.any { it.isDisconnected }
    }

    private class Stored(val apps: List<GooglePlayAppItem>, val releases: Map<String, List<TrackLine>>, val quotaEnd: Instant?)

    private val progress = MutableStateFlow(Progress())

    private val about = combine(
        account,
        access.accounts.syncMetadata,
        access.caller.observeIssues(accountId),
    ) { account, sync, issues -> About(account, sync[accountId], issues) }

    private val stored = combine(
        dependencies.apps.observeApps(accountId),
        dependencies.apps.observeReleases(),
        dependencies.apps.observeQuotaCooldown(accountId),
    ) { apps, releases, quota ->
        Stored(apps, releases.filter { it.accountId == accountId }.associate { it.packageName to trackLines(it.summaries) }, quota?.until)
    }

    val state: StateFlow<AppListState> =
        combine(about, stored, dependencies.sync.state, progress) { about, stored, sync, progress ->
            val account = about.account
            val isSyncing = progress.isRefreshing || accountId in sync.accountsInProgress
            val inScope = stored.apps.filter { account?.allowsApp(it.packageName) != false }
            val lastError = about.sync?.lastError?.let { PlayFailure(UiText.Plain(it)) }
            AppListState(
                accountName = account?.name.orEmpty(),
                isLoading = stored.apps.isEmpty() && (isSyncing || about.sync == null) && !about.isDisconnected,
                isSyncing = isSyncing,
                issues = about.issues,
                canViewUsers = account?.canView(AccountRuleResource.USERS) == true,
                canRemove = account?.canDelete(AccountRuleResource.APPS) == true,
                apps = inScope.filterNot { it.isArchived }.map { it.toRow(stored.releases[it.packageName].orEmpty()) },
                hasHidden = inScope.any { it.isArchived },
                pausedUntil = stored.quotaEnd?.takeIf { it > dependencies.clock.now() }?.let(::moment),
                // What is wrong with the account is said above the list.
                failure = (progress.failure ?: lastError).takeIf { !isSyncing && !about.isDisconnected },
            )
        }.stateIn(viewModelScope, whileShown, AppListState())

    init {
        viewModelScope.launch {
            val last = access.accounts.syncMetadata
                .first()[accountId]
                ?.lastSyncedAt
            if (last == null || dependencies.clock.now() - last > FRESH) dependencies.sync.sync()
        }
    }

    /** Also asks once whether the quota is free again. */
    fun refresh() {
        if (progress.value.isRefreshing) return
        progress.value = Progress(isRefreshing = true)
        viewModelScope.launch {
            val outcome = withAccount { account ->
                when (val apps = dependencies.apps.refreshApps(account)) {
                    is Outcome.Success -> refreshReleases(account, apps.value)
                    is Outcome.Failure -> apps
                }
            }
            track(AnalyticsAction.REFRESH, outcome)
            progress.value = Progress(failure = outcome.errorOrNull()?.let { explain(it, PlayOperation.GENERAL) })
        }
    }

    private suspend fun refreshReleases(account: AccountModel, apps: List<GooglePlayAppItem>): Outcome<Unit> {
        if (!account.canView(AccountRuleResource.VERSION)) return Outcome.Success(Unit)
        val hidden = dependencies.apps
            .observeApps(accountId)
            .first()
            .filter { it.isArchived }
            .map { it.packageName }
        val packages = apps.map { it.packageName } - hidden.toSet()
        // A used up quota is told below the list: it is no failure.
        return dependencies.apps.refreshReleases(account, packages, Trigger.PULL_TO_REFRESH).map { }
    }

    fun togglePin(row: AppRow) {
        tap(AnalyticsButton.FAVORITE)
        viewModelScope.launch {
            val isPinned = !row.isPinned
            if (dependencies.apps.setFavorite(accountId, row.packageName, isPinned)) {
                trackToggle(AnalyticsAction.TOGGLE_FAVORITE, isPinned)
                tell(if (isPinned) Res.string.pin_item_state_pinned else Res.string.pin_item_state_unpinned)
            }
        }
    }

    fun hide(row: AppRow) {
        tap(AnalyticsButton.ARCHIVE)
        setHidden(row, true) { offer(UiText.of(Res.string.app_hidden), UiText.of(Res.string.now_card_undo)) { setHidden(row, false) } }
    }

    private fun setHidden(row: AppRow, isHidden: Boolean, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            if (dependencies.apps.setArchived(accountId, row.packageName, isHidden)) {
                trackToggle(AnalyticsAction.TOGGLE_ARCHIVE, isHidden)
                onDone()
            }
        }
    }

    /** Only from this list: the app stays on Google Play. */
    fun remove(row: AppRow) {
        tap(AnalyticsButton.REMOVE)
        if (!state.value.canRemove) {
            tell(Res.string.this_account_doesnt_have_permission_to_0eef)
            return
        }
        write(
            AnalyticsAction.REMOVE_GOOGLE_PLAY_APP,
            onFailure = { error -> viewModelScope.launch { show(explain(error, PlayOperation.GENERAL).toProblem()) } },
            change = { dependencies.apps.removeApp(accountId, row.packageName) },
        ) { }
    }

    private companion object {
        /** The app syncs on its own: opening the list again and again does not start another round. */
        val FRESH = 5.minutes
    }
}

/** The release that says most about each track, the tracks in Play Console's order. */
internal fun trackLines(summaries: List<GooglePlayReleaseSummaryModel>): List<TrackLine> =
    summaries.releasesByTrack().mapNotNull { (track, releases) ->
        releases.headline()?.let { TrackLine(GooglePlayTrackKind.of(track).title, it.lifecycleState.label, it.shortName) }
    }

internal fun GooglePlayAppItem.toRow(lines: List<TrackLine> = emptyList()) = AppRow(
    packageName,
    title?.ifBlank { null } ?: packageName,
    iconUrl,
    lines,
    isPinned = isFavorite,
    isManual = isManuallyAdded,
)

/** The time, with its day unless that is today. */
private fun moment(instant: Instant): String {
    val zone = ZoneId.systemDefault()
    val isToday = instant.toJavaInstant().atZone(zone).toLocalDate() == LocalDate.now(zone)
    return if (isToday) instant.asTime() else instant.asDateTime()
}
