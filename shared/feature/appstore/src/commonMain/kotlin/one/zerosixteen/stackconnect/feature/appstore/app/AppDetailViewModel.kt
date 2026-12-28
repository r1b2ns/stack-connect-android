package one.zerosixteen.stackconnect.feature.appstore.app

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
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
import one.zerosixteen.stackconnect.core.appstoreui.MISSING
import one.zerosixteen.stackconnect.core.appstoreui.Problem
import one.zerosixteen.stackconnect.core.catalog.Platforms
import one.zerosixteen.stackconnect.core.catalog.ReviewSubmissionStates
import one.zerosixteen.stackconnect.core.catalog.label
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.onFailure
import one.zerosixteen.stackconnect.core.common.onSuccess
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.AppModel
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.model.AppStoreState
import one.zerosixteen.stackconnect.core.model.AppStoreVersionModel
import one.zerosixteen.stackconnect.core.model.PhasedReleaseModel
import one.zerosixteen.stackconnect.core.model.VersionNumbers
import one.zerosixteen.stackconnect.core.model.canAdd
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.model.canView
import one.zerosixteen.stackconnect.core.model.isAppleIdSession
import one.zerosixteen.stackconnect.core.model.platformIcons
import one.zerosixteen.stackconnect.core.providers.AccountFeature
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.analytics
import one.zerosixteen.stackconnect.core.resources.android_offer_codes
import one.zerosixteen.stackconnect.core.resources.app_accessibility
import one.zerosixteen.stackconnect.core.resources.app_information
import one.zerosixteen.stackconnect.core.resources.app_privacy
import one.zerosixteen.stackconnect.core.resources.hide_item_state_hidden
import one.zerosixteen.stackconnect.core.resources.hide_item_state_visible
import one.zerosixteen.stackconnect.core.resources.history
import one.zerosixteen.stackconnect.core.resources.permission_denied
import one.zerosixteen.stackconnect.core.resources.pin_item_state_pinned
import one.zerosixteen.stackconnect.core.resources.pin_item_state_unpinned
import one.zerosixteen.stackconnect.core.resources.ratings_and_reviews
import one.zerosixteen.stackconnect.core.resources.revenue
import one.zerosixteen.stackconnect.core.resources.submissions
import one.zerosixteen.stackconnect.core.resources.testflight
import one.zerosixteen.stackconnect.core.resources.you_dont_have_permission_to_access_app
import one.zerosixteen.stackconnect.core.resources.you_dont_have_permission_to_access_app_ec7e
import one.zerosixteen.stackconnect.core.resources.you_dont_have_permission_to_edit_app_a978
import one.zerosixteen.stackconnect.core.resources.you_dont_have_permission_to_edit_app_ac0f
import one.zerosixteen.stackconnect.core.resources.you_dont_have_permission_to_edit_app_b773
import one.zerosixteen.stackconnect.core.resources.you_dont_have_permission_to_view
import one.zerosixteen.stackconnect.core.resources.you_dont_have_permission_to_view_1ee0
import one.zerosixteen.stackconnect.core.resources.you_dont_have_permission_to_view_ratings
import one.zerosixteen.stackconnect.core.sync.appstore.AppStoreOfferCodeRepository
import one.zerosixteen.stackconnect.core.sync.appstore.AppStoreSubmissionRepository
import one.zerosixteen.stackconnect.feature.appstore.common.StateLine
import one.zerosixteen.stackconnect.feature.appstore.common.stateLine
import one.zerosixteen.stackconnect.feature.appstore.list.toRow
import one.zerosixteen.stackconnect.feature.appstore.submit.VersionAction
import one.zerosixteen.stackconnect.feature.appstore.submit.VersionActionDependencies
import one.zerosixteen.stackconnect.feature.appstore.submit.VersionActionsViewModel
import one.zerosixteen.stackconnect.feature.appstore.submit.versionActions
import org.jetbrains.compose.resources.StringResource

