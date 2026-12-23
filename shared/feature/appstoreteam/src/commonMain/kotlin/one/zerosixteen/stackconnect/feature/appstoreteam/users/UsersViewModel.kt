package one.zerosixteen.stackconnect.feature.appstoreteam.users

import androidx.compose.runtime.Immutable
import androidx.compose.ui.semantics.role
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.AnalyticsValue
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.Problem
import one.zerosixteen.stackconnect.core.appstoreui.StoreAccess
import one.zerosixteen.stackconnect.core.appstoreui.toProblem
import one.zerosixteen.stackconnect.core.catalog.UserRoles
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.UserModel
import one.zerosixteen.stackconnect.core.model.canAdd
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.core.providers.codehosts.displayName
import one.zerosixteen.stackconnect.core.providers.errorCategory
import one.zerosixteen.stackconnect.core.providers.errors.AppStoreErrors
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.cannot_remove_user
import one.zerosixteen.stackconnect.core.resources.invitation_cancelled
import one.zerosixteen.stackconnect.core.resources.invitation_sent
import one.zerosixteen.stackconnect.core.resources.user_removed
import one.zerosixteen.stackconnect.core.resources.your_app_store_connect_api_key_isnt
import one.zerosixteen.stackconnect.core.resources.your_app_store_connect_api_key_isnt_1509
import one.zerosixteen.stackconnect.core.sync.data.AppStoreUserRepository
import one.zerosixteen.stackconnect.feature.appstoreteam.common.ListViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.common.LoadState
import one.zerosixteen.stackconnect.feature.appstoreteam.common.sortedByName

/** The people of a team, as the filter leaves them. */
@Immutable
data class UsersState(
    val load: LoadState = LoadState(),
    /** Everybody: the search does not stop at the filter. */
    val users: List<UserModel> = emptyList(),
    /** `null` shows every role. */
    val role: String? = null,
    val canInvite: Boolean = false,
    val canRemove: Boolean = false,
    /** Who waits for a yes to be removed. */
    val prompt: UserModel? = null,
    val busyId: String? = null,
    val invites: Boolean = false,
) {
    val shown: List<UserModel> get() = if (role == null) users else users.filter { role in it.roles }
}

class UserDependencies(val access: StoreAccess, val users: AppStoreUserRepository)

class UsersViewModel(private val accountId: String, private val dependencies: UserDependencies, tracker: AnalyticsTracker) :
    ListViewModel(tracker, AnalyticsScreen.USER_ACCESS) {
    private val content = MutableStateFlow(Content())

    val state: StateFlow<UsersState> = combine(
        loading,
        content,
        dependencies.users.observe(accountId),
        dependencies.access.account(accountId),
    ) { load, content, users, account ->
        UsersState(
            load = load.copy(hasContent = users != null),
            users = users.orEmpty().sortedByName { it.displayName },
            role = content.role,
            canInvite = account?.canAdd(AccountRuleResource.USERS) == true,
            canRemove = account?.canDelete(AccountRuleResource.USERS) == true,
            prompt = content.prompt,
            busyId = content.busyId,
            invites = content.invites,
        )
    }.stateIn(viewModelScope, whileShown, UsersState())

    init {
        load()
    }

    override suspend fun read(): Outcome<*> = dependencies.users.refresh(accountId)

    override suspend fun hasRows(): Boolean = dependencies.users.observe(accountId).first() != null

    fun filter(role: String?) {
        tap(AnalyticsButton.FILTER)
        content.update { it.copy(role = role) }
    }

    fun openInvite() {
        tap(AnalyticsButton.INVITE_USER)
        content.update { it.copy(invites = true) }
    }

    /** After Android ended the app while the user typed. */
    fun reopenInvite() = content.update { it.copy(invites = true) }

    fun closeInvite(isSent: Boolean) {
        content.update { it.copy(invites = false) }
        if (isSent) {
            tell(Res.string.invitation_sent)
            load()
        }
    }

    fun askToRemove(user: UserModel) {
        if (isWriting.value) return
        tap(AnalyticsButton.DELETE)
        content.update { it.copy(prompt = user) }
    }

    fun closePrompt() {
        tap(AnalyticsButton.CANCEL)
        content.update { it.copy(prompt = null) }
    }

    fun confirmRemoval() {
        val user = content.value.prompt ?: return
        tap(AnalyticsButton.CONFIRM_DELETE)
        content.update { it.copy(prompt = null, busyId = user.id) }
        write(
            AnalyticsAction.DELETE_USER,
            user.removalDetails,
            onFailure = { error ->
                content.update { it.copy(busyId = null) }
                show(error.toUserProblem(isRemoval = true))
            },
            change = { dependencies.remove(accountId, user) },
        ) {
            content.update { it.copy(busyId = null) }
            tell(if (user.isPending) Res.string.invitation_cancelled else Res.string.user_removed)
        }
    }

    private data class Content(
        val role: String? = null,
        val prompt: UserModel? = null,
        val busyId: String? = null,
        val invites: Boolean = false,
    )

    companion object {
        /** The roles of the filter, in its order. */
        val roles: List<String> = listOf(
            UserRoles.ACCOUNT_HOLDER,
            "ADMIN",
            "FINANCE",
            "ACCESS_TO_REPORTS",
            "SALES",
            "DEVELOPER",
            "APP_MANAGER",
            "CUSTOMER_SUPPORT",
            "MARKETING",
            "READ_ONLY",
        )
    }
}

internal val UserModel.isAccountHolder: Boolean get() = UserRoles.ACCOUNT_HOLDER in roles

internal val UserModel.removalDetails: Map<String, AnalyticsValue>
    get() = mapOf(AnalyticsParameterKey.KIND to (if (isPending) "invitation" else "member").analytics)

internal suspend fun UserDependencies.remove(accountId: String, user: UserModel): Outcome<Unit> =
    access.withAccount(accountId) { users.remove(it, user) }

/** Only a key with the Admin role manages people: whoever has one can give it. */
internal fun AppError.toUserProblem(isRemoval: Boolean = false): Problem = when {
    this !is AppError.Forbidden || AppStoreErrors.isPendingAgreement(this) -> toProblem()

    isRemoval -> Problem(
        UiText.of(Res.string.your_app_store_connect_api_key_isnt_1509),
        category = errorCategory,
        asksAdmin = true,
        title = UiText.of(Res.string.cannot_remove_user),
    )

    else -> Problem(UiText.of(Res.string.your_app_store_connect_api_key_isnt), category = errorCategory, asksAdmin = true)
}
