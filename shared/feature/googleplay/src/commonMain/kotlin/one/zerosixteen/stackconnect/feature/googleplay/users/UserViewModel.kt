package one.zerosixteen.stackconnect.feature.googleplay.users

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.toProblem
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.onFailure
import one.zerosixteen.stackconnect.core.model.GooglePlayGrantModel
import one.zerosixteen.stackconnect.core.model.GooglePlayUserModel
import one.zerosixteen.stackconnect.core.model.allowsApp
import one.zerosixteen.stackconnect.core.model.grantFor
import one.zerosixteen.stackconnect.core.model.matches
import one.zerosixteen.stackconnect.core.providers.errors.PlayCaller
import one.zerosixteen.stackconnect.core.providers.errors.PlayOperation
import one.zerosixteen.stackconnect.core.providers.googleplay.PlayPermissionCatalog
import one.zerosixteen.stackconnect.core.providers.googleplay.PlayPermissionLevel
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.app_access_removed
import one.zerosixteen.stackconnect.core.resources.app_access_saved
import one.zerosixteen.stackconnect.core.resources.google_returned_only_part_of_this_users
import one.zerosixteen.stackconnect.core.resources.google_returned_only_part_of_this_users_062a
import one.zerosixteen.stackconnect.core.resources.google_returned_only_part_of_this_users_5be9
import one.zerosixteen.stackconnect.core.resources.permissions_saved
import one.zerosixteen.stackconnect.feature.googleplay.common.PlayFailure
import one.zerosixteen.stackconnect.feature.googleplay.common.PlayViewModel
import kotlin.time.Instant

@Immutable
internal data class UserState(
    val isLoading: Boolean = true,
    /** `null` when they are not in the list anymore. */
    val user: GooglePlayUserModel? = null,
    val apps: List<GrantApp> = emptyList(),
    /** The login the app itself uses: it stays, and stays an admin. */
    val isSelf: Boolean = false,
    val canEdit: Boolean = false,
    val canEditAccount: Boolean = false,
    /** The account was shared for some apps only. */
    val isScoped: Boolean = false,
    val canRemove: Boolean = false,
    /** Why part of the access is not shown. */
    val partialText: UiText? = null,
    val grantFailure: PlayFailure? = null,
) {
    /** Apps that can still get their own permissions. */
    val freeApps: List<GrantApp> get() = apps.filter { app -> user?.grantFor(app.packageName) == null }
}

/** One person: what they may do for all apps, and for each. */
internal class UserViewModel(
    accountId: String,
    private val email: String,
    private val dependencies: UsersDependencies,
    tracker: AnalyticsTracker,
) : PlayViewModel(accountId, dependencies.access, tracker, AnalyticsScreen.GOOGLE_PLAY_USER_DETAIL) {
    private val grantFailure = MutableStateFlow<PlayFailure?>(null)
    val now: Instant get() = dependencies.clock.now()

    val state: StateFlow<UserState> = combine(
        account.filterNotNull(),
        dependencies.users.observe(accountId),
        dependencies.apps.observeApps(accountId),
        grantFailure,
    ) { account, stored, apps, failure ->
        val user = stored?.users?.firstOrNull { it.matches(email) }
        val rights = access.caller.usersAccess(account)
        user?.let(::load)
        UserState(
            isLoading = false,
            user = user,
            apps = apps.filter { rights.allowsApp(it.packageName) }.map { it.toGrantApp() },
            isSelf = user != null && rights.isSelf(user),
            canEdit = user != null && rights.refusalToEdit(user) == null,
            canEditAccount = user != null && rights.refusalToEditAccountPermissions(user) == null,
            isScoped = rights.isScoped,
            canRemove = user != null && rights.refusalToRemove(user) == null,
            partialText = if (user?.partial == true) partialText(access.caller.of(account)) else null,
            grantFailure = failure,
        )
    }.stateIn(viewModelScope, whileShown, UserState())

    // What is edited here and saved together

    private var savedPermissions by mutableStateOf<List<String>>(emptyList())
    private var savedExpiration by mutableStateOf<Instant?>(null)
    var permissions by mutableStateOf<List<String>>(emptyList())
        private set
    var expiration by mutableStateOf<Instant?>(null)
        private set

    val hasChanges: Boolean
        get() = expiration != savedExpiration || normalized(permissions) != normalized(savedPermissions)

    private fun normalized(values: List<String>) = PlayPermissionCatalog.normalized(values, PlayPermissionLevel.ACCOUNT).toSet()

    /** A newer state from Google. What the user is changing stays. */
    private fun load(user: GooglePlayUserModel) {
        if (!hasChanges) {
            permissions = user.developerAccountPermissions
            expiration = user.expirationTime
        }
        savedPermissions = user.developerAccountPermissions
        savedExpiration = user.expirationTime
    }

    private fun partialText(caller: PlayCaller): UiText = when (caller) {
        PlayCaller.ServiceAccount -> UiText.of(Res.string.google_returned_only_part_of_this_users_5be9)

        is PlayCaller.GoogleLogin -> caller.email?.let { UiText.of(Res.string.google_returned_only_part_of_this_users, it) }
            ?: UiText.of(Res.string.google_returned_only_part_of_this_users_062a)
    }

    fun allow(values: List<String>) {
        permissions = values
    }

    fun expireOn(day: Instant?) {
        tap(AnalyticsButton.ACCESS_EXPIRY)
        expiration = day
    }

    fun discard() {
        tap(AnalyticsButton.DISCARD)
        permissions = savedPermissions
        expiration = savedExpiration
    }

    fun save() {
        tap(AnalyticsButton.SAVE)
        val user = state.value.user ?: return
        val values = PlayPermissionCatalog.normalized(permissions, PlayPermissionLevel.ACCOUNT)
        write(
            AnalyticsAction.UPDATE_USER_PERMISSIONS,
            onFailure = ::showFailure,
            change = { withAccount { dependencies.writer.update(it, user, values, expiration) } },
        ) { saved ->
            permissions = saved.developerAccountPermissions
            expiration = saved.expirationTime
            load(saved)
            tell(Res.string.permissions_saved)
        }
    }

    private fun showFailure(error: AppError) {
        viewModelScope.launch { show(explain(error, PlayOperation.USER_CHANGE).toProblem()) }
    }

    fun openGrant() {
        grantFailure.value = null
    }

    fun saveGrant(grant: GooglePlayGrantModel, onDone: () -> Unit) {
        val user = state.value.user ?: return
        grantFailure.value = null
        write(
            AnalyticsAction.UPDATE_APP_ACCESS,
            onFailure = { error ->
                viewModelScope.launch { grantFailure.value = explain(error, PlayOperation.USER_CHANGE) }
            },
            change = { withAccount { dependencies.writer.setGrant(it, user, grant) } },
        ) {
            tell(Res.string.app_access_saved)
            onDone()
        }
    }

    fun removeGrant(packageName: String) {
        tap(AnalyticsButton.CONFIRM_REMOVE)
        val user = state.value.user ?: return
        write(
            AnalyticsAction.REMOVE_APP_ACCESS,
            onFailure = ::showFailure,
            change = { withAccount { dependencies.writer.deleteGrant(it, user, packageName) } },
        ) { tell(Res.string.app_access_removed) }
    }

    fun remove(onDone: () -> Unit) {
        tap(AnalyticsButton.CONFIRM_DELETE)
        val user = state.value.user ?: return
        write(
            AnalyticsAction.DELETE_USER,
            onFailure = ::showFailure,
            change = { withAccount { dependencies.writer.remove(it, user) } },
        ) { onDone() }
    }
}