/** A screen an app leads to, with the permission it asks for. */
enum class AppEntry(
    val title: StringResource,
    val button: AnalyticsButton,
    val denied: StringResource? = null,
    val isAllowed: (AccountModel) -> Boolean = { true },
) {
    INFORMATION(
        Res.string.app_information,
        AnalyticsButton.APP_INFORMATION,
        Res.string.you_dont_have_permission_to_edit_app_ac0f,
        { it.canEdit(AccountRuleResource.APPS) },
    ),
    SUBMISSIONS(
        Res.string.submissions,
        AnalyticsButton.SUBMISSIONS,
        Res.string.you_dont_have_permission_to_access_app,
        { it.canEdit(AccountRuleResource.APPS) },
    ),
    HISTORY(
        Res.string.history,
        AnalyticsButton.HISTORY,
        Res.string.you_dont_have_permission_to_access_app_ec7e,
        { it.canEdit(AccountRuleResource.APPS) },
    ),
    PRIVACY(
        Res.string.app_privacy,
        AnalyticsButton.APP_PRIVACY,
        Res.string.you_dont_have_permission_to_edit_app_a978,
        { it.canEdit(AccountRuleResource.APPS) },
    ),
    ACCESSIBILITY(
        Res.string.app_accessibility,
        AnalyticsButton.APP_ACCESSIBILITY,
        Res.string.you_dont_have_permission_to_edit_app_b773,
        { it.canEdit(AccountRuleResource.APPS) },
    ),
    REVIEWS(
        Res.string.ratings_and_reviews,
        AnalyticsButton.RATINGS_REVIEWS,
        Res.string.you_dont_have_permission_to_view_ratings,
        { it.canView(AccountRuleResource.REVIEW) },
    ),
    ANALYTICS(
        Res.string.analytics,
        AnalyticsButton.ANALYTICS,
        Res.string.you_dont_have_permission_to_view_1ee0,
        { it.canView(AccountRuleResource.ANALYTICS) },
    ),
    REVENUE(Res.string.revenue, AnalyticsButton.REVENUE),
    TEST_FLIGHT(
        Res.string.testflight,
        AnalyticsButton.TEST_FLIGHT,
        Res.string.you_dont_have_permission_to_view,
        { it.canView(AccountRuleResource.TEST_FLIGHT) },
    ),

    /** Shown only for an app with subscriptions, see [AppDetailState.showsOfferCodes]. */
    OFFER_CODES(
        Res.string.android_offer_codes,
        AnalyticsButton.OFFER_CODES,
        Res.string.you_dont_have_permission_to_edit_app_ac0f,
        { it.canEdit(AccountRuleResource.APPS) },
    ),
}

@Immutable
data class VersionRow(val version: AppStoreVersionModel, val line: StateLine?, val actions: List<VersionAction> = emptyList()) {
    val name: String get() = version.versionString ?: MISSING
}

@Immutable
data class PlatformVersions(val platform: AppPlatform, val iconUrl: String?, val versions: List<VersionRow>)

@Immutable
data class AppDetailState(
    val isLoading: Boolean = true,
    /** The app is not in the account any more, or a link names one that never was. */
    val isGone: Boolean = false,
    val name: String = "",
    val identifier: String = "",
    val iconUrl: String? = null,
    val isPinned: Boolean = false,
    val isHidden: Boolean = false,
    val platforms: List<PlatformVersions> = emptyList(),
    val hasRejection: Boolean = false,
    val hasUnresolvedIssues: Boolean = false,
    val canCreateVersion: Boolean = false,
    /** Why the account has no analytics at all. */
    val analyticsDenial: UiText? = null,
    val showsRevenue: Boolean = false,
    /** The connection can manage offer codes (capability `offerCodes`) and the app has subscriptions. */
    val showsOfferCodes: Boolean = false,
    val isRefreshing: Boolean = false,
)

