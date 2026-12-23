package one.zerosixteen.stackconnect.feature.appstoreteam.reports

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.FeatureViewModel
import one.zerosixteen.stackconnect.core.appstoreui.StoreAccess
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.providers.AccountFeature
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_report_hidden
import one.zerosixteen.stackconnect.core.resources.now_card_undo
import one.zerosixteen.stackconnect.core.sync.data.AnalyticsReportStore
import one.zerosixteen.stackconnect.core.sync.data.AppStoreReportsRepository
import kotlin.time.Clock

class ReportDependencies(
    val access: StoreAccess,
    val reports: AppStoreReportsRepository,
    val store: AnalyticsReportStore,
    val preferences: PreferenceStore,
    val clock: Clock,
)

@Immutable
data class ReportsState(
    val isLoading: Boolean = true,
    /** Why this account has no reports. */
    val denial: UiText? = null,
    val pinned: List<CatalogReport> = emptyList(),
    /** What is neither pinned nor hidden. */
    val sections: List<Pair<ReportCategory, List<CatalogReport>>> = emptyList(),
    val hidden: List<CatalogReport> = emptyList(),
    val showsIntro: Boolean = false,
)

/** The reports there are. They are always the same: nothing is read from Apple. */
class ReportsViewModel(accountId: String, private val appId: String, dependencies: ReportDependencies, tracker: AnalyticsTracker) :
    FeatureViewModel(tracker, AnalyticsScreen.ANALYTICS_REPORTS) {
    private val preferences = dependencies.preferences
    private val pinnedKey = PreferenceKeys.analyticsFavorites(appId)
    private val hiddenKey = PreferenceKeys.analyticsHidden(appId)

    val state: StateFlow<ReportsState> = combine(
        preferences.observe(pinnedKey),
        preferences.observe(hiddenKey),
        preferences.observe(introKey),
        dependencies.access.account(accountId),
    ) { pinned, hidden, hasSeenIntro, account ->
        val others = ReportCatalog.all.filter { it.name !in pinned && it.name !in hidden }
        val denial = account?.let(AccountFeature.ANALYTICS_REPORTS::denial)
        ReportsState(
            isLoading = false,
            denial,
            pinned = ReportCatalog.all.filter { it.name in pinned },
            sections = others.groupBy { it.category }.toList(),
            // A backup from elsewhere could have one in both.
            hidden = ReportCatalog.all.filter { it.name in hidden && it.name !in pinned },
            showsIntro = !hasSeenIntro && denial == null,
        )
    }.stateIn(viewModelScope, whileShown, ReportsState())

    fun closeIntro() {
        tap(AnalyticsButton.CONTINUE, AnalyticsScreen.ONBOARDING)
        val _ = viewModelScope.launch { preferences.set(introKey, true) }
    }

    fun setPinned(report: CatalogReport, isPinned: Boolean) {
        tap(AnalyticsButton.FAVORITE)
        change(AnalyticsAction.TOGGLE_FAVORITE, isPinned) {
            if (isPinned) preferences.update(hiddenKey) { it - report.name }
            preferences.update(pinnedKey) { if (isPinned) it + report.name else it - report.name }
        }
    }

    fun setHidden(report: CatalogReport, isHidden: Boolean) {
        tap(AnalyticsButton.HIDE)
        val wasPinned = report in state.value.pinned
        change(AnalyticsAction.TOGGLE_HIDDEN, isHidden) {
            if (isHidden) preferences.update(pinnedKey) { it - report.name }
            preferences.update(hiddenKey) { if (isHidden) it + report.name else it - report.name }
            if (isHidden) {
                offer(UiText.of(Res.string.android_report_hidden), UiText.of(Res.string.now_card_undo)) {
                    if (wasPinned) setPinned(report, true) else setHidden(report, false)
                }
            }
        }
    }

    private fun change(action: AnalyticsAction, isOn: Boolean, change: suspend () -> Unit) {
        val _ = viewModelScope.launch {
            change()
            track(action, Outcome.Success(Unit), mapOf(AnalyticsParameterKey.ENABLED to isOn.analytics))
        }
    }

    private companion object {
        val introKey = PreferenceKeys.hasSeenOnboarding("analytics")
    }
}
