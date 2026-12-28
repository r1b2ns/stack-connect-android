package one.zerosixteen.stackconnect.feature.appstore.info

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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.FeatureViewModel
import one.zerosixteen.stackconnect.core.appstoreui.toProblem
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.onFailure
import one.zerosixteen.stackconnect.core.model.AccessibilityDeclarationModel
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.canAdd
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.providers.errors.AppStoreErrors
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.accessibility_updated
import one.zerosixteen.stackconnect.core.resources.declaration_created
import one.zerosixteen.stackconnect.core.resources.declaration_deleted
import one.zerosixteen.stackconnect.core.resources.declaration_published
import one.zerosixteen.stackconnect.core.resources.failed_to_delete
import org.jetbrains.compose.resources.StringResource

@Immutable
data class AccessibilityState(
    val isLoading: Boolean = true,
    val error: UiText? = null,
    val declarations: List<AccessibilityDeclarationModel> = emptyList(),
    /** The kinds of device without a declaration. */
    val missing: List<DeviceFamily> = emptyList(),
    val canAdd: Boolean = false,
    val canEdit: Boolean = false,
    val canDelete: Boolean = false,
    val isRefreshing: Boolean = false,
)

/** What the user changes of one declaration. */
@Stable
class AccessibilityForm(val saved: AccessibilityDeclarationModel) {
    var declaration by mutableStateOf(saved)
    var failure: UiText? by mutableStateOf(null)
        internal set

    val hasChanges: Boolean get() = declaration != saved
}

/** The accessibility labels of the app in the store. The service is asked every time: nothing is stored. */
class AccessibilityViewModel(
    private val accountId: String,
    private val appId: String,
    private val dependencies: InformationDependencies,
    tracker: AnalyticsTracker,
) : FeatureViewModel(tracker, AnalyticsScreen.APP_ACCESSIBILITY) {
    private val content = MutableStateFlow(Content())
    private val openForm = MutableStateFlow<AccessibilityForm?>(null)

    val state: StateFlow<AccessibilityState> = combine(content, dependencies.access.account(accountId)) { content, account ->
        val declarations = content.declarations.orEmpty()
        val missing = DeviceFamily.entries.filter { family -> declarations.none { it.deviceFamily == family.name } }
        AccessibilityState(
            isLoading = content.declarations == null && content.error == null,
            error = content.error.takeIf { content.declarations == null },
            declarations = declarations.sortedBy { DeviceFamily.of(it.deviceFamily)?.ordinal ?: DeviceFamily.entries.size },
            missing = missing,
            canAdd = content.declarations != null && missing.isNotEmpty() && account?.canAdd(AccountRuleResource.APPS) == true,
            canEdit = account?.canEdit(AccountRuleResource.APPS) == true,
            canDelete = account?.canDelete(AccountRuleResource.APPS) == true,
            isRefreshing = content.isRefreshing,
        )
    }.stateIn(viewModelScope, whileShown, AccessibilityState())

    val form: StateFlow<AccessibilityForm?> = openForm.asStateFlow()

    init {
        viewModelScope.launch { load() }
    }

    fun refresh() {
        viewModelScope.launch { load()?.let { track(AnalyticsAction.REFRESH, it) } }
    }

    private suspend fun load(): Outcome<*>? {
        if (content.value.isRefreshing) return null
        content.update { it.copy(isRefreshing = true) }
        val outcome = dependencies.metadata.accessibilityDeclarations(accountId, appId)
        val hadContent = content.value.declarations != null
        content.update {
            Content(outcome.getOrNull() ?: it.declarations, outcome.errorOrNull()?.let(AppStoreErrors::text))
        }
        outcome.onFailure { if (hadContent) tellRefreshFailed(it, ::refresh) }
        return outcome
    }

    fun edit(declaration: AccessibilityDeclarationModel) {
        tap(AnalyticsButton.DECLARATION)
        openForm.value = AccessibilityForm(declaration)
    }

    fun closeForm() {
        tap(AnalyticsButton.CANCEL, AnalyticsScreen.APP_ACCESSIBILITY_EDIT)
        openForm.value = null
    }

    fun save() = send(AnalyticsAction.UPDATE_ACCESSIBILITY, publishes = false, Res.string.accessibility_updated)

    /** The user confirmed: everybody sees it in the store. */
    fun publish() = send(AnalyticsAction.PUBLISH_ACCESSIBILITY, publishes = true, Res.string.declaration_published)

    private fun send(action: AnalyticsAction, publishes: Boolean, done: StringResource) {
        val form = openForm.value ?: return
        form.failure = null
        write(
            action,
            onFailure = { form.failure = AppStoreErrors.text(it) },
            change = {
                dependencies.access.withAccount(accountId) {
                    dependencies.metadata.updateAccessibilityDeclaration(it, form.declaration, publishes)
                }
            },
        ) {
            val state = if (publishes) AccessibilityStates.PUBLISHED else form.declaration.state
            change { all -> all.map { if (it.id == form.saved.id) form.declaration.copy(state = state) else it } }
            openForm.value = null
            tell(done)
            // Apple decides the new state: it can replace another one, or become a draft again.
            viewModelScope.launch { load() }
        }
    }

    /** The new draft opens at once: empty, it says nothing. */
    fun add(family: DeviceFamily, onDone: () -> Unit) = write(
        AnalyticsAction.CREATE_ACCESSIBILITY,
        mapOf(AnalyticsParameterKey.KIND to family.name.lowercase().analytics),
        isStillDue = { !isDeclared(family) },
        change = {
            dependencies.access.withAccount(accountId) { dependencies.metadata.addAccessibilityDeclaration(it, appId, family.name) }
        },
    ) { created ->
        change { all -> all.filter { it.id != created.id } + created }
        onDone()
        tell(Res.string.declaration_created)
        openForm.value = AccessibilityForm(created)
    }

    fun delete(declaration: AccessibilityDeclarationModel) = write(
        AnalyticsAction.DELETE_ACCESSIBILITY,
        onFailure = { show(it.toProblem().copy(title = UiText.of(Res.string.failed_to_delete))) },
        change = {
            dependencies.access.withAccount(accountId) { dependencies.metadata.deleteAccessibilityDeclaration(it, declaration.id) }
        },
    ) {
        change { all -> all.filter { it.id != declaration.id } }
        tell(Res.string.declaration_deleted)
    }

    private fun isDeclared(family: DeviceFamily) = content.value.declarations?.any { it.deviceFamily == family.name } == true

    private fun change(change: (List<AccessibilityDeclarationModel>) -> List<AccessibilityDeclarationModel>) =
        content.update { it.copy(declarations = change(it.declarations.orEmpty())) }

    private data class Content(
        val declarations: List<AccessibilityDeclarationModel>? = null,
        val error: UiText? = null,
        val isRefreshing: Boolean = false,
    )
}
