package one.zerosixteen.stackconnect.feature.firebase.config

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import io.github.r1b2ns.stackcore.RemoteConfigConditionInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.Problem
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.AppError.Refused.Reason
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.model.FirebaseAppModel
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.a_condition_with_this_name_already
import one.zerosixteen.stackconnect.core.resources.android_rc_condition_not_saved
import one.zerosixteen.stackconnect.core.resources.android_template_name_missing
import one.zerosixteen.stackconnect.core.resources.failed_to_create_condition
import one.zerosixteen.stackconnect.core.resources.failed_to_save_condition
import one.zerosixteen.stackconnect.core.resources.remote_config_changed_meanwhile_try
import one.zerosixteen.stackconnect.core.resources.this_condition_was_deleted_on_firebase
import one.zerosixteen.stackconnect.core.resources.use_up_to_100_characters
import one.zerosixteen.stackconnect.core.sync.data.FirebaseProjectRepository
import one.zerosixteen.stackconnect.core.sync.data.isUncertain
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseAccess
import one.zerosixteen.stackconnect.feature.firebase.common.LoadState

/** The apps a rule can name. */
sealed interface AppChoices {
    data object Loading : AppChoices

    data object Failed : AppChoices

    data class Loaded(val apps: List<FirebaseAppModel>) : AppChoices
}

@Immutable
data class ConditionEditorState(
    val load: LoadState = LoadState(),
    /** `null` until the template is there. */
    val form: ConditionForm? = null,
    val isGone: Boolean = false,
    val apps: AppChoices = AppChoices.Loading,
    /** The answer of the last save got lost: it may have been published. */
    val isUnknown: Boolean = false,
    val isDone: Boolean = false,
)

/** @param name `null` for a new condition. */
class ConditionEditorViewModel(
    accountId: String,
    projectId: String,
    private val name: String?,
    repository: RemoteConfigRepository,
    private val projects: FirebaseProjectRepository,
    access: FirebaseAccess,
    tracker: AnalyticsTracker,
) : RemoteConfigViewModel(
        accountId,
        projectId,
        repository,
        access,
        tracker,
        if (name == null) AnalyticsScreen.REMOTE_CONFIG_ADD_CONDITION else AnalyticsScreen.REMOTE_CONFIG_EDIT_CONDITION,
    ) {
    private val local = MutableStateFlow(ConditionEditorState())

    /** What was sent and may be published. */
    private var sent: RemoteConfigConditionInfo? = null

    val state: StateFlow<ConditionEditorState> = combine(local, loads) { state, load -> state.copy(load = load) }
        .stateIn(viewModelScope, whileShown, ConditionEditorState())

    init {
        open()
        viewModelScope.launch {
            val edit = edits.filterNotNull().first()
            val condition = edit.draft.conditions.firstOrNull { it.name == name }
            val isGone = name != null && condition == null
            local.update { it.copy(form = if (isGone) null else ConditionForm(condition), isGone = isGone) }
        }
        viewModelScope.launch { loadApps() }
    }

    private suspend fun loadApps() {
        val stored = projects.observeApps(accountId, projectId).first()
        if (stored != null) local.update { it.copy(apps = AppChoices.Loaded(stored)) }
        val failures = projects.refreshApps(accountId, projectId).getOrNull()
        val apps = projects.observeApps(accountId, projectId).first().orEmpty()
        val isFailed = apps.isEmpty() && (failures == null || failures.isNotEmpty())
        local.update { it.copy(apps = if (isFailed) AppChoices.Failed else AppChoices.Loaded(apps)) }
    }

    fun addRule() {
        tap(AnalyticsButton.ADD_RULE)
        local.value.form
            ?.rules
            ?.add(RuleForm())
    }

    fun removeRule(rule: RuleForm) {
        tap(AnalyticsButton.REMOVE)
        local.value.form
            ?.rules
            ?.remove(rule)
    }

    /** Publishes the condition at once, and nothing else. */
    fun save() {
        val form = local.value.form ?: return
        tap(if (form.isNew) AnalyticsButton.CREATE else AnalyticsButton.SAVE)
        // It may be published already: only a new read says whether to send it again.
        if (sent != null) return local.update { it.copy(isUnknown = true) }
        if (!isValid(form)) return
        val condition = form.build()
        val count = edits.value
            ?.published
            ?.template
            ?.conditions
            .orEmpty()
            .size
        write(
            if (form.isNew) AnalyticsAction.CREATE_REMOTE_CONFIG_CONDITION else AnalyticsAction.UPDATE_REMOTE_CONFIG_CONDITION,
            mapOf(AnalyticsParameterKey.CONDITION_COUNT to count.analytics),
            onFailure = { onSaveFailed(it, form, condition) },
            change = { repository.saveCondition(accountId, projectId, name, condition) },
        ) { finish() }
    }

    private fun isValid(form: ConditionForm): Boolean {
        val taken = edits.value
            ?.let { it.draft.conditions + it.published.template.conditions }
            .orEmpty()
            .map { it.name }
        val typed = form.trimmedName
        form.nameError = when {
            typed.isEmpty() -> UiText.of(Res.string.android_template_name_missing)
            typed.length > MAX_CONDITION_NAME -> UiText.of(Res.string.use_up_to_100_characters)
            typed != name && typed in taken -> UiText.of(Res.string.a_condition_with_this_name_already)
            else -> null
        }
        form.hasExpressionError = form.expression == null
        return form.nameError == null && !form.hasExpressionError
    }

    private fun onSaveFailed(error: AppError, form: ConditionForm, condition: RemoteConfigConditionInfo) {
        val title = UiText.of(if (form.isNew) Res.string.failed_to_create_condition else Res.string.failed_to_save_condition)
        val reason = (error as? AppError.Refused)?.reason
        when {
            reason == Reason.DUPLICATE_NAME -> {
                form.nameError = UiText.of(Res.string.a_condition_with_this_name_already)
            }

            reason == Reason.CHANGED_ELSEWHERE -> {
                // Only a condition that is gone comes with its name.
                val text = if (error.detail == null) {
                    Res.string.remote_config_changed_meanwhile_try
                } else {
                    Res.string.this_condition_was_deleted_on_firebase
                }
                show(Problem(UiText.of(text), title = title))
            }

            error.isUncertain -> {
                sent = condition
                local.update { it.copy(isUnknown = true) }
            }

            else -> {
                showFailure(error, title)
            }
        }
    }

    /** Reads what is published to find out how the last save ended. */
    fun checkAgain() {
        val condition = sent ?: return
        closeUnknown()
        read(isManual = true) {
            val isPublished = edits.value
                ?.published
                ?.template
                ?.conditions
                .orEmpty()
                .any { it.says(condition) }
            sent = null
            if (isPublished) finish() else tell(Res.string.android_rc_condition_not_saved)
        }
    }

    fun closeUnknown() = local.update { it.copy(isUnknown = false) }

    private fun finish() = local.update { it.copy(isDone = true) }
}

/** What Google accepts. */
internal const val MAX_CONDITION_NAME = 100