class AppDetailViewModel(
    accountId: String,
    private val appId: String,
    actions: VersionActionDependencies,
    private val submissions: AppStoreSubmissionRepository,
    private val offerCodes: AppStoreOfferCodeRepository,
    flags: FeatureFlags,
    tracker: AnalyticsTracker,
) : VersionActionsViewModel(accountId, actions, tracker, AnalyticsScreen.APP_DETAIL) {
    private val isRefreshing = MutableStateFlow(false)
    private val hasUnresolvedIssues = MutableStateFlow(false)

    /** The last known answer, so that the entry shows at once; [loadOfferCodes] asks again. */
    private val hasSubscriptions = offerCodes.observeOffered(accountId, appId).map { it == true }

    private val account: StateFlow<AccountModel?> =
        actions.access.account(accountId).stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val stored = combine(
        actions.access.app(accountId, appId),
        actions.apps.observeVersions(accountId, appId),
        actions.apps.observePhasedReleases(),
        ::Stored,
    )

    val state: StateFlow<AppDetailState> = combine(
        stored,
        account,
        isRefreshing,
        combine(hasUnresolvedIssues, hasSubscriptions, ::Pair),
        flags.changes,
    ) { stored, account, isRefreshing, (hasIssues, hasSubscriptions), flags ->
        val app = stored.app ?: return@combine AppDetailState(isLoading = false, isGone = true)
        if (account == null) return@combine AppDetailState()
        val canView = account.canView(AccountRuleResource.VERSION)
        val shown = if (canView) stored.newest() else emptyList()
        AppDetailState(
            isLoading = false,
            name = app.name,
            identifier = app.bundleId,
            iconUrl = app.iconUrl,
            isPinned = app.isFavorite,
            isHidden = app.isArchived,
            platforms = shown.map { (platform, versions) ->
                PlatformVersions(platform, app.platformIcons[platform] ?: app.iconUrl, versions.map { it.toRow(account, stored.phased) })
            },
            hasRejection = shown.any { (_, versions) -> versions.any { it.appStoreState in rejections } },
            hasUnresolvedIssues = hasIssues,
            canCreateVersion = account.canAdd(AccountRuleResource.VERSION),
            analyticsDenial = AccountFeature.ANALYTICS_REPORTS.denial(account),
            showsRevenue = !account.isAppleIdSession || flags.isEnabled(FeatureFlag.APPLE_ID_SIGN_IN),
            showsOfferCodes = hasSubscriptions,
            isRefreshing = isRefreshing,
        )
    }.stateIn(viewModelScope, whileShown, AppDetailState())

    init {
        viewModelScope.launch { load() }
    }

    fun refresh() {
        viewModelScope.launch { load()?.let { track(AnalyticsAction.REFRESH, it) } }
    }

    private suspend fun load(): Outcome<Unit>? {
        if (!isRefreshing.compareAndSet(expect = false, update = true)) return null
        val outcome = coroutineScope {
            launch { loadSubmissions() }
            launch { loadOfferCodes() }
            actions.apps.refreshVersions(accountId, appId).onSuccess { loadPhasedReleases() }
        }
        isRefreshing.value = false
        outcome.onFailure { tellRefreshFailed(it, ::refresh) }
        return outcome
    }

    /** Only for the mark on the row: without an answer there is none. */
    private suspend fun loadSubmissions() {
        val _ = submissions.load(accountId, appId).onSuccess { all ->
            hasUnresolvedIssues.value = all.any { it.state == ReviewSubmissionStates.UNRESOLVED_ISSUES }
        }
    }

    /** Only for the entry: a failed check keeps the last known answer. */
    private suspend fun loadOfferCodes() = offerCodes.refreshOffered(accountId, appId)

    private suspend fun loadPhasedReleases() = coroutineScope {
        stored
            .first()
            .newest()
            .flatMap { (_, versions) -> versions }
            .filter { it.appStoreState == AppStoreState.READY_FOR_SALE }
            .forEach { version -> launch { val _ = actions.apps.refreshPhasedRelease(accountId, version.id) } }
    }

    override suspend fun onActionDone(action: VersionAction) = Unit

    /** `true` when the entry may be opened. If not, the user is told why. */
    fun open(entry: AppEntry): Boolean {
        val account = account.value ?: return false
        tap(entry.button)
        if (entry.isAllowed(account)) return true
        entry.denied?.let { show(Problem(UiText.of(it), title = UiText.of(Res.string.permission_denied))) }
        return false
    }

    fun togglePin() = change { app ->
        val isPinned = !app.isFavorite
        tap(AnalyticsButton.FAVORITE)
        if (actions.apps.setFavorite(app, isPinned)) {
            track(AnalyticsAction.TOGGLE_FAVORITE, isPinned)
            tell(if (isPinned) Res.string.pin_item_state_pinned else Res.string.pin_item_state_unpinned)
        }
    }

    fun toggleHidden() = change { app ->
        val isHidden = !app.isArchived
        tap(AnalyticsButton.ARCHIVE)
        if (actions.apps.setArchived(app, isHidden)) {
            track(AnalyticsAction.TOGGLE_ARCHIVE, isHidden)
            tell(if (isHidden) Res.string.hide_item_state_hidden else Res.string.hide_item_state_visible)
        }
    }

    private fun track(action: AnalyticsAction, isOn: Boolean) =
        track(action, Outcome.Success(Unit), mapOf(AnalyticsParameterKey.ENABLED to isOn.analytics))

    private fun change(block: suspend (AppModel) -> Unit) {
        viewModelScope.launch {
            actions.access
                .app(accountId, appId)
                .first()
                ?.let { block(it) }
        }
    }

    private class Stored(val app: AppModel?, val versions: List<AppStoreVersionModel>, val phased: Map<String, PhasedReleaseModel>) {
        /** The two newest of each platform, by platform name. A version without a platform counts as iOS. */
        fun newest(): List<Pair<AppPlatform, List<AppStoreVersionModel>>> = versions
            .groupBy { it.platform?.takeIf { platform -> platform != AppPlatform.UNKNOWN } ?: AppPlatform.IOS }
            .mapValues { (_, versions) -> versions.sortedWith(compareByDescending(VersionNumbers) { it.versionString }).take(SHOWN) }
            .toList()
            .sortedBy { (platform, _) -> platform }
    }

    private companion object {
        const val SHOWN = 2
        val rejections = setOf(AppStoreState.REJECTED, AppStoreState.METADATA_REJECTED)

        fun AppStoreVersionModel.toRow(account: AccountModel, phased: Map<String, PhasedReleaseModel>): VersionRow {
            // The two actions of a running phased release are in the version itself, with the day it is on.
            val offered = setOf(
                AppStoreState.PREPARE_FOR_SUBMISSION,
                AppStoreState.PENDING_DEVELOPER_RELEASE,
                AppStoreState.IN_REVIEW,
                AppStoreState.WAITING_FOR_REVIEW,
            )
            val actions = if (appStoreState in offered) versionActions(appStoreState, null, account).asReversed() else emptyList()
            return VersionRow(this, stateLine(appStoreState, null, null, phased[id]), actions)
        }
    }
}
