package one.zerosixteen.stackconnect.feature.appstoreteam.users

import androidx.compose.runtime.Immutable
import androidx.compose.ui.semantics.role
import androidx.lifecycle.viewModelScope
import io.ktor.client.call.save
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.AnalyticsValue
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.FeatureViewModel
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.AppModel
import one.zerosixteen.stackconnect.core.model.UserModel
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.providers.errors.AppStoreErrors
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.access_updated
import one.zerosixteen.stackconnect.core.resources.role_updated
import one.zerosixteen.stackconnect.core.resources.select_a_role_before_saving
import one.zerosixteen.stackconnect.core.resources.visible_apps_updated
import one.zerosixteen.stackconnect.feature.appstoreteam.common.explanation
import one.zerosixteen.stackconnect.feature.appstoreteam.common.sortedByName
import org.jetbrains.compose.resources.StringResource

enum class UserSheet(val screen: AnalyticsScreen) {
    ROLE(AnalyticsScreen.USER_ROLE_EDITOR),
    ACCESS(AnalyticsScreen.USER_RESOURCES_EDITOR),
    APPS(AnalyticsScreen.USER_VISIBLE_APPS_EDITOR),
    PERMISSIONS(AnalyticsScreen.USER_PERMISSIONS),
}

/** The apps somebody without access to all of them can open. */
@Immutable
data class VisibleApps(
    val isLoading: Boolean = true,
    val error: UiText? = null,
    val apps: List<AppModel> = emptyList(),
    val selected: Set<String> = emptySet(),
)

@Immutable
data class UserDetailState(
    val isLoading: Boolean = true,
    val error: UiText? = null,
    val user: UserModel? = null,
    val canEdit: Boolean = false,
    val canEditRole: Boolean = false,
    val canRemove: Boolean = false,
    /** Only for somebody who does not see every app. */
    val visibleApps: VisibleApps? = null,
    val sheet: UserSheet? = null,
    val draft: AccessDraft = AccessDraft(role = null),
    val pickedApps: Set<String> = emptySet(),
    val sheetError: UiText? = null,
    val asksToRemove: Boolean = false,
    val isRemoved: Boolean = false,
)

