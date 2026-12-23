package one.zerosixteen.stackconnect.feature.firebase.config

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.a_parameter_with_this_name_already
import one.zerosixteen.stackconnect.core.resources.android_template_name_missing
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseAccess
import one.zerosixteen.stackconnect.feature.firebase.common.LoadState

@Immutable
data class ParameterState(
    val load: LoadState = LoadState(),
    /** `null` until the template is there. */
    val form: ParameterForm? = null,
    /** Somebody deleted it. */
    val isGone: Boolean = false,
    /** The conditions that have no value here yet, in their order. */
    val conditions: List<String> = emptyList(),
    /** It was saved or deleted: there is nothing left to do here. */
    val isDone: Boolean = false,
)

/** @param name `null` for a new parameter. */
class ParameterViewModel(
    accountId: String,
    projectId: String,
    name: String?,
    repository: RemoteConfigRepository,
    access: FirebaseAccess,
    tracker: AnalyticsTracker,
) : RemoteConfigViewModel(
        accountId,
        projectId,
        repository,
        access,
        tracker,
        if (name == null) AnalyticsScreen.REMOTE_CONFIG_CREATE_PARAMETER else AnalyticsScreen.REMOTE_CONFIG_PARAMETER_DETAIL,
    ) {
    /** Follows a rename: beside the list the form stays open after it was saved. */
    private var savedName = name
    private val form = MutableStateFlow<ParameterForm?>(null)
    private val isGone = MutableStateFlow(false)
    private val isDone = MutableStateFlow(false)

    val state: StateFlow<ParameterState> = combine(edits, loads, form, isGone, isDone) { edit, load, form, isGone, isDone ->
        ParameterState(
            load,
            form,
            isGone,
            edit
                ?.draft
                ?.conditions
                .orEmpty()
                .map { it.name },
            isDone,
        )
    }.stateIn(viewModelScope, whileShown, ParameterState())

    init {
        open()
        viewModelScope.launch {
            edits.filterNotNull().first()
            fill()
        }
    }

    private fun fill() {
        val saved = savedName
        val parameter = edits.value
            ?.draft
            ?.parameters
            ?.firstOrNull { it.name == saved }
            ?.parameter
        isGone.value = saved != null && parameter == null
        form.value = if (isGone.value) null else ParameterForm(parameter)
    }

    fun addValue(condition: String) {
        form.value?.values?.add(ValueField(condition, null))
    }

    fun removeValue(field: ValueField) {
        tap(AnalyticsButton.REMOVE)
        form.value?.values?.remove(field)
    }

    /** Only the draft changes. */
    fun save() {
        val form = form.value ?: return
        tap(if (form.isNew) AnalyticsButton.CREATE else AnalyticsButton.SAVE)
        val name = form.trimmedName
        val names = edits.value
            ?.draft
            ?.parameters
            .orEmpty()
            .map { it.name }
        form.nameError = when {
            name.isEmpty() -> UiText.of(Res.string.android_template_name_missing)
            name != savedName && name in names -> UiText.of(Res.string.a_parameter_with_this_name_already)
            else -> null
        }
        if (form.nameError != null) return
        val old = savedName
        change { it.withParameter(old, form.build()) }
        savedName = name
        fill()
        isDone.value = true
    }

    /** The form stays open beside the list: the next save counts again. */
    fun stay() {
        isDone.value = false
    }

    fun delete() {
        tap(AnalyticsButton.CONFIRM_DELETE)
        savedName?.let { name -> change { it.withoutParameter(name) } }
        isGone.value = true
        form.value = null
        isDone.value = true
    }
}
