package one.zerosixteen.stackconnect.feature.firebase.messaging

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.Problem
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.model.CampaignTarget
import one.zerosixteen.stackconnect.core.model.FirebaseAppModel
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.failed_to_send
import one.zerosixteen.stackconnect.core.resources.partially_sent
import one.zerosixteen.stackconnect.core.sync.data.FirebaseProjectRepository
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseAccess
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseArea
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseFailure
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseViewModel
import one.zerosixteen.stackconnect.feature.firebase.common.text

@Immutable
data class NewCampaignState(
    /** The apps that have a topic; `null` until they are read. */
    val apps: List<FirebaseAppModel>? = null,
    val appsFailure: UiText? = null,
    /** What the user is asked before anything is sent. */
    val confirming: Audience? = null,
    val isSending: Boolean = false,
    /** What was sent so far. Those targets never get it again. */
    val result: SendResult = SendResult(),
    /** Nothing is left to send. */
    val isDone: Boolean = false,
)

class NewCampaignViewModel(
    accountId: String,
    override val projectId: String,
    private val campaigns: Campaigns,
    private val projects: FirebaseProjectRepository,
    access: FirebaseAccess,
    tracker: AnalyticsTracker,
) : FirebaseViewModel(accountId, access, FirebaseArea.MESSAGING, tracker, AnalyticsScreen.NEW_CAMPAIGN) {
    private val current = MutableStateFlow(NewCampaignState())
    val state: StateFlow<NewCampaignState> = current.asStateFlow()
    val form = CampaignForm()

    /** One campaign in the history, however often the rest is tried again. */
    private val id = campaigns.newId()

    init {
        loadApps()
    }

    fun loadApps() {
        viewModelScope.launch {
            val stored = projects.observeApps(accountId, projectId).first()
            val failure = if (stored == null) projects.refreshApps(accountId, projectId).errorOrNull() else null
            val apps = stored ?: projects.observeApps(accountId, projectId).first()
            val message = failure?.let { explain(it).text }
            current.update { state -> state.copy(apps = apps?.filter { !it.identifier.isNullOrBlank() }, appsFailure = message) }
        }
    }

    fun toggle(app: FirebaseAppModel) {
        tap(AnalyticsButton.TOGGLE_APP)
        if (!form.appIds.remove(app.appId)) {
            val _ = form.appIds.add(app.appId)
        }
    }

    /** Asks first: a push cannot be recalled. */
    fun ask() {
        tap(AnalyticsButton.SEND)
        val audience = form.audience(state.value.apps.orEmpty())
        if (state.value.isSending || !form.isComplete(audience)) return
        // All of them got it before: there is nobody left to send to.
        val isLeft = audience.targets.any { it.name !in state.value.result.settled }
        current.update { if (isLeft) it.copy(confirming = audience) else it.copy(isDone = true) }
    }

    fun cancelSending() = current.update { it.copy(confirming = null) }

    fun send() {
        val audience = state.value.confirming ?: return
        val before = state.value.result
        current.update { it.copy(confirming = null, isSending = true) }
        val push = form.push
        viewModelScope.launch {
            // Leaving the screen does not cut it halfway: what was sent has to be stored too.
            withContext(NonCancellable) {
                val outcome = campaigns.send(accountId, projectId, id, push, audience, before)
                val result = outcome.getOrNull() ?: before
                trackSent(audience, outcome, result)
                current.update {
                    it.copy(
                        isSending = false,
                        result = result,
                        isDone =
                            outcome is Outcome.Success && result.failures.isEmpty(),
                    )
                }
                tellFailed(outcome.errorOrNull() ?: result.failures.values.firstOrNull(), result)
            }
        }
    }

    private fun tellFailed(error: AppError?, result: SendResult) {
        if (error == null) return
        val total = result.settled.size + result.failures.size
        val title = if (result.sent.isEmpty()) {
            UiText.of(Res.string.failed_to_send)
        } else {
            UiText.of(Res.string.partially_sent, result.sent.size, total)
        }
        showFailure(error, title)
    }

    /** Never the text, the topic or the label. */
    private fun trackSent(audience: Audience, outcome: Outcome<SendResult>, result: SendResult) {
        val isSent = outcome is Outcome.Success && result.failures.isEmpty()
        track(
            AnalyticsAction.SEND_CAMPAIGN,
            if (isSent) outcome else Outcome.Failure(outcome.errorOrNull() ?: result.failures.values.first()),
            mapOf(
                AnalyticsParameterKey.KIND to audience.type.raw.analytics,
                AnalyticsParameterKey.COUNT to audience.targets.size.analytics,
                AnalyticsParameterKey.FAILED_COUNT to result.failures.size.analytics,
            ),
        )
    }

    /** The form has no place for the prompt: the reports next to it do. */
    override fun onSignInNeeded(failure: FirebaseFailure.SignIn) = show(Problem(failure.text, category = failure.category))
}