class UserDetailViewModel(
    private val accountId: String,
    private val userId: String,
    private val dependencies: UserDependencies,
    tracker: AnalyticsTracker,
) : FeatureViewModel(tracker, AnalyticsScreen.USER_DETAIL) {
    private val content = MutableStateFlow(Content())

    val state: StateFlow<UserDetailState> = combine(
        content,
        dependencies.users.observe(accountId).map { users -> users?.firstOrNull { it.id == userId } },
        dependencies.access.account(accountId),
    ) { content, user, account ->
        val isMember = user != null && !user.isPending
        val canEdit = isMember && account?.canEdit(AccountRuleResource.USERS) == true
        UserDetailState(
            isLoading = user == null && content.isLoading,
            error = content.error.takeIf { user == null },
            user = user,
            canEdit = canEdit,
            canEditRole = canEdit && !user.isAccountHolder,
            canRemove = user != null && !user.isAccountHolder && account?.canDelete(AccountRuleResource.USERS) == true,
            visibleApps = content.visibleApps.takeIf { isMember && !user.allAppsVisible },
            sheet = content.sheet,
            draft = content.draft,
            pickedApps = content.pickedApps,
            sheetError = content.sheetError,
            asksToRemove = content.asksToRemove,
            isRemoved = content.isRemoved,
        )
    }.stateIn(viewModelScope, whileShown, UserDetailState())

    init {
        load()
    }

    fun load() {
        content.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val error = if (user() == null) dependencies.users.refresh(accountId).errorOrNull() else null
            val user = user()
            content.update {
                it.copy(isLoading = false, error = (error ?: AppError.NotFound().takeIf { user == null })?.let(AppStoreErrors::text))
            }
            if (user != null && !user.isPending && !user.allAppsVisible) loadApps()
        }
    }

    private suspend fun user(): UserModel? = dependencies.users
        .observe(accountId)
        .first()
        ?.firstOrNull { it.id == userId }

    fun loadApps() {
        content.update { it.copy(visibleApps = VisibleApps()) }
        viewModelScope.launch {
            val (apps, selected) = coroutineScope {
                val apps = async { dependencies.users.apps(accountId) }
                val selected = async { dependencies.users.visibleApps(accountId, userId) }
                apps.await() to selected.await()
            }
            val error = apps.errorOrNull() ?: selected.errorOrNull()
            val visible = VisibleApps(
                isLoading = false,
                error = error?.let(AppStoreErrors::text),
                apps = apps.getOrNull().orEmpty().sortedByName { it.name },
                selected = selected.getOrNull().orEmpty(),
            )
            content.update { it.copy(visibleApps = visible) }
        }
    }

    // Sheets. Each works on a copy: closing it changes nothing.

    fun open(sheet: UserSheet) {
        val user = state.value.user ?: return
        tap(
            when (sheet) {
                UserSheet.ROLE -> AnalyticsButton.EDIT_ROLE
                UserSheet.ACCESS -> AnalyticsButton.EDIT_ACCESS
                UserSheet.APPS -> AnalyticsButton.EDIT_VISIBLE_APPS
                UserSheet.PERMISSIONS -> AnalyticsButton.PERMISSIONS
            },
        )
        content.update {
            it.copy(sheet = sheet, draft = AccessDraft.of(user), pickedApps = it.visibleApps.selected, sheetError = null)
        }
    }

    fun closeSheet() {
        if (isWriting.value) return
        content.value.sheet?.let { tap(AnalyticsButton.CANCEL, it.screen) }
        content.update { it.copy(sheet = null) }
    }

    fun pick(role: String) {
        tap(AnalyticsButton.SELECT, AnalyticsScreen.USER_ROLE_EDITOR)
        change { it.pick(role) }
    }

    fun change(change: (AccessDraft) -> AccessDraft) = content.update { it.copy(draft = change(it.draft), sheetError = null) }

    fun toggleApp(appId: String) {
        tap(AnalyticsButton.TOGGLE_APP, AnalyticsScreen.USER_VISIBLE_APPS_EDITOR)
        content.update { it.copy(pickedApps = if (appId in it.pickedApps) it.pickedApps - appId else it.pickedApps + appId) }
    }

    fun saveRole() {
        tap(AnalyticsButton.SAVE, AnalyticsScreen.USER_ROLE_EDITOR)
        val role = content.value.draft.role
        if (role == null) {
            content.update { it.copy(sheetError = UiText.of(Res.string.select_a_role_before_saving)) }
            return
        }
        save(
            AnalyticsAction.UPDATE_USER_ROLE,
            content.value.draft.pick(role),
            mapOf(AnalyticsParameterKey.KIND to role.analytics),
            Res.string.role_updated,
        )
    }

    fun saveAccess() {
        tap(AnalyticsButton.SAVE, AnalyticsScreen.USER_RESOURCES_EDITOR)
        val draft = content.value.draft
        val details = mapOf(
            AnalyticsParameterKey.COUNT to draft.compose().size.analytics,
            AnalyticsParameterKey.SCOPED to (!draft.seesAllApps).analytics,
            AnalyticsParameterKey.ENABLED to draft.isProvisioningAllowed.analytics,
        )
        save(AnalyticsAction.UPDATE_USER_ACCESS, draft, details, Res.string.access_updated)
    }

    private fun save(action: AnalyticsAction, draft: AccessDraft, details: Map<String, AnalyticsValue>, done: StringResource) {
        val user = state.value.user ?: return
        content.update { it.copy(sheetError = null) }
        write(
            action,
            details,
            onFailure = ::tellInSheet,
            change = {
                dependencies.access.withAccount(accountId) {
                    dependencies.users.update(it, user, draft.compose(), draft.seesAllApps, draft.isProvisioningAllowed)
                }
            },
        ) {
            content.update { it.copy(sheet = null) }
            tell(done)
            if (!draft.seesAllApps && user.allAppsVisible) loadApps()
        }
    }

    fun saveApps() {
        tap(AnalyticsButton.SAVE, AnalyticsScreen.USER_VISIBLE_APPS_EDITOR)
        val picked = content.value.pickedApps
        content.update { it.copy(sheetError = null) }
        write(
            AnalyticsAction.UPDATE_VISIBLE_APPS,
            mapOf(AnalyticsParameterKey.COUNT to picked.size.analytics),
            onFailure = ::tellInSheet,
            change = {
                dependencies.access.withAccount(accountId) { dependencies.users.updateVisibleApps(it, userId, picked) }
            },
        ) {
            content.update { it.copy(sheet = null, visibleApps = it.visibleApps.copy(selected = picked)) }
            tell(Res.string.visible_apps_updated)
        }
    }

    /** A key without the rights cannot be corrected in the sheet: it closes and the way to another key opens. */
    private fun tellInSheet(error: AppError) {
        val problem = error.toUserProblem()
        if (problem.asksAdmin) {
            content.update { it.copy(sheet = null) }
            show(problem)
        } else {
            content.update { it.copy(sheetError = problem.explanation) }
        }
    }

    // Removal

    fun askToRemove() {
        if (isWriting.value) return
        tap(AnalyticsButton.DELETE)
        content.update { it.copy(asksToRemove = true) }
    }

    fun closePrompt() {
        tap(AnalyticsButton.CANCEL)
        content.update { it.copy(asksToRemove = false) }
    }

    fun confirmRemoval() {
        val user = state.value.user ?: return
        tap(AnalyticsButton.CONFIRM_DELETE)
        content.update { it.copy(asksToRemove = false) }
        write(
            AnalyticsAction.DELETE_USER,
            user.removalDetails,
            onFailure = { show(it.toUserProblem(isRemoval = true)) },
            change = { dependencies.remove(accountId, user) },
        ) { content.update { it.copy(isRemoved = true) } }
    }

    private data class Content(
        val isLoading: Boolean = true,
        val error: UiText? = null,
        val visibleApps: VisibleApps = VisibleApps(),
        val sheet: UserSheet? = null,
        val draft: AccessDraft = AccessDraft(role = null),
        val pickedApps: Set<String> = emptySet(),
        val sheetError: UiText? = null,
        val asksToRemove: Boolean = false,
        val isRemoved: Boolean = false,
    )
}
