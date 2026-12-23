package one.zerosixteen.stackconnect.feature.firebase.config

import kotlinx.coroutines.flow.StateFlow
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.onSuccess
import one.zerosixteen.stackconnect.core.providers.firebase.RemoteConfigDraft
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseAccess
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseArea
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseViewModel
import one.zerosixteen.stackconnect.feature.firebase.common.LoadState

/** A screen of the Remote Config of a project. They all show and change the same draft. */
abstract class RemoteConfigViewModel(
    accountId: String,
    final override val projectId: String,
    protected val repository: RemoteConfigRepository,
    access: FirebaseAccess,
    tracker: AnalyticsTracker,
    screen: AnalyticsScreen,
) : FirebaseViewModel(accountId, access, FirebaseArea.REMOTE_CONFIG, tracker, screen) {
    protected val edits: StateFlow<RemoteConfigEdit?> = repository.observe(accountId, projectId)

    /** Pending changes stay: they are put on top of what is read. */
    protected fun read(isManual: Boolean, onDone: () -> Unit = {}): Unit = load(isManual, { edits.value != null }, ::retry) {
        repository.refresh(accountId, projectId).onSuccess { onDone() }
    }

    /** For a screen above the list, which has read everything already unless Android closed the app. */
    protected fun open() {
        if (edits.value != null) {
            loads.value = LoadState(isSyncing = false)
        } else {
            load(isManual = false, { edits.value != null }, ::retry) { repository.open(accountId, projectId) }
        }
    }

    fun retry() = read(isManual = true)

    override fun onAccessGranted() = read(isManual = false)

    protected fun change(change: (RemoteConfigDraft) -> RemoteConfigDraft) = repository.edit(accountId, projectId, change)
}
