package one.zerosixteen.stackconnect.feature.firebase.analytics

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import io.github.r1b2ns.stackcore.AnalyticsDashboardInfo
import io.github.r1b2ns.stackcore.AnalyticsSummaryInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.now.data.FirebaseNumbersRepository
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import one.zerosixteen.stackconnect.core.sync.data.storageOutcome
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseAccess
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseArea
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseFailure
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseViewModel
import one.zerosixteen.stackconnect.feature.firebase.common.LoadState
import one.zerosixteen.stackconnect.feature.firebase.config.summary

@Immutable
data class DashboardState(
    val load: LoadState = LoadState(),
    /** `null` until it is read. */
    val dashboard: AnalyticsDashboardInfo? = null,
)

/** Google Analytics of one project. Nothing is stored but the numbers the Now tab shows. */
class DashboardViewModel(
    accountId: String,
    override val projectId: String,
    private val connections: AccountConnections,
    private val numbers: FirebaseNumbersRepository,
    access: FirebaseAccess,
    tracker: AnalyticsTracker,
) : FirebaseViewModel(accountId, access, FirebaseArea.ANALYTICS, tracker, AnalyticsScreen.ANALYTICS_DASHBOARD) {
    private val dashboard = MutableStateFlow<AnalyticsDashboardInfo?>(null)

    val state: StateFlow<DashboardState> = combine(loads, dashboard, ::DashboardState)
        .stateIn(viewModelScope, whileShown, DashboardState())

    init {
        read()
    }

    fun refresh() = read(isManual = true)

    override fun onAccessGranted() = read()

    private fun read(isManual: Boolean = false) = load(isManual, hasContent = { dashboard.value != null }, retry = ::refresh) {
        storageOutcome {
            val read = connections
                .firebase(accountId)
                .getOrThrow()
                .dashboard(projectId)
                .getOrThrow()
            dashboard.value = read
            numbers.record(accountId, projectId, read.summary)
        }
    }

    private val AnalyticsDashboardInfo.summary: AnalyticsSummaryInfo
        get() = AnalyticsSummaryInfo(activeUsers, realtime, crashFreeUsersRate, versionStability = null)

    /** Google answers the same when the role is missing on the project and on the property: only the first hides the property. */
    override suspend fun explain(error: AppError): FirebaseFailure {
        if (error !is AppError.Forbidden) return super.explain(error)
        val property = connections
            .firebase(accountId)
            .getOrNull()
            ?.analyticsProperty(projectId)
            ?.getOrNull()
        return if (property == null) super.explain(error) else access.missingProperty(accountId, error, projectId)
    }
}
