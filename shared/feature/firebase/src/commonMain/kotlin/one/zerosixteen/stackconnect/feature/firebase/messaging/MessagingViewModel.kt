package one.zerosixteen.stackconnect.feature.firebase.messaging

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import io.github.r1b2ns.stackcore.CloudMessageDeliveryDay
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.model.CampaignRecord
import one.zerosixteen.stackconnect.core.model.FirebaseAppModel
import one.zerosixteen.stackconnect.core.model.FirebaseAppPlatform
import one.zerosixteen.stackconnect.core.model.displayName
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_fcm_campaign_deleted
import one.zerosixteen.stackconnect.core.resources.android_fcm_unknown_message
import one.zerosixteen.stackconnect.core.resources.campaign_sent
import one.zerosixteen.stackconnect.core.resources.now_card_undo
import one.zerosixteen.stackconnect.core.sync.data.FirebaseProjectRepository
import one.zerosixteen.stackconnect.core.sync.data.storageOutcome
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseAccess
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseArea
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseViewModel
import one.zerosixteen.stackconnect.feature.firebase.common.LoadState
import one.zerosixteen.stackconnect.feature.firebase.common.text
import java.time.LocalDate
import java.time.format.DateTimeParseException

/** How the pushes of one day did in one app. The percents go from 0 to 100. */
@Immutable
data class DeliveryReport(
    val id: String,
    val appName: String,
    val date: LocalDate?,
    val label: String?,
    val accepted: Long,
    val delivered: Double?,
    val collapsed: Double?,
    val dropped: Double,
)

@Immutable
data class FailedReport(val appId: String, val appName: String, val message: UiText)

/** @param reports `null` until they are read once */
@Immutable
data class ReportsState(
    val load: LoadState = LoadState(),
    val reports: List<DeliveryReport>? = null,
    val failed: List<FailedReport> = emptyList(),
    val hasAndroidApps: Boolean = true,
)

@Immutable
data class MessagingState(
    /** `null` until they are read. */
    val campaigns: List<CampaignRecord>? = null,
    val reports: ReportsState = ReportsState(),
)

class MessagingViewModel(
    accountId: String,
    override val projectId: String,
    private val campaigns: Campaigns,
    private val projects: FirebaseProjectRepository,
    private val connections: AccountConnections,
    access: FirebaseAccess,
    tracker: AnalyticsTracker,
) : FirebaseViewModel(accountId, access, FirebaseArea.MESSAGING, tracker, AnalyticsScreen.MESSAGING) {
    private class Read(val byApp: Map<String, List<DeliveryReport>>, val failed: List<FailedReport>)

    private val read = MutableStateFlow<Read?>(null)
    private var isAsked = false

    val state: StateFlow<MessagingState> = combine(campaigns.observe(projectId), read, loads) { campaigns, read, load ->
        val reports = read
            ?.byApp
            ?.values
            ?.flatten()
            ?.sortedWith(newestFirst)
        MessagingState(campaigns, ReportsState(load, reports, read?.failed.orEmpty(), read?.byApp?.isEmpty() != true))
    }.stateIn(viewModelScope, whileShown, MessagingState())

    /** The first time the user looks at them. */
    fun openReports() {
        if (isAsked) return
        isAsked = true
        loadReports()
    }

    fun refresh() = loadReports(isManual = true)

    override fun onAccessGranted() = loadReports()

    private fun loadReports(isManual: Boolean = false) = load(isManual, hasContent = { read.value != null }, retry = ::refresh) {
        storageOutcome {
            val apps = androidApps()
            val source = connections.firebase(accountId).getOrThrow()
            val slots = Semaphore(AT_ONCE)
            val answers = coroutineScope {
                apps.map { app -> async { app to slots.withPermit { source.deliveryData(projectId, app.appId) } } }.awaitAll()
            }
            val failures = answers.mapNotNull { (app, answer) -> answer.errorOrNull()?.let { app to it } }
            // Nothing came: the reason takes the screen, with its way out.
            if (apps.isNotEmpty() && failures.size == apps.size) throw failures.first().second
            val before = read.value?.byApp.orEmpty()
            read.value = Read(
                answers.associate { (app, answer) ->
                    val days = answer.getOrNull()?.days
                    app.appId to (days?.mapIndexed { index, day -> day.toReport(app, index) } ?: before[app.appId].orEmpty())
                },
                failures.map { (app, error) -> FailedReport(app.appId, app.displayName, explain(error).text) },
            )
        }
    }

    /** The apps change little: those that are stored are enough. */
    private suspend fun androidApps(): List<FirebaseAppModel> {
        val stored = projects.observeApps(accountId, projectId).first()
        if (stored == null) {
            val failed = projects.refreshApps(accountId, projectId).getOrThrow()
            failed.firstOrNull { it.platform == FirebaseAppPlatform.ANDROID }?.let { throw it.error }
        }
        val apps = stored ?: projects.observeApps(accountId, projectId).first().orEmpty()
        return apps.filter { it.platform == FirebaseAppPlatform.ANDROID }
    }

    private fun CloudMessageDeliveryDay.toReport(app: FirebaseAppModel, index: Int) = DeliveryReport(
        "${app.appId}/$index",
        app.displayName,
        date?.let(::day),
        analyticsLabel?.ifBlank { null },
        accepted,
        deliveredPercent,
        collapsedPercent,
        droppedPercent,
    )

    private fun day(text: String): LocalDate? = try {
        LocalDate.parse(text)
    } catch (_: DateTimeParseException) {
        null
    }

    fun delete(campaign: CampaignRecord) {
        viewModelScope.launch {
            campaigns.delete(campaign)
            track(AnalyticsAction.DELETE_CAMPAIGN, Outcome.Success(Unit))
            offer(UiText.of(Res.string.android_fcm_campaign_deleted), UiText.of(Res.string.now_card_undo)) {
                viewModelScope.launch { campaigns.restore(projectId, campaign) }
            }
        }
    }

    /** What the form that just closed did. */
    fun tellSent(result: SendResult) =
        tell(if (result.unknown.isEmpty()) Res.string.campaign_sent else Res.string.android_fcm_unknown_message)

    private companion object {
        const val AT_ONCE = 3
        val newestFirst =
            compareByDescending<DeliveryReport> { it.date ?: LocalDate.MIN }.thenBy { it.appName }.thenBy { it.label.orEmpty() }
    }
}
