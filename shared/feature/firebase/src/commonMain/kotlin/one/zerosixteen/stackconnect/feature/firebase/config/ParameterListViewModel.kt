package one.zerosixteen.stackconnect.feature.firebase.config

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import io.github.r1b2ns.stackcore.RemoteConfigValueType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.asDateTime
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.AppError.Refused.Reason
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearch
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_rc_latest_loaded
import one.zerosixteen.stackconnect.core.resources.android_rc_removed
import one.zerosixteen.stackconnect.core.resources.config_published
import one.zerosixteen.stackconnect.core.resources.failed_to_publish
import one.zerosixteen.stackconnect.core.resources.now_card_undo
import one.zerosixteen.stackconnect.core.sync.data.isUncertain
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseAccess
import one.zerosixteen.stackconnect.feature.firebase.common.LoadState
import kotlin.time.Clock
import kotlin.time.Instant

@Immutable
data class ParameterItem(
    val name: String,
    val type: RemoteConfigValueType?,
    val value: UiText,
    val conditionCount: Int,
    val description: String?,
    val isEdited: Boolean,
)

/** By name, value or description. */
internal fun List<ParameterItem>.matching(query: String): List<ParameterItem> =
    StackSearch.filter(this, query) { listOf(it.name, (it.value as? UiText.Plain)?.value, it.description) }

@Immutable
data class LastPublished(val number: String, val author: String?, val time: Instant?)

@Immutable
data class ParameterListState(
    val load: LoadState = LoadState(),
    /** `null` until they are read. */
    val parameters: List<ParameterItem>? = null,
    val conditionCount: Int = 0,
    val pendingCount: Int = 0,
    val lastPublished: LastPublished? = null,
    val issue: PublishIssue? = null,
)

class ParameterListViewModel(
    accountId: String,
    projectId: String,
    repository: RemoteConfigRepository,
    access: FirebaseAccess,
    tracker: AnalyticsTracker,
) : RemoteConfigViewModel(accountId, projectId, repository, access, tracker, AnalyticsScreen.REMOTE_CONFIG) {
    private val issue = MutableStateFlow<PublishIssue?>(null)

    val state: StateFlow<ParameterListState> = combine(edits, loads, issue) { edit, load, issue -> stateOf(edit, load, issue) }
        .stateIn(viewModelScope, whileShown, ParameterListState())

    init {
        read(isManual = false)
    }

    private fun stateOf(edit: RemoteConfigEdit?, load: LoadState, issue: PublishIssue?): ParameterListState {
        if (edit == null) return ParameterListState(load)
        return ParameterListState(
            load,
            edit.draft.parameters.map { (parameter) ->
                ParameterItem(
                    parameter.name,
                    parameter.valueType,
                    parameter.defaultValue.summary,
                    parameter.conditionalValues.size,
                    parameter.description?.ifBlank { null },
                    parameter.name in edit.pending.editedParameters,
                )
            },
            edit.draft.conditions.size,
            edit.pending.count,
            edit.published.template.version?.let { version ->
                LastPublished(version.number, version.author?.label, version.updateTime?.let(Instant::parseOrNull))
            },
            issue,
        )
    }

    fun refresh() = read(isManual = true)

    fun discard() {
        tap(AnalyticsButton.DISCARD)
        repository.discard(accountId, projectId)
    }

    fun delete(name: String) {
        tap(AnalyticsButton.DELETE)
        val deleted = edits.value
            ?.draft
            ?.parameters
            ?.firstOrNull { it.name == name } ?: return
        change { it.withoutParameter(name) }
        offer(UiText.of(Res.string.android_rc_removed, name), UiText.of(Res.string.now_card_undo)) {
            change { it.restoring(deleted) }
        }
    }

    /** After a publish nobody knows the end of, the latest version has to be read before the next one. */
    fun publish() {
        tap(AnalyticsButton.PUBLISH)
        val edit = edits.value?.takeIf { !it.pending.isEmpty } ?: return
        if (!edit.canPublish) issue.value = PublishIssue.UNVERIFIED
        if (issue.value != null) return
        write(
            AnalyticsAction.PUBLISH_REMOTE_CONFIG,
            mapOf(
                AnalyticsParameterKey.COUNT to edit.pending.count.analytics,
                AnalyticsParameterKey.CONDITION_COUNT to edit.draft.conditions.size.analytics,
            ),
            onFailure = ::onPublishFailed,
            change = { repository.publish(accountId, projectId) },
        ) { tell(Res.string.config_published) }
    }

    private fun onPublishFailed(error: AppError) {
        when {
            error is AppError.Refused && error.reason == Reason.CHANGED_ELSEWHERE -> issue.value = PublishIssue.CHANGED
            error.isUncertain -> issue.value = PublishIssue.UNKNOWN
            else -> showFailure(error, UiText.of(Res.string.failed_to_publish))
        }
    }

    fun loadLatest() {
        closeIssue()
        read(isManual = true) { tell(Res.string.android_rc_latest_loaded) }
    }

    fun closeIssue() {
        issue.value = null
    }
}
