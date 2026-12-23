package one.zerosixteen.stackconnect.feature.firebase.config

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import io.github.r1b2ns.stackcore.RemoteConfigConditionInfo
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_rc_removed
import one.zerosixteen.stackconnect.core.resources.condition_created
import one.zerosixteen.stackconnect.core.resources.condition_saved
import one.zerosixteen.stackconnect.core.resources.now_card_undo
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseAccess
import one.zerosixteen.stackconnect.feature.firebase.common.LoadState

@Immutable
data class ConditionListState(
    val load: LoadState = LoadState(),
    /** In their order of priority; `null` until they are read. */
    val conditions: List<RemoteConfigConditionInfo>? = null,
) {
    /** The name [step] places away, `null` past an end. */
    fun neighbour(name: String, step: Int): String? =
        conditions.orEmpty().let { all -> all.getOrNull(all.indexOfFirst { it.name == name } + step)?.name }
}

/** Moving, copying and deleting wait in the draft. Only the editor publishes. */
class ConditionListViewModel(
    accountId: String,
    projectId: String,
    repository: RemoteConfigRepository,
    access: FirebaseAccess,
    tracker: AnalyticsTracker,
) : RemoteConfigViewModel(accountId, projectId, repository, access, tracker, AnalyticsScreen.REMOTE_CONFIG_CONDITIONS) {
    val state: StateFlow<ConditionListState> = combine(edits, loads) { edit, load -> ConditionListState(load, edit?.draft?.conditions) }
        .stateIn(viewModelScope, whileShown, ConditionListState())

    init {
        open()
    }

    fun move(from: String, to: String) = change { it.movingCondition(from, to) }

    fun duplicate(name: String) {
        tap(AnalyticsButton.DUPLICATE)
        change { it.duplicatingCondition(name) }
    }

    /** Takes its values out of every parameter: undoing it puts them back. */
    fun delete(name: String) {
        tap(AnalyticsButton.DELETE)
        val deleted = edits.value?.draft?.deletionOf(name) ?: return
        change { it.deleteCondition(name) }
        offer(UiText.of(Res.string.android_rc_removed, name), UiText.of(Res.string.now_card_undo)) {
            change { it.restoring(deleted) }
        }
    }

    fun tellSaved(isNew: Boolean) = tell(if (isNew) Res.string.condition_created else Res.string.condition_saved)
}
