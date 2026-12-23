package one.zerosixteen.stackconnect.feature.appstore.templates

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.error
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.DraftField
import one.zerosixteen.stackconnect.core.appstoreui.FeatureViewModel
import one.zerosixteen.stackconnect.core.catalog.body
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.onFailure
import one.zerosixteen.stackconnect.core.designsystem.draft.FormTexts
import one.zerosixteen.stackconnect.core.model.ReplyTemplateModel
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_template_message_missing
import one.zerosixteen.stackconnect.core.resources.android_template_name_missing
import one.zerosixteen.stackconnect.core.resources.failed_to_delete_template
import one.zerosixteen.stackconnect.core.resources.failed_to_load_templates
import one.zerosixteen.stackconnect.core.resources.failed_to_save_template
import one.zerosixteen.stackconnect.core.resources.failed_to_update_template
import one.zerosixteen.stackconnect.core.resources.now_card_undo
import one.zerosixteen.stackconnect.core.resources.template_deleted
import one.zerosixteen.stackconnect.core.resources.template_saved
import one.zerosixteen.stackconnect.core.resources.template_updated
import one.zerosixteen.stackconnect.core.sync.data.ReplyTemplateRepository

@Immutable
data class ReplyTemplatesState(val isLoading: Boolean = true, val templates: List<ReplyTemplateModel> = emptyList())

/** What the user types. @param template `null` for a new one. */
@Stable
class TemplateForm(val template: ReplyTemplateModel?) {
    val title = DraftField(template?.title)
    val body = DraftField(template?.body)
    var failure: UiText? by mutableStateOf(null)
        internal set

    val hasChanges: Boolean get() = title.isChanged || body.isChanged

    fun check(): Boolean {
        title.error = UiText.of(Res.string.android_template_name_missing).takeIf { title.text.isBlank() }
        body.error = UiText.of(Res.string.android_template_message_missing).takeIf { body.text.isBlank() }
        return title.error == null && body.error == null
    }

    companion object {
        /** For when Android ends the app while the user types. */
        internal val texts = FormTexts<TemplateForm>(
            id = { it.template?.id.orEmpty() },
            read = { form -> listOf(form.title.text, form.body.text).takeIf { form.hasChanges } },
            write = { form, (title, body) ->
                form.title.state.setTextAndPlaceCursorAtEnd(title)
                form.body.state.setTextAndPlaceCursorAtEnd(body)
            },
        )
    }
}

/** The saved replies of one account. They never leave the device. */
class ReplyTemplatesViewModel(private val accountId: String, private val repository: ReplyTemplateRepository, tracker: AnalyticsTracker) :
    FeatureViewModel(tracker, AnalyticsScreen.REPLY_TEMPLATES) {
    private val openForm = MutableStateFlow<TemplateForm?>(null)

    val form: StateFlow<TemplateForm?> = openForm.asStateFlow()

    val state: StateFlow<ReplyTemplatesState> = repository
        .observe(accountId)
        .map { ReplyTemplatesState(isLoading = false, it) }
        .catch {
            tell(Res.string.failed_to_load_templates)
            emit(ReplyTemplatesState(isLoading = false))
        }.stateIn(viewModelScope, whileShown, ReplyTemplatesState())

    fun create(from: AnalyticsButton) {
        tap(from)
        openForm.value = TemplateForm(null)
    }

    fun edit(template: ReplyTemplateModel) {
        tap(AnalyticsButton.EDIT)
        openForm.value = TemplateForm(template)
    }

    fun reopen(id: String) {
        val template = state.value.templates.find { it.id == id }
        if (template != null || id.isEmpty()) openForm.value = TemplateForm(template)
    }

    fun closeForm() {
        tap(AnalyticsButton.CANCEL, AnalyticsScreen.REPLY_TEMPLATE_FORM)
        openForm.value = null
    }

    fun save() {
        val form = openForm.value ?: return
        tap(AnalyticsButton.SAVE, AnalyticsScreen.REPLY_TEMPLATE_FORM)
        if (!form.check()) return
        form.failure = null
        val old = form.template
        write(
            if (old == null) AnalyticsAction.CREATE_REPLY_TEMPLATE else AnalyticsAction.UPDATE_REPLY_TEMPLATE,
            onFailure = {
                form.failure = UiText.of(if (old == null) Res.string.failed_to_save_template else Res.string.failed_to_update_template)
            },
            change = {
                if (old == null) {
                    repository.create(accountId, form.title.text, form.body.text)
                } else {
                    repository.update(old, form.title.text, form.body.text)
                }
            },
        ) {
            openForm.value = null
            tell(if (old == null) Res.string.template_saved else Res.string.template_updated)
        }
    }

    /** At once: it can be brought back. */
    fun delete(template: ReplyTemplateModel) {
        tap(AnalyticsButton.DELETE)
        write(
            AnalyticsAction.DELETE_REPLY_TEMPLATE,
            onFailure = { tell(Res.string.failed_to_delete_template) },
            change = { repository.delete(template.id) },
        ) {
            offer(UiText.of(Res.string.template_deleted), UiText.of(Res.string.now_card_undo)) {
                viewModelScope.launch { if (repository.save(template) is Outcome.Failure) tell(Res.string.failed_to_save_template) }
            }
        }
    }
}
