package one.zerosixteen.stackconnect.core.providers.googleplay

import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.flags.FlagSnapshot
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseChange
import one.zerosixteen.stackconnect.core.model.GooglePlayUserAccessState
import one.zerosixteen.stackconnect.core.model.GooglePlayUserModel
import one.zerosixteen.stackconnect.core.model.accessState
import one.zerosixteen.stackconnect.core.model.addsRelease
import one.zerosixteen.stackconnect.core.model.allowsApp
import one.zerosixteen.stackconnect.core.model.canAdd
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.model.canView
import one.zerosixteen.stackconnect.core.model.hasAllAppsAccess
import one.zerosixteen.stackconnect.core.model.matches
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.changing_google_play_releases_isnt
import one.zerosixteen.stackconnect.core.resources.this_account_doesnt_have_permission_to_b9a2
import one.zerosixteen.stackconnect.core.resources.this_app_isnt_included_in_the_apps
import one.zerosixteen.stackconnect.core.resources.this_is_the_service_account_stackconnect
import one.zerosixteen.stackconnect.core.resources.this_user_has_access_to_apps_outside_the
import one.zerosixteen.stackconnect.core.resources.you_dont_have_permission_to_change_this
import one.zerosixteen.stackconnect.core.resources.you_dont_have_permission_to_create
import one.zerosixteen.stackconnect.core.resources.you_dont_have_permission_to_view_ratings
import one.zerosixteen.stackconnect.core.resources.you_dont_have_permission_to_view_this
import one.zerosixteen.stackconnect.core.resources.you_dont_have_permission_to_view_this_b764

/** Why a section of an app cannot be opened, `null` when it can. */
fun playSectionDenial(account: AccountModel, packageName: String, resource: AccountRuleResource): UiText? = when {
    !account.allowsApp(packageName) -> UiText.of(Res.string.this_app_isnt_included_in_the_apps)
    account.canView(resource) -> null
    resource == AccountRuleResource.REVIEW -> UiText.of(Res.string.you_dont_have_permission_to_view_ratings)
    resource == AccountRuleResource.VERSION -> UiText.of(Res.string.you_dont_have_permission_to_view_this_b764)
    else -> UiText.of(Res.string.you_dont_have_permission_to_view_this)
}

/** A change of an existing release, or a new one. */
enum class PlayReleaseWrite {
    EDIT,
    ADD,
    ;

    companion object {
        fun of(change: GooglePlayReleaseChange): PlayReleaseWrite = if (change.addsRelease) ADD else EDIT
    }
}

/** Why a release cannot be changed, `null` when it can. Checked by the screen and again right before the call. */
fun playReleaseWriteDenial(write: PlayReleaseWrite, account: AccountModel, packageName: String, flags: FlagSnapshot): UiText? = when {
    !flags.isEnabled(FeatureFlag.GOOGLE_PLAY_RELEASE_WRITES) -> {
        UiText.of(Res.string.changing_google_play_releases_isnt)
    }

    !account.allowsApp(packageName) -> {
        UiText.of(Res.string.this_app_isnt_included_in_the_apps)
    }

    write == PlayReleaseWrite.EDIT && !account.canEdit(AccountRuleResource.VERSION) -> {
        UiText.of(Res.string.you_dont_have_permission_to_change_this)
    }

    write == PlayReleaseWrite.ADD && !account.canAdd(AccountRuleResource.VERSION) -> {
        UiText.of(Res.string.you_dont_have_permission_to_create)
    }

    else -> {
        null
    }
}

/**
 * What this account may do with the people of its developer account. An account shared for some apps only never touches
 * what reaches other apps, and nobody can lock the app out by removing [ownEmail], the login the app itself uses.
 */
@Suppress("TooManyFunctions")
data class PlayUsersAccess(private val account: AccountModel, private val ownEmail: String?) {
    val canView: Boolean get() = account.canView(AccountRuleResource.USERS)
    val canInvite: Boolean get() = account.canAdd(AccountRuleResource.USERS)
    val canEdit: Boolean get() = account.canEdit(AccountRuleResource.USERS)
    val canDelete: Boolean get() = account.canDelete(AccountRuleResource.USERS)

    /** Shared for some apps only. */
    val isScoped: Boolean get() = !account.appsBundles.isNullOrEmpty()
    val canEditAccountPermissions: Boolean get() = canEdit && !isScoped
    val canInviteWithAccountPermissions: Boolean get() = canInvite && !isScoped

    enum class Refusal {
        NOT_PERMITTED,
        SELF_PROTECTED,
        OUTSIDE_SCOPE,
        ;

        val text: UiText
            get() = when (this) {
                NOT_PERMITTED -> UiText.of(Res.string.this_account_doesnt_have_permission_to_b9a2)
                SELF_PROTECTED -> UiText.of(Res.string.this_is_the_service_account_stackconnect)
                OUTSIDE_SCOPE -> UiText.of(Res.string.this_user_has_access_to_apps_outside_the)
            }
    }

    fun allowsApp(packageName: String): Boolean = account.allowsApp(packageName)

    fun isSelf(user: GooglePlayUserModel): Boolean = ownEmail != null && user.matches(ownEmail)

    fun refusalToEdit(user: GooglePlayUserModel): Refusal? = when {
        !canEdit -> Refusal.NOT_PERMITTED
        user.partial -> Refusal.OUTSIDE_SCOPE
        else -> null
    }

    fun refusalToEditAccountPermissions(user: GooglePlayUserModel): Refusal? =
        refusalToEdit(user) ?: Refusal.OUTSIDE_SCOPE.takeIf { isScoped }

    fun refusalToRemoveAdmin(user: GooglePlayUserModel): Refusal? =
        refusalToEditAccountPermissions(user) ?: Refusal.SELF_PROTECTED.takeIf { isSelf(user) }

    fun refusalToGrant(user: GooglePlayUserModel, packageName: String): Refusal? =
        refusalToEdit(user) ?: Refusal.OUTSIDE_SCOPE.takeIf { !allowsApp(packageName) }

    fun refusalToRemove(user: GooglePlayUserModel): Refusal? = when {
        !canDelete -> Refusal.NOT_PERMITTED
        isSelf(user) -> Refusal.SELF_PROTECTED
        isScoped && user.reachesOtherApps -> Refusal.OUTSIDE_SCOPE
        else -> null
    }

    /** Google has no "send again": the expired invitation is deleted and made again. */
    fun refusalToResend(user: GooglePlayUserModel): Refusal? = when {
        user.accessState != GooglePlayUserAccessState.INVITATION_EXPIRED || !canInvite -> Refusal.NOT_PERMITTED
        else -> refusalToRemove(user) ?: Refusal.OUTSIDE_SCOPE.takeIf { user.hasAllAppsAccess && !canInviteWithAccountPermissions }
    }

    private val GooglePlayUserModel.reachesOtherApps: Boolean
        get() = partial || hasAllAppsAccess || grants.any { !allowsApp(it.packageName) }
}
