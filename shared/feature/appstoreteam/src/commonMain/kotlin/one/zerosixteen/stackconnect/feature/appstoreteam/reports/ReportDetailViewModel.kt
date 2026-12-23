package one.zerosixteen.stackconnect.feature.appstoreteam.reports

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.FeatureViewModel
import one.zerosixteen.stackconnect.core.appstoreui.toProblem
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.providers.errors.AppStoreErrors
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.an_admin_must_enable_analytics_reports_093d
import one.zerosixteen.stackconnect.core.resources.an_admin_must_reactivate_analytics_07a0
import one.zerosixteen.stackconnect.core.resources.android_reports_enabled
import one.zerosixteen.stackconnect.core.sync.data.ReportAnswer
import one.zerosixteen.stackconnect.core.sync.data.ReportGranularity
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/** How long Apple usually takes for the first reports. */
internal val usualWait = 48.hours

@Immutable
data class ReportDetailState(
    val granularity: ReportGranularity = ReportGranularity.DAILY,
    /** `null` while it loads for the first time. */
    val answer: ReportAnswer? = null,
    val isLoading: Boolean = true,
    val error: UiText? = null,
    val canEnable: Boolean = false,
    val now: Instant = Instant.DISTANT_PAST,
)

class ReportDetailViewModel(
    private val accountId: String,
    private val appId: String,
    name: String,
    private val dependencies: ReportDependencies,
    tracker: AnalyticsTracker,
) : FeatureViewModel(tracker, AnalyticsScreen.ANALYTICS_REPORT_DETAIL) {
    val report: CatalogReport = checkNotNull(ReportCatalog.find(name)) { "No such report" }
    private val content = MutableStateFlow(Content())
    private var loading: Job? = null

    val state: StateFlow<ReportDetailState> = combine(content, dependencies.access.account(accountId)) { content, account ->
        ReportDetailState(
            content.granularity,
            content.answers[content.granularity],
            content.isLoading,
            content.error,
            canEnable = account?.canEdit(AccountRuleResource.ANALYTICS) == true,
            now = dependencies.clock.now(),
        )
    }.stateIn(viewModelScope, whileShown, ReportDetailState())

    init {
        load()
    }

    fun pick(granularity: ReportGranularity) {
        if (granularity == content.value.granularity) return
        content.update { it.copy(granularity = granularity, error = null) }
        if (content.value.answers[granularity] is ReportAnswer.Loaded) {
            loading?.cancel()
            content.update { it.copy(isLoading = false) }
        } else {
            load()
        }
    }

    fun tryAgain() {
        tap(AnalyticsButton.TRY_AGAIN)
        load()
    }

    fun refresh() = load()

    /** A slow answer for another granularity must not replace this one. */
    private fun load() {
        loading?.cancel()
        val granularity = content.value.granularity
        content.update { it.copy(isLoading = true, error = null) }
        loading = viewModelScope.launch {
            val appName = dependencies.access
                .app(accountId, appId)
                .first()
                ?.name ?: appId
            val outcome = dependencies.reports.load(accountId, report.key(appId), granularity, appName)
            content.update { before ->
                when (outcome) {
                    is Outcome.Success -> before.copy(answers = before.answers + (granularity to outcome.value), isLoading = false)
                    is Outcome.Failure -> before.copy(isLoading = false, error = AppStoreErrors.text(outcome.error))
                }
            }
        }
    }

    /** Asks for the reports, or asks again when Apple stopped making them. */
    fun enable(isAgain: Boolean) {
        tap(if (isAgain) AnalyticsButton.REACTIVATE else AnalyticsButton.ENABLE_REPORTS)
        write(
            if (isAgain) AnalyticsAction.REACTIVATE_REPORTS else AnalyticsAction.ENABLE_REPORTS,
            onFailure = { error ->
                val problem = error.toProblem()
                val adminOnly = if (isAgain) {
                    Res.string.an_admin_must_reactivate_analytics_07a0
                } else {
                    Res.string.an_admin_must_enable_analytics_reports_093d
                }
                show(if (error is AppError.Forbidden) problem.copy(text = UiText.of(adminOnly)) else problem)
            },
            change = { dependencies.access.withAccount(accountId) { dependencies.reports.enable(it, appId) } },
        ) {
            tell(Res.string.android_reports_enabled)
            content.update { it.copy(answers = emptyMap()) }
            load()
        }
    }

    private data class Content(
        val granularity: ReportGranularity = ReportGranularity.DAILY,
        val answers: Map<ReportGranularity, ReportAnswer> = emptyMap(),
        val isLoading: Boolean = true,
        val error: UiText? = null,
    )
}
