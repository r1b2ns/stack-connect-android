package one.zerosixteen.stackconnect.feature.firebase.history

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.AnalyticsValue
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.AppError.Refused.Reason
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseAccess
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseArea
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseViewModel
import one.zerosixteen.stackconnect.feature.firebase.common.LoadState

/** A screen of the history of a project. What it reads never changes, so a new read takes the place of the one before. */
abstract class HistoryViewModel(
    accountId: String,
    final override val projectId: String,
    protected val versions: RemoteConfigVersions,
    access: FirebaseAccess,
    tracker: AnalyticsTracker,
    screen: AnalyticsScreen,
) : FirebaseViewModel(accountId, access, FirebaseArea.REMOTE_CONFIG, tracker, screen) {
    protected val list: StateFlow<VersionList> = versions.observe(accountId, projectId)
    private var job: Job? = null

    protected fun read(isManual: Boolean = false, read: suspend () -> Outcome<*>) {
        job?.cancel()
        loads.value = LoadState(isSyncing = true)
        job = viewModelScope.launch {
            val outcome = ifAllowed(read)
            if (isManual) track(AnalyticsAction.REFRESH, outcome)
            loads.value = LoadState(isSyncing = false, outcome.errorOrNull()?.let { explain(it) })
        }
    }

    abstract fun retry()

    override fun onAccessGranted() = retry()

    protected fun tap(button: AnalyticsButton, details: Map<String, AnalyticsValue>) =
        tracker.track(AnalyticsEvent.buttonTap(button, screen, details))
}

/** Firebase dropped the version: trying again does not help. */
internal val AppError.isExpired: Boolean get() = this is AppError.Refused && reason == Reason.VERSION_EXPIRED
